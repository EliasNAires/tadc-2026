package tacs.backend.infrastructure.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import tacs.backend.application.service.NotificationService;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityParticipant;
import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.model.Notification;
import tacs.backend.domain.model.NotificationType;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.NotificationRepository;

@SpringBootTest
class ActivityReminderJobTest {

	@Autowired
	private ActivityRepository activityRepository;

	@Autowired
	private NotificationRepository notificationRepository;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private Clock clock;

	@Test
	void run_emiteStartingSoonParaActividadesEnVentana() {
		Instant now = Instant.now(clock);
		UUID user1 = UUID.randomUUID();
		UUID user2 = UUID.randomUUID();

		// 1. Actividad confirmada a 40 minutos en el futuro (dentro de la ventana de 1h)
		Activity upcoming = new Activity();
		upcoming.setTitle("Running Proximo");
		upcoming.setStatus(ActivityStatus.CONFIRMADA);
		upcoming.setScheduledAt(now.plus(40, ChronoUnit.MINUTES));
		upcoming.setOrganizerId(user1);
		upcoming.getParticipants().add(new ActivityParticipant(user1, now));
		upcoming.getParticipants().add(new ActivityParticipant(user2, now));
		final Activity savedUpcoming = activityRepository.save(upcoming);

		// 2. Actividad confirmada a 3 horas en el futuro (fuera de la ventana)
		Activity distant = new Activity();
		distant.setTitle("Running Lejano");
		distant.setStatus(ActivityStatus.CONFIRMADA);
		distant.setScheduledAt(now.plus(3, ChronoUnit.HOURS));
		distant.setOrganizerId(user1);
		distant.getParticipants().add(new ActivityParticipant(user1, now));
		final Activity savedDistant = activityRepository.save(distant);

		// 3. Actividad cancelada a 30 minutos en el futuro (estado no elegible)
		Activity cancelled = new Activity();
		cancelled.setTitle("Running Cancelado");
		cancelled.setStatus(ActivityStatus.CANCELADA);
		cancelled.setScheduledAt(now.plus(30, ChronoUnit.MINUTES));
		cancelled.setOrganizerId(user1);
		cancelled.getParticipants().add(new ActivityParticipant(user1, now));
		final Activity savedCancelled = activityRepository.save(cancelled);

		// Ejecutamos el job
		ActivityReminderJob job = new ActivityReminderJob(activityRepository, notificationService, clock);
		job.run();

		// Verificamos que user1 y user2 hayan recibido la notificación STARTING_SOON de la actividad upcoming
		List<Notification> user1Notifs = notificationRepository.findByUserId(user1).stream()
			.filter(n -> n.getType() == NotificationType.STARTING_SOON && savedUpcoming.getId().equals(n.getActivityId()))
			.toList();
		assertThat(user1Notifs).hasSize(1);

		List<Notification> user2Notifs = notificationRepository.findByUserId(user2).stream()
			.filter(n -> n.getType() == NotificationType.STARTING_SOON && savedUpcoming.getId().equals(n.getActivityId()))
			.toList();
		assertThat(user2Notifs).hasSize(1);

		// Verificamos que NO haya notificaciones para la actividad distant ni para la cancelada
		boolean hasDistantNotif = notificationRepository.findByUserId(user1).stream()
			.anyMatch(n -> savedDistant.getId().equals(n.getActivityId()));
		assertThat(hasDistantNotif).isFalse();

		boolean hasCancelledNotif = notificationRepository.findByUserId(user1).stream()
			.anyMatch(n -> savedCancelled.getId().equals(n.getActivityId()));
		assertThat(hasCancelledNotif).isFalse();

		// Ejecutamos el job por segunda vez -> Idempotencia
		job.run();

		List<Notification> user1NotifsAfterSecondRun = notificationRepository.findByUserId(user1).stream()
			.filter(n -> n.getType() == NotificationType.STARTING_SOON && savedUpcoming.getId().equals(n.getActivityId()))
			.toList();
		assertThat(user1NotifsAfterSecondRun).hasSize(1);
	}

	@Test
	void run_emiteStartingSoonParaActividadReprogramada() {
		Instant now = Instant.now(clock);
		UUID user = UUID.randomUUID();

		// 1. Actividad confirmada en T1 (a 45 min)
		Activity activity = new Activity();
		activity.setTitle("Futbol 5");
		activity.setStatus(ActivityStatus.CONFIRMADA);
		activity.setScheduledAt(now.plus(45, ChronoUnit.MINUTES));
		activity.setOrganizerId(user);
		activity.getParticipants().add(new ActivityParticipant(user, now));
		Activity savedActivity = activityRepository.save(activity);
		final String activityId = savedActivity.getId();

		ActivityReminderJob job = new ActivityReminderJob(activityRepository, notificationService, clock);

		// Ejecución 1 para fecha T1
		job.run();

		List<Notification> notifsT1 = notificationRepository.findByUserId(user).stream()
			.filter(n -> n.getType() == NotificationType.STARTING_SOON && activityId.equals(n.getActivityId()))
			.toList();
		assertThat(notifsT1).hasSize(1);

		// Ejecución repetida para T1 -> Idempotente
		job.run();
		assertThat(notificationRepository.findByUserId(user).stream()
			.filter(n -> n.getType() == NotificationType.STARTING_SOON && activityId.equals(n.getActivityId()))
			.toList()).hasSize(1);

		// 2. La actividad se reprograma a una nueva fecha T2 (a 55 min)
		savedActivity.setStatus(ActivityStatus.REPROGRAMADA);
		savedActivity.setScheduledAt(now.plus(55, ChronoUnit.MINUTES));
		activityRepository.save(savedActivity);

		// Ejecución 2 para la nueva fecha T2
		job.run();

		// Debe haberse emitido el segundo recordatorio correspondiente a T2
		List<Notification> allNotifs = notificationRepository.findByUserId(user).stream()
			.filter(n -> n.getType() == NotificationType.STARTING_SOON && activityId.equals(n.getActivityId()))
			.toList();
		assertThat(allNotifs).hasSize(2);

		// Ejecución repetida para T2 -> Idempotente
		job.run();
		assertThat(notificationRepository.findByUserId(user).stream()
			.filter(n -> n.getType() == NotificationType.STARTING_SOON && activityId.equals(n.getActivityId()))
			.toList()).hasSize(2);
	}
}
