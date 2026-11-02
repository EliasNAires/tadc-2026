package tacs.backend.infrastructure.weather;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.port.WeatherProvider;
import tacs.backend.infrastructure.http.HttpClientPolicyRegistry;
import tacs.backend.infrastructure.http.OutboundHttp;
import tacs.backend.infrastructure.http.RestClientFactory;

/**
 * Cliente de {@code POST /rpc} del binario legacy (F-030).
 * Traduce solo los tres números que evalúa el dominio. El retry, el breaker y el
 * rate limit los aplica el cliente HTTP (ADR-049). Un {@code id} distinto o un
 * número ausente en una respuesta {@code OK} se reintenta; un {@code status}
 * distinto de {@code OK} no.
 */
public class LegacyWeatherAdapter implements WeatherProvider {

	private static final DateTimeFormatter RFC_3339_UTC = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
		.withZone(ZoneOffset.UTC);

	private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP = new ParameterizedTypeReference<>() {
	};

	private final OutboundHttp http;
	private final String token;

	public LegacyWeatherAdapter(String baseUrl, String token, RestClientFactory restClients) {
		this(StringUtils.hasText(baseUrl)
			? restClients.outbound(HttpClientPolicyRegistry.LEGACY_WEATHER, baseUrl)
			: null, token);
	}

	LegacyWeatherAdapter(RestClient restClient, String token) {
		this(restClient == null ? null : OutboundHttp.direct(restClient), token);
	}

	private LegacyWeatherAdapter(OutboundHttp http, String token) {
		this.http = http;
		this.token = token;
	}

	@Override
	public Forecast getForecast(Location location, Instant forecastFor) {
		if (http == null || !StringUtils.hasText(token)) {
			throw new WeatherProviderException("Legacy weather provider is not configured");
		}

		Instant hour = forecastFor.truncatedTo(ChronoUnit.HOURS);
		String requestId = "req-" + UUID.randomUUID();
		Map<String, Object> body;
		try {
			body = http.execute(client -> {
				Map<String, Object> parsed = client.post()
					.uri("/rpc")
					.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
					.contentType(MediaType.APPLICATION_JSON)
					.body(Map.of(
						"id", requestId,
						"method", "weather.forecast",
						"params", Map.of(
							"location", Map.of(
								"lat", location.latitude(),
								"lon", location.longitude()
							),
							"timestamp", RFC_3339_UTC.format(forecastFor)
						)
					))
					.retrieve()
					.body(JSON_MAP);
				if (parsed != null && "OK".equals(parsed.get("status"))) {
					if (!requestId.equals(parsed.get("id")) || !hasForecastNumbers(parsed.get("result"))) {
						throw new RestClientException("Legacy weather response is not usable");
					}
				}
				return parsed;
			});
		}
		catch (RestClientException ex) {
			throw new WeatherProviderException("Legacy weather request failed", ex);
		}

		if (body == null || !"OK".equals(body.get("status")) || !(body.get("result") instanceof Map<?, ?> result)) {
			throw new WeatherProviderException("Legacy weather status is not OK");
		}

		return new Forecast(
			hour,
			decimal(result.get("precipitation_probability_pct")),
			decimal(result.get("temperature_c")),
			decimal(result.get("wind_kph")),
			WeatherSource.LEGACY
		);
	}

	private static boolean hasForecastNumbers(Object result) {
		if (!(result instanceof Map<?, ?> values)) {
			return false;
		}
		return decimal(values.get("temperature_c")) != null
			&& decimal(values.get("precipitation_probability_pct")) != null
			&& decimal(values.get("wind_kph")) != null;
	}

	private static BigDecimal decimal(Object value) {
		if (!(value instanceof Number number)) {
			return null;
		}
		if (number instanceof BigDecimal decimal) {
			return decimal;
		}
		if (number instanceof Integer || number instanceof Long) {
			return BigDecimal.valueOf(number.longValue());
		}
		return BigDecimal.valueOf(number.doubleValue());
	}
}
