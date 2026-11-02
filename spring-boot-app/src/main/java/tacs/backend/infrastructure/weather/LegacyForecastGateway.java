package tacs.backend.infrastructure.weather;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.port.WeatherCache;

/**
 * Camino legacy: caché propia, cupo por usuario y después el adaptador.
 * Un fallo sale como {@link WeatherProviderException} para que el servicio
 * caiga a la cadena actual.
 */
@Component
public class LegacyForecastGateway {

	private final LegacyWeatherAdapter adapter;
	private final WeatherCache cache;
	private final LegacyUserRateLimiter userRateLimiter;

	public LegacyForecastGateway(
		LegacyWeatherAdapter adapter,
		@Qualifier("legacyWeatherCache") WeatherCache cache,
		LegacyUserRateLimiter userRateLimiter
	) {
		this.adapter = adapter;
		this.cache = cache;
		this.userRateLimiter = userRateLimiter;
	}

	public Forecast getForecast(UUID userId, Location location, Instant forecastFor) {
		String key = cacheKey(location, forecastFor);
		return cache.get(key)
			.map(LegacyForecastGateway::asCacheHit)
			.orElseGet(() -> load(userId, location, forecastFor, key));
	}

	private Forecast load(UUID userId, Location location, Instant forecastFor, String key) {
		if (!userRateLimiter.tryAcquire(userId)) {
			throw new WeatherProviderException("Legacy user rate limit exceeded");
		}
		Forecast forecast = adapter.getForecast(location, forecastFor);
		cache.put(key, forecast);
		return forecast;
	}

	static String cacheKey(Location location, Instant forecastFor) {
		return "LEGACY|"
			+ scaled(location.latitude())
			+ "|"
			+ scaled(location.longitude())
			+ "|"
			+ forecastFor.truncatedTo(ChronoUnit.HOURS);
	}

	private static String scaled(BigDecimal value) {
		return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
	}

	private static Forecast asCacheHit(Forecast hit) {
		return new Forecast(
			hit.forecastFor(),
			hit.rainProbability(),
			hit.temperature(),
			hit.windSpeed(),
			WeatherSource.CACHE
		);
	}
}
