package tacs.backend.infrastructure.weather;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.WeatherSource;

@ExtendWith(MockitoExtension.class)
class LegacyForecastGatewayTest {

	private static final Location LOCATION = new Location("BA", new BigDecimal("-34.6037"), new BigDecimal("-58.3816"));
	private static final Instant WHEN = Instant.parse("2026-11-14T18:25:00Z");
	private static final UUID USER = UUID.randomUUID();

	@Mock
	private LegacyWeatherAdapter adapter;
	@Mock
	private LegacyUserRateLimiter userRateLimiter;

	@Test
	void cacheHitDoesNotCallTheProviderOrTheUserLimit() {
		InMemoryWeatherCache cache = new InMemoryWeatherCache();
		Forecast stored = new Forecast(WHEN, BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ONE, WeatherSource.LEGACY);
		cache.put(LegacyForecastGateway.cacheKey(LOCATION, WHEN), stored);
		LegacyForecastGateway gateway = new LegacyForecastGateway(adapter, cache, userRateLimiter);

		Forecast result = gateway.getForecast(USER, LOCATION, WHEN);

		assertThat(result.source()).isEqualTo(WeatherSource.CACHE);
		assertThat(result.temperature()).isEqualByComparingTo("10");
		verify(adapter, never()).getForecast(LOCATION, WHEN);
		verify(userRateLimiter, never()).tryAcquire(USER);
	}

	@Test
	void userLimitSendsTheCallerToFallback() {
		when(userRateLimiter.tryAcquire(USER)).thenReturn(false);
		LegacyForecastGateway gateway = new LegacyForecastGateway(adapter, new InMemoryWeatherCache(), userRateLimiter);

		assertThatThrownBy(() -> gateway.getForecast(USER, LOCATION, WHEN))
			.isInstanceOf(WeatherProviderException.class);
		verify(adapter, never()).getForecast(LOCATION, WHEN);
	}

	@Test
	void successIsCachedForTheRoundedHour() {
		when(userRateLimiter.tryAcquire(USER)).thenReturn(true);
		Forecast forecast = new Forecast(WHEN, BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ONE, WeatherSource.LEGACY);
		when(adapter.getForecast(LOCATION, WHEN)).thenReturn(forecast);
		InMemoryWeatherCache cache = new InMemoryWeatherCache();
		LegacyForecastGateway gateway = new LegacyForecastGateway(adapter, cache, userRateLimiter);

		assertThat(gateway.getForecast(USER, LOCATION, WHEN)).isEqualTo(forecast);
		assertThat(cache.get(LegacyForecastGateway.cacheKey(LOCATION, WHEN))).contains(forecast);
		assertThat(LegacyForecastGateway.cacheKey(LOCATION, WHEN)).isEqualTo("LEGACY|-34.60|-58.38|2026-11-14T18:00:00Z");
	}
}
