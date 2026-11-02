package tacs.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.model.WeatherUsageCounters;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.HttpClientMetrics;
import tacs.backend.domain.port.HttpClientStatusRepository;
import tacs.backend.domain.port.NotificationRepository;
import tacs.backend.domain.port.UserRepository;
import tacs.backend.domain.port.WeatherCacheStats;
import tacs.backend.domain.port.WeatherObservationRepository;

@ExtendWith(MockitoExtension.class)
class AdminStatisticsServiceTest {

	private static final Instant NOW = Instant.parse("2026-09-10T15:00:00Z");
	private static final LocalDate TODAY = LocalDate.parse("2026-09-10");

	@Mock
	private ActivityRepository activities;
	@Mock
	private UserRepository users;
	@Mock
	private NotificationRepository notifications;
	@Mock
	private WeatherObservationRepository observations;
	@Mock
	private HttpClientMetrics httpClientMetrics;
	@Mock
	private WeatherCacheStats weatherCacheStats;
	@Mock
	private HttpClientStatusRepository httpClientStatusRepository;

	private AdminStatisticsService service;

	@BeforeEach
	void setUp() {
		lenient().when(httpClientMetrics.list()).thenReturn(List.of());
		lenient().when(weatherCacheStats.currentHitRatio()).thenReturn(0d);
		lenient().when(weatherCacheStats.legacyHitRatio()).thenReturn(0d);
		service = new AdminStatisticsService(
			activities,
			users,
			notifications,
			observations,
			httpClientMetrics,
			weatherCacheStats,
			httpClientStatusRepository,
			Clock.fixed(NOW, ZoneOffset.UTC)
		);
	}

	@Test
	void emptyStoreReturnsZerosForEveryStatus() {
		when(activities.countGroupedByStatus()).thenReturn(Map.of());
		when(activities.count()).thenReturn(0L);
		when(activities.countActiveOnDay(TODAY)).thenReturn(0L);
		when(activities.countRescheduledSince(NOW.minus(7, ChronoUnit.DAYS))).thenReturn(0L);
		when(users.count()).thenReturn(0L);
		when(notifications.count()).thenReturn(0L);
		when(observations.getUsageCounters()).thenReturn(new WeatherUsageCounters(0, Map.of()));

		AdminStatistics stats = service.get();

		assertThat(stats.activitiesTotal()).isZero();
		assertThat(stats.activitiesActiveToday()).isZero();
		assertThat(stats.usersTotal()).isZero();
		assertThat(stats.rescheduledLast7d()).isZero();
		assertThat(stats.weatherObservationsTotal()).isZero();
		assertThat(stats.weatherObservationsCached()).isZero();
		assertThat(stats.weatherByProvider()).containsEntry(WeatherSource.OPEN_METEO, 0L);
		assertThat(stats.weatherByProvider()).containsEntry(WeatherSource.OPENWEATHERMAP, 0L);
		assertThat(stats.weatherByProvider()).containsEntry(WeatherSource.VISUALCROSSING, 0L);
		assertThat(stats.weatherByProvider()).containsEntry(WeatherSource.LEGACY, 0L);
		assertThat(stats.notificationsTotal()).isZero();
		assertThat(stats.byStatus()).containsOnlyKeys(ActivityStatus.values());
		assertThat(stats.byStatus().values()).allMatch(count -> count == 0L);
	}

