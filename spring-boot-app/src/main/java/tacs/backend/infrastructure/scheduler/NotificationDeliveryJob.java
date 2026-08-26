package tacs.backend.infrastructure.scheduler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import tacs.backend.application.service.NotificationService;

@Component
public class NotificationDeliveryJob {

	private final NotificationService notificationService;

	public NotificationDeliveryJob(NotificationService notificationService) {
		this.notificationService = notificationService;
	}

	@Scheduled(fixedDelayString = "${plancast.notification-delivery.fixed-delay-ms:60000}")
	public void deliverPending() {
		notificationService.deliverPending();
	}
}
