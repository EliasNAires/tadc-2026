package tacs.backend.infrastructure.scheduler;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import tacs.backend.application.service.NotificationService;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.model.NotificationType;
import tacs.backend.domain.port.ActivityRepository;

@Component
public class ActivityReminderJob {

	private static final List<ActivityStatus> ELIGIBLE_STATUSES = List.of(
		ActivityStatus.CONFIRMADA,
		ActivityStatus.REPROGRAMADA
	);

	private final ActivityRepository activityRepository;
	private final NotificationService notificationService;
	private final Clock clock;

	public ActivityReminderJob(
		ActivityRepository activityRepository,
		NotificationService notificationService,
		Clock clock
	) {
		this.activityRepository = activityRepository;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Scheduled(fixedDelayString = "${plancast.reminder.fixed-delay-ms:300000}")
	public void run() {
		Instant now = Instant.now(clock);
		Instant windowEnd = now.plus(1, ChronoUnit.HOURS);

		List<Activity> upcomingActivities = activityRepository.findByStatusInAndScheduledAtBetween(
			ELIGIBLE_STATUSES,
			now,
			windowEnd
		);

		for (Activity activity : upcomingActivities) {
			notificationService.emitToParticipants(activity, NotificationType.STARTING_SOON, null);
		}
	}
}
