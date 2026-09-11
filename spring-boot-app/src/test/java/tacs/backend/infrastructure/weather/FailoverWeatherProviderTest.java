package tacs.backend.infrastructure.weather;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.port.WeatherCache;
import tacs.backend.domain.port.WeatherProvider;

class FailoverWeatherProviderTest {

	private final Location location = new Location("BA", BigDecimal.valueOf(-34.6), BigDecimal.valueOf(-58.4));
	private final Instant when = Instant.parse("2026-09-01T15:00:00Z");

	@Test
	void failover_usesSecondWhenFirstFails() {
		WeatherProvider first = mock(WeatherProvider.class);
		WeatherProvider second = mock(WeatherProvider.class);
		when(first.getForecast(any(), any())).thenThrow(new WeatherProviderException("down"));
		Forecast expected = new Forecast(when, BigDecimal.TEN, BigDecimal.valueOf(20), BigDecimal.valueOf(5), WeatherSource.OPEN_METEO);
		when(second.getForecast(any(), any())).thenReturn(expected);

		FailoverWeatherProvider failover = new FailoverWeatherProvider(List.of(first, second));
		Forecast result = failover.getForecast(location, when);

		assertThat(result).isEqualTo(expected);
		verify(first).getForecast(location, when);
		verify(second).getForecast(location, when);
	}

	@Test
	void failover_allFail() {
		WeatherProvider first = mock(WeatherProvider.class);
		WeatherProvider second = mock(WeatherProvider.class);
		WeatherProvider third = mock(WeatherProvider.class);
		when(first.getForecast(any(), any())).thenThrow(new WeatherProviderException("1"));
		when(second.getForecast(any(), any())).thenThrow(new WeatherProviderException("2"));
		when(third.getForecast(any(), any())).thenThrow(new WeatherProviderException("3"));

		FailoverWeatherProvider failover = new FailoverWeatherProvider(List.of(first, second, third));
		assertThatThrownBy(() -> failover.getForecast(location, when))
			.isInstanceOf(WeatherProviderException.class);
	}

	@Test
	void cache_skipsSecondCallWithinTtl() {
		WeatherProvider delegate = mock(WeatherProvider.class);
		Forecast forecast = new Forecast(when, BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ONE, WeatherSource.OPEN_METEO);
		when(delegate.getForecast(any(), any())).thenReturn(forecast);

		WeatherCache cache = new InMemoryWeatherCache();
		CachingWeatherProvider caching = new CachingWeatherProvider(delegate, cache);

		assertThat(caching.getForecast(location, when)).isEqualTo(forecast);
		Forecast cached = caching.getForecast(location, when);
		assertThat(cached.rainProbability()).isEqualTo(forecast.rainProbability());
		assertThat(cached.source()).isEqualTo(WeatherSource.CACHE);
		verify(delegate, times(1)).getForecast(location, when);
	}

	@Test
	void fakeProviders_countCalls() {
		AtomicInteger calls = new AtomicInteger();
		WeatherProvider failing = (loc, instant) -> {
			calls.incrementAndGet();
			throw new WeatherProviderException("fail");
		};
		WeatherProvider ok = (loc, instant) -> {
			calls.incrementAndGet();
			return new Forecast(instant, BigDecimal.ZERO, BigDecimal.valueOf(18), BigDecimal.valueOf(2), WeatherSource.OPEN_METEO);
		};

		FailoverWeatherProvider failover = new FailoverWeatherProvider(List.of(failing, ok));
		Forecast result = failover.getForecast(location, when);

		assertThat(result.temperature()).isEqualByComparingTo("18");
		assertThat(calls.get()).isEqualTo(2);
	}
}
