package tacs.backend.infrastructure.weather;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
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

public class OpenWeatherMapWeatherAdapter implements WeatherProvider {

	private final OutboundHttp http;
	private final String apiKey;

	public OpenWeatherMapWeatherAdapter(String apiKey, RestClientFactory restClients) {
		this(restClients.outbound(HttpClientPolicyRegistry.OPEN_WEATHER_MAP, "https://api.openweathermap.org"), apiKey);
	}

	OpenWeatherMapWeatherAdapter(RestClient restClient, String apiKey) {
		this(OutboundHttp.direct(restClient), apiKey);
	}

	private OpenWeatherMapWeatherAdapter(OutboundHttp http, String apiKey) {
		this.http = http;
		this.apiKey = apiKey;
	}

	@Override
	public Forecast getForecast(Location location, Instant forecastFor) {
		if (!StringUtils.hasText(apiKey)) {
			throw new WeatherProviderException("OpenWeatherMap API key not configured");
		}

		Instant hour = forecastFor.truncatedTo(ChronoUnit.HOURS);
		try {
			Map<String, Object> body = http.execute(client -> client.get()
				.uri(uriBuilder -> uriBuilder
					.path("/data/2.5/forecast")
					.queryParam("lat", location.latitude())
					.queryParam("lon", location.longitude())
					.queryParam("appid", apiKey)
					.queryParam("units", "metric")
					.build())
				.retrieve()
				.body(new ParameterizedTypeReference<>() {
				}));

			if (body == null || !(body.get("list") instanceof List<?> list) || list.isEmpty()) {
				throw new WeatherProviderException("OpenWeatherMap returned invalid body");
			}

			Map<String, Object> closest = closestEntry(list, hour);
			BigDecimal temperature = decimalFrom(nested(closest, "main", "temp"));
			BigDecimal windSpeed = decimalFrom(nested(closest, "wind", "speed"));
			BigDecimal pop = decimalFrom(closest.get("pop"));
			if (temperature == null || windSpeed == null || pop == null) {
				throw new WeatherProviderException("OpenWeatherMap missing forecast values");
			}
			BigDecimal rainProbability = pop.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);
			return new Forecast(hour, rainProbability, temperature, windSpeed, WeatherSource.OPENWEATHERMAP);
		}
		catch (RestClientException ex) {
			throw new WeatherProviderException("OpenWeatherMap request failed", ex);
		}
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> closestEntry(List<?> list, Instant target) {
		Map<String, Object> best = null;
		long bestDiff = Long.MAX_VALUE;
		for (Object item : list) {
			if (!(item instanceof Map<?, ?> map)) {
				continue;
			}
			Map<String, Object> entry = (Map<String, Object>) map;
			Object dt = entry.get("dt");
			if (!(dt instanceof Number number)) {
				continue;
			}
			long diff = Math.abs(number.longValue() - target.getEpochSecond());
			if (diff < bestDiff) {
				bestDiff = diff;
				best = entry;
			}
		}
		if (best == null) {
			throw new WeatherProviderException("OpenWeatherMap has no forecast entries");
		}
		return best;
	}

	@SuppressWarnings("unchecked")
	private static Object nested(Map<String, Object> root, String parent, String child) {
		Object nested = root.get(parent);
		if (!(nested instanceof Map<?, ?> map)) {
			return null;
		}
		return ((Map<String, Object>) map).get(child);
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
