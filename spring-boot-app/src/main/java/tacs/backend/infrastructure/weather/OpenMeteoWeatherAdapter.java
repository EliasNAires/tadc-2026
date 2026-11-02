package tacs.backend.infrastructure.weather;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.port.WeatherProvider;
import tacs.backend.infrastructure.http.HttpClientPolicyRegistry;
import tacs.backend.infrastructure.http.OutboundHttp;
import tacs.backend.infrastructure.http.RestClientFactory;

public class OpenMeteoWeatherAdapter implements WeatherProvider {

	private static final DateTimeFormatter HOUR_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:00")
		.withZone(ZoneOffset.UTC);

	private final OutboundHttp http;

	public OpenMeteoWeatherAdapter(RestClientFactory restClients) {
		this(restClients.outbound(HttpClientPolicyRegistry.OPEN_METEO, "https://api.open-meteo.com"));
	}

	OpenMeteoWeatherAdapter(RestClient restClient) {
		this(OutboundHttp.direct(restClient));
	}

	private OpenMeteoWeatherAdapter(OutboundHttp http) {
		this.http = http;
	}

	@Override
	public Forecast getForecast(Location location, Instant forecastFor) {
		Instant hour = forecastFor.truncatedTo(ChronoUnit.HOURS);
		String hourParam = HOUR_FMT.format(hour);
		try {
			Map<String, Object> body = http.execute(client -> client.get()
				.uri(uriBuilder -> uriBuilder
					.path("/v1/forecast")
					.queryParam("latitude", location.latitude())
					.queryParam("longitude", location.longitude())
					.queryParam("hourly", "temperature_2m,precipitation_probability,wind_speed_10m")
					.queryParam("timezone", "UTC")
					.queryParam("start_hour", hourParam)
					.queryParam("end_hour", hourParam)
					.build())
				.retrieve()
				.body(new ParameterizedTypeReference<>() {
				}));

			if (body == null || !(body.get("hourly") instanceof Map<?, ?> hourly)) {
				throw new WeatherProviderException("Open-Meteo returned invalid body");
			}

			BigDecimal temperature = firstDecimal(hourly.get("temperature_2m"));
			BigDecimal rainProbability = firstDecimal(hourly.get("precipitation_probability"));
			BigDecimal windSpeed = firstDecimal(hourly.get("wind_speed_10m"));
			if (temperature == null || rainProbability == null || windSpeed == null) {
				throw new WeatherProviderException("Open-Meteo missing forecast values");
			}

			return new Forecast(hour, rainProbability, temperature, windSpeed, WeatherSource.OPEN_METEO);
		}
		catch (RestClientException ex) {
			throw new WeatherProviderException("Open-Meteo request failed", ex);
		}
	}

	private static BigDecimal firstDecimal(Object values) {
		if (!(values instanceof List<?> list) || list.isEmpty() || list.getFirst() == null) {
			return null;
		}
		Object first = list.getFirst();
		if (first instanceof Number number) {
			return BigDecimal.valueOf(number.doubleValue());
		}
		return new BigDecimal(first.toString());
	}
}
