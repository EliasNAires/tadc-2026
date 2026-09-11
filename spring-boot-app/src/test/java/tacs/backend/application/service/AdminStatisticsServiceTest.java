package tacs.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.model.Notification;
import tacs.backend.domain.model.NotificationDeliveryStatus;
import tacs.backend.domain.model.NotificationType;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.model.WeatherEvaluationResult;
import tacs.backend.domain.model.WeatherObservation;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.infrastructure.persistence.memory.InMemoryActivityRepository;
import tacs.backend.infrastructure.persistence.memory.InMemoryNotificationRepository;
import tacs.backend.infrastructure.persistence.memory.InMemoryUserRepository;
import tacs.backend.infrastructure.persistence.memory.InMemoryWeatherObservationRepository;

class AdminStatisticsServiceTest {

	private static final Instant NOW = Instant.parse("2026-09-10T15:00:00Z");

	private InMemoryActivityRepository activities;
	private InMemoryUserRepository users;
	private InMemoryNotificationRepository notifications;
	private InMemoryWeatherObservationRepository observations;
	private AdminStatisticsService service;

	@BeforeEach
	void setUp() {
		activities = new InMemoryActivityRepository();
		users = new InMemoryUserRepository();
		notifications = new InMemoryNotificationRepository();
		observations = new InMemoryWeatherObservationRepository();
		service = new AdminStatisticsService(
			activities,
			users,
			notifications,
			observations,
			Clock.fixed(NOW, ZoneOffset.UTC)
		);
	}

	@Test
	void emptyStoreReturnsZerosForEveryStatus() {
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
		assertThat(stats.notificationsTotal()).isZero();
		assertThat(stats.byStatus()).containsOnlyKeys(ActivityStatus.values());
		assertThat(stats.byStatus().values()).allMatch(count -> count == 0L);
	}

	@Test
	void aggregatesCountsAndActiveTodayAndRescheduledWindow() {
		persistUser("ana@example.com");
		persistUser("bob@example.com");

		Activity todayActive = persistActivity(ActivityStatus.CONFIRMADA, NOW, NOW);
		persistActivity(ActivityStatus.CANCELADA, NOW, NOW);
		persistActivity(ActivityStatus.FINALIZADA, NOW, NOW);
		persistActivity(ActivityStatus.PROPUESTA, NOW.minus(1, ChronoUnit.DAYS), NOW);
		persistActivity(ActivityStatus.REPROGRAMADA, NOW.plus(2, ChronoUnit.DAYS), NOW.minus(1, ChronoUnit.DAYS));
		persistActivity(ActivityStatus.REPROGRAMADA, NOW.plus(3, ChronoUnit.DAYS), NOW.minus(8, ChronoUnit.DAYS));

		persistNotification(todayActive.getId());
		persistObservation(todayActive.getId(), WeatherSource.OPEN_METEO);
		persistObservation(todayActive.getId(), WeatherSource.CACHE);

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
		assertThat(stats.byStatus().get(ActivityStatus.PROPUESTA)).isEqualTo(1);
		assertThat(stats.byStatus().get(ActivityStatus.CONFIRMADA)).isEqualTo(1);
		assertThat(stats.byStatus().get(ActivityStatus.REPROGRAMADA)).isEqualTo(2);
		assertThat(stats.byStatus().get(ActivityStatus.CANCELADA)).isEqualTo(1);
		assertThat(stats.byStatus().get(ActivityStatus.FINALIZADA)).isEqualTo(1);
		long statusSum = stats.byStatus().values().stream().mapToLong(Long::longValue).sum();
		assertThat(statusSum).isEqualTo(stats.activitiesTotal());
	}

	private void persistUser(String email) {
		User user = new User(email, email.substring(0, email.indexOf('@')), "hash");
		user.setRole(Role.USER);
		user.setCreatedAt(NOW);
		users.save(user);
	}

	private Activity persistActivity(ActivityStatus status, Instant scheduledAt, Instant updatedAt) {
		Activity activity = new Activity();
		activity.setTitle("Actividad " + UUID.randomUUID());
		activity.setOrganizerId(UUID.randomUUID());
		activity.setStatus(status);
		activity.setScheduledAt(scheduledAt);
		activity.setUpdatedAt(updatedAt);
		activity.setCreatedAt(NOW);
		return activities.save(activity);
	}

	private void persistNotification(String activityId) {
		Notification notification = new Notification();
		notification.setUserId(UUID.randomUUID());
		notification.setActivityId(activityId);
		notification.setType(NotificationType.STARTING_SOON);
		notification.setStatus(NotificationDeliveryStatus.SENT);
		notification.setCreatedAt(NOW);
		notifications.save(notification);
	}

	private void persistObservation(String activityId, WeatherSource source) {
		WeatherObservation observation = new WeatherObservation();
		observation.setActivityId(activityId);
		observation.setForecastFor(NOW);
		observation.setFetchedAt(NOW);
		observation.setRainProbability(BigDecimal.TEN);
		observation.setTemperature(BigDecimal.valueOf(20));
		observation.setWindSpeed(BigDecimal.valueOf(5));
		observation.setEvaluationResult(WeatherEvaluationResult.ACCEPTABLE);
		observation.setSource(source);
		observations.save(observation);
	}
}