	@Test
	void aggregatesCountsAndActiveTodayAndRescheduledWindow() {
		when(activities.countGroupedByStatus()).thenReturn(Map.of(
			ActivityStatus.PROPUESTA, 1L,
			ActivityStatus.CONFIRMADA, 1L,
			ActivityStatus.REPROGRAMADA, 2L,
			ActivityStatus.CANCELADA, 1L,
			ActivityStatus.FINALIZADA, 1L
		));
		when(activities.count()).thenReturn(6L);
		when(activities.countActiveOnDay(TODAY)).thenReturn(1L);
		when(activities.countRescheduledSince(NOW.minus(7, ChronoUnit.DAYS))).thenReturn(1L);
		when(users.count()).thenReturn(2L);
		when(notifications.count()).thenReturn(1L);
		when(observations.getUsageCounters()).thenReturn(new WeatherUsageCounters(2, Map.of(
			WeatherSource.OPEN_METEO, 1L,
			WeatherSource.CACHE, 1L
		)));

		AdminStatistics stats = service.get();

		assertThat(stats.usersTotal()).isEqualTo(2);
		assertThat(stats.activitiesTotal()).isEqualTo(6);
		assertThat(stats.activitiesActiveToday()).isEqualTo(1);
		assertThat(stats.rescheduledLast7d()).isEqualTo(1);
		assertThat(stats.notificationsTotal()).isEqualTo(1);
		assertThat(stats.weatherObservationsTotal()).isEqualTo(2);
		assertThat(stats.weatherObservationsCached()).isEqualTo(1);
		assertThat(stats.weatherByProvider().get(WeatherSource.OPEN_METEO)).isEqualTo(1);
		assertThat(stats.weatherByProvider().get(WeatherSource.OPENWEATHERMAP)).isZero();
		assertThat(stats.weatherByProvider().get(WeatherSource.VISUALCROSSING)).isZero();
		assertThat(stats.weatherByProvider().get(WeatherSource.LEGACY)).isZero();
		assertThat(stats.byStatus().get(ActivityStatus.PROPUESTA)).isEqualTo(1);
		assertThat(stats.byStatus().get(ActivityStatus.CONFIRMADA)).isEqualTo(1);
		assertThat(stats.byStatus().get(ActivityStatus.REPROGRAMADA)).isEqualTo(2);
		assertThat(stats.byStatus().get(ActivityStatus.CANCELADA)).isEqualTo(1);
		assertThat(stats.byStatus().get(ActivityStatus.FINALIZADA)).isEqualTo(1);
		long statusSum = stats.byStatus().values().stream().mapToLong(Long::longValue).sum();
		assertThat(statusSum).isEqualTo(stats.activitiesTotal());
	}

	@Test
	void estadisticas_leenContador() {
		when(activities.countGroupedByStatus()).thenReturn(Map.of());
		when(activities.count()).thenReturn(0L);
		when(activities.countActiveOnDay(TODAY)).thenReturn(0L);
		when(activities.countRescheduledSince(NOW.minus(7, ChronoUnit.DAYS))).thenReturn(0L);
		when(users.count()).thenReturn(0L);
		when(notifications.count()).thenReturn(0L);
		when(observations.getUsageCounters()).thenReturn(new WeatherUsageCounters(11, Map.of(
			WeatherSource.OPEN_METEO, 6L,
			WeatherSource.OPENWEATHERMAP, 2L,
			WeatherSource.VISUALCROSSING, 1L,
			WeatherSource.LEGACY, 1L,
			WeatherSource.CACHE, 1L
		)));

		AdminStatistics stats = service.get();

		assertThat(stats.weatherObservationsTotal()).isEqualTo(11);
		assertThat(stats.weatherByProvider().get(WeatherSource.OPEN_METEO)).isEqualTo(6);
		assertThat(stats.weatherByProvider().get(WeatherSource.OPENWEATHERMAP)).isEqualTo(2);
		assertThat(stats.weatherByProvider().get(WeatherSource.VISUALCROSSING)).isEqualTo(1);
		assertThat(stats.weatherByProvider().get(WeatherSource.LEGACY)).isEqualTo(1);
		assertThat(stats.weatherObservationsCached()).isEqualTo(1);
	}

	@Test
	void activasHoyUsaElDiaDeBuenosAires() {
		// 02:00Z del 11/09 son las 23:00 del 10/09 en Buenos Aires (ADR-047)
		Instant lateNight = Instant.parse("2026-09-11T02:00:00Z");
		AdminStatisticsService lateService = new AdminStatisticsService(
			activities,
			users,
			notifications,
			observations,
			httpClientMetrics,
			weatherCacheStats,
			httpClientStatusRepository,
			Clock.fixed(lateNight, ZoneOffset.UTC)
		);
		when(activities.countGroupedByStatus()).thenReturn(Map.of());
		when(activities.countActiveOnDay(LocalDate.parse("2026-09-10"))).thenReturn(4L);
		when(observations.getUsageCounters()).thenReturn(new WeatherUsageCounters(0, Map.of()));

		AdminStatistics stats = lateService.get();

		assertThat(stats.activitiesActiveToday()).isEqualTo(4L);
	}
}
