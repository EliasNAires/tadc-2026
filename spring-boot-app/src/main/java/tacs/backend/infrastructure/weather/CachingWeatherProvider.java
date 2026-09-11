package tacs.backend.infrastructure.weather;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.port.WeatherCache;
import tacs.backend.domain.port.WeatherProvider;

public class CachingWeatherProvider implements WeatherProvider {

	private final WeatherProvider delegate;
	private final WeatherCache cache;

	public CachingWeatherProvider(WeatherProvider delegate, WeatherCache cache) {
		this.delegate = delegate;
		this.cache = cache;
	}

	@Override
	public Forecast getForecast(Location location, Instant forecastFor) {
		String key = cacheKey(location, forecastFor);
		return cache.get(key)
			.map(hit -> new Forecast(
				hit.forecastFor(),
				hit.rainProbability(),
				hit.temperature(),
				hit.windSpeed(),
				WeatherSource.CACHE
			))
			.orElseGet(() -> {
				Forecast forecast = delegate.getForecast(location, forecastFor);
				cache.put(key, forecast);
				return forecast;
			});
	}

	static String cacheKey(Location location, Instant forecastFor) {
		String geohash = Geohash.encode(location.latitude(), location.longitude(), 5);
		Instant hourBucket = forecastFor.truncatedTo(ChronoUnit.HOURS);
		return geohash + "|" + hourBucket;
	}
}
