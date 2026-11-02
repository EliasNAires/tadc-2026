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
import tacs.backend.infrastructure.http.RestClientFactory;

/**
 * Cliente de {@code POST /rpc} del binario legacy (F-030).
 * Traduce solo los tres números que evalúa el dominio. Timeouts, reintentos y
 * correlación del {@code id} quedan en F-031.
 */
public class LegacyWeatherAdapter implements WeatherProvider {

	private static final DateTimeFormatter RFC_3339_UTC = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
		.withZone(ZoneOffset.UTC);

	private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP = new ParameterizedTypeReference<>() {
	};

	private final RestClient restClient;
	private final String token;

	public LegacyWeatherAdapter(String baseUrl, String token, RestClientFactory restClients) {
		this(StringUtils.hasText(baseUrl) ? restClients.create(baseUrl) : null, token);
	}

	LegacyWeatherAdapter(RestClient restClient, String token) {
		this.restClient = restClient;
		this.token = token;
	}

	@Override
	public Forecast getForecast(Location location, Instant forecastFor) {
		if (restClient == null || !StringUtils.hasText(token)) {
			throw new WeatherProviderException("Legacy weather provider is not configured");
		}

		Instant hour = forecastFor.truncatedTo(ChronoUnit.HOURS);
		Map<String, Object> body;
		try {
			body = restClient.post()
				.uri("/rpc")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.body(Map.of(
					"id", "req-" + UUID.randomUUID(),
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
		}
		catch (RestClientException ex) {
			throw new WeatherProviderException("Legacy weather request failed", ex);
		}

		if (body == null || !"OK".equals(body.get("status")) || !(body.get("result") instanceof Map<?, ?> result)) {
			throw new WeatherProviderException("Legacy weather status is not OK");
		}

		BigDecimal temperature = decimal(result.get("temperature_c"));
		BigDecimal rainProbability = decimal(result.get("precipitation_probability_pct"));
		BigDecimal windSpeed = decimal(result.get("wind_kph"));
		if (temperature == null || rainProbability == null || windSpeed == null) {
			throw new WeatherProviderException("Legacy weather missing forecast values");
		}

		return new Forecast(hour, rainProbability, temperature, windSpeed, WeatherSource.LEGACY);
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
