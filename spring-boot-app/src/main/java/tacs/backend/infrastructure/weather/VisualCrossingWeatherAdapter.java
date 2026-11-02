package tacs.backend.infrastructure.weather;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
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

public class VisualCrossingWeatherAdapter implements WeatherProvider {

	private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")
		.withZone(ZoneOffset.UTC);

	private final OutboundHttp http;
	private final String apiKey;

	public VisualCrossingWeatherAdapter(String apiKey, RestClientFactory restClients) {
		this(restClients.outbound(HttpClientPolicyRegistry.VISUAL_CROSSING, "https://weather.visualcrossing.com"), apiKey);
	}

	VisualCrossingWeatherAdapter(RestClient restClient, String apiKey) {
		this(OutboundHttp.direct(restClient), apiKey);
	}

	private VisualCrossingWeatherAdapter(OutboundHttp http, String apiKey) {
		this.http = http;
		this.apiKey = apiKey;
	}

	@Override
	public Forecast getForecast(Location location, Instant forecastFor) {
		if (!StringUtils.hasText(apiKey)) {
			throw new WeatherProviderException("Visual Crossing API key not configured");
		}

		Instant hour = forecastFor.truncatedTo(ChronoUnit.HOURS);
		String datetime = DATETIME_FMT.format(hour);
		String locationParam = location.latitude() + "," + location.longitude();

		try {
			Map<String, Object> body = http.execute(client -> client.get()
				.uri(uriBuilder -> uriBuilder
					.path("/VisualCrossingWebServices/rest/services/timeline/{location}/{datetime}")
					.queryParam("unitGroup", "metric")
					.queryParam("include", "current")
					.queryParam("key", apiKey)
					.queryParam("contentType", "json")
					.build(locationParam, datetime))
				.retrieve()
				.body(new ParameterizedTypeReference<>() {
				}));

			if (body == null || !(body.get("currentConditions") instanceof Map<?, ?> current)) {
				throw new WeatherProviderException("Visual Crossing returned invalid body");
			}

			BigDecimal temperature = decimalFrom(current.get("temp"));
			BigDecimal windSpeed = decimalFrom(current.get("windspeed"));
			BigDecimal rainProbability = decimalFrom(current.get("precipprob"));
			if (temperature == null || windSpeed == null || rainProbability == null) {
				throw new WeatherProviderException("Visual Crossing missing forecast values");
			}
			return new Forecast(hour, rainProbability, temperature, windSpeed, WeatherSource.VISUALCROSSING);
		}
		catch (RestClientException ex) {
			throw new WeatherProviderException("Visual Crossing request failed", ex);
		}
	}

	private static BigDecimal decimalFrom(Object value) {
		if (value == null) {
			return null;
		}
		if (value instanceof Number number) {
			return BigDecimal.valueOf(number.doubleValue());
		}
		return new BigDecimal(value.toString());
	}
}
