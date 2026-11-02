package tacs.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.User;
import tacs.backend.domain.model.WeatherEvaluationResult;
import tacs.backend.domain.model.WeatherProviderPreference;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.WeatherObservationRepository;
import tacs.backend.domain.port.WeatherProvider;
import tacs.backend.infrastructure.weather.LegacyForecastGateway;
import tacs.backend.infrastructure.weather.WeatherProviderException;

@ExtendWith(MockitoExtension.class)
class WeatherServiceRoutingTest {

	private static final Instant NOW = Instant.parse("2026-11-01T12:00:00Z");

	@Mock
	private ActivityRepository activities;
	@Mock
	private WeatherProvider current;
	@Mock
	private LegacyForecastGateway legacy;
	@Mock
	private WeatherObservationRepository observations;

	private WeatherService service;
	private User user;
	private Activity activity;

	@BeforeEach
	void setUp() {
		service = new WeatherService(activities, current, legacy, observations, Clock.fixed(NOW, ZoneOffset.UTC), 16);
		user = new User("a@example.com", "ada", "hash");
		activity = new Activity();
		activity.setExternalId(UUID.randomUUID());
		activity.setScheduledAt(NOW.plusSeconds(3600));
		activity.setLocationName("Parque");
		activity.setLatitude(new BigDecimal("-34.60"));
		activity.setLongitude(new BigDecimal("-58.38"));
		activity.setMaxRainProbability(new BigDecimal("40"));
		activity.setMinTemperature(new BigDecimal("10"));
		activity.setMaxTemperature(new BigDecimal("35"));
		activity.setMaxWindSpeed(new BigDecimal("40"));
		when(activities.findByExternalId(activity.getExternalId())).thenReturn(Optional.of(activity));
	}

	@Test
	void legacyFailureFallsBackToTheCurrentChain() {
		user.setWeatherProvider(WeatherProviderPreference.LEGACY);
		when(legacy.getForecast(any(), any(Location.class), any())).thenThrow(new WeatherProviderException("down"));
		Forecast fallback = new Forecast(activity.getScheduledAt(), BigDecimal.TEN, new BigDecimal("22"), BigDecimal.ONE, WeatherSource.OPEN_METEO);
		when(current.getForecast(any(Location.class), any())).thenReturn(fallback);

		WeatherService.WeatherResult result = service.getForecast(activity.getExternalId(), user);

		assertThat(result.evaluation()).isEqualTo(WeatherEvaluationResult.ACCEPTABLE);
		assertThat(result.temperature()).isEqualByComparingTo("22");
		verify(observations).save(any());
	}

	@Test
	void currentPreferenceDoesNotCallLegacy() {
		user.setWeatherProvider(WeatherProviderPreference.CURRENT);
		when(current.getForecast(any(Location.class), any())).thenReturn(
			new Forecast(activity.getScheduledAt(), BigDecimal.TEN, new BigDecimal("22"), BigDecimal.ONE, WeatherSource.OPEN_METEO)
		);

		service.getForecast(activity.getExternalId(), user);

		verify(legacy, never()).getForecast(any(), any(), any());
	}
}
