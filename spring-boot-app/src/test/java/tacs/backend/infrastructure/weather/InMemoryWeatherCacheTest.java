package tacs.backend.infrastructure.weather;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.WeatherSource;

class InMemoryWeatherCacheTest {

	@Test
	void hitRatioIsHitsOverHitsPlusMisses() {
		InMemoryWeatherCache cache = new InMemoryWeatherCache();
		assertThat(LiveWeatherCacheStats.ratio(cache)).isZero();

		cache.get("missing-1");
		cache.get("missing-2");
		cache.get("missing-3");
		cache.put("known", new Forecast(
			Instant.parse("2026-11-14T18:00:00Z"),
			BigDecimal.ONE,
			BigDecimal.TEN,
			BigDecimal.ONE,
			WeatherSource.LEGACY
		));
		cache.get("known");

		assertThat(cache.hitCount()).isEqualTo(1);
		assertThat(cache.missCount()).isEqualTo(3);
		assertThat(LiveWeatherCacheStats.ratio(cache)).isEqualTo(0.25d);
	}
}
