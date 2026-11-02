package tacs.backend.infrastructure.weather;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import tacs.backend.domain.port.WeatherCache;
import tacs.backend.domain.port.WeatherCacheStats;

@Component
public class LiveWeatherCacheStats implements WeatherCacheStats {

	private final WeatherCache current;
	private final WeatherCache legacy;

	public LiveWeatherCacheStats(
		WeatherCache current,
		@Qualifier("legacyWeatherCache") WeatherCache legacy
	) {
		this.current = current;
		this.legacy = legacy;
	}

	@Override
	public double currentHitRatio() {
		return ratio(current);
	}

	@Override
	public double legacyHitRatio() {
		return ratio(legacy);
	}

	static double ratio(WeatherCache cache) {
		long total = cache.hitCount() + cache.missCount();
		if (total == 0) {
			return 0d;
		}
		return (double) cache.hitCount() / total;
	}
}
