package tacs.backend.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityParticipant;
import tacs.backend.domain.model.Notification;
import tacs.backend.domain.model.NotificationDeliveryStatus;
import tacs.backend.domain.model.NotificationType;
import tacs.backend.domain.model.Voting;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.NotificationChannel;
import tacs.backend.domain.port.NotificationRepository;
import tacs.backend.domain.port.VotingRepository;

@Service
public class NotificationService {

	private final NotificationRepository notificationRepository;
	private final ActivityRepository activityRepository;
	private final VotingRepository votingRepository;
	private final List<NotificationChannel> channels;
	private final Clock clock;

	public NotificationService(
		NotificationRepository notificationRepository,
		ActivityRepository activityRepository,
		VotingRepository votingRepository,
		List<NotificationChannel> channels,
		Clock clock
	) {
		this.notificationRepository = notificationRepository;
		this.activityRepository = activityRepository;
		this.votingRepository = votingRepository;
		this.channels = channels;
		this.clock = clock;
	}

	public void emitToParticipants(Activity activity, NotificationType type, String votingId) {
		for (ActivityParticipant participant : activity.getParticipants()) {
			emitToUser(participant.getUserId(), activity.getId(), type, votingId, activity.getScheduledAt());
		}
	}

	/**
	 * Sin deduplicar: cada edición es un cambio distinto aunque la fecha no se mueva (F-020).
	 * Quien hizo el cambio no recibe aviso.
	 */
	public void emitActivityUpdated(Activity activity, UUID actorUserId) {
		for (ActivityParticipant participant : activity.getParticipants()) {
			if (participant.getUserId().equals(actorUserId)) {
				continue;
			}
			create(participant.getUserId(), activity.getId(), NotificationType.UPDATED, null, activity.getScheduledAt());
		}
	}

	public void emitToUser(UUID userId, String activityId, NotificationType type, String votingId) {
		emitToUser(userId, activityId, type, votingId, null);
	}

	public void emitToUser(
		UUID userId,
		String activityId,
		NotificationType type,
		String votingId,
		Instant scheduledAt
	) {
		if (notificationRepository.existsByUserIdAndActivityIdAndTypeAndVotingIdAndScheduledAt(
			userId,
			activityId,
			type,
			votingId,
			scheduledAt
		)) {
			return;
		}
		create(userId, activityId, type, votingId, scheduledAt);
	}

	private void create(
		UUID userId,
		String activityId,
		NotificationType type,
		String votingId,
		Instant scheduledAt
	) {
		Instant now = Instant.now(clock);
		Notification notification = new Notification();
		notification.setUserId(userId);
		notification.setActivityId(activityId);
		notification.setVotingId(votingId);
		notification.setScheduledAt(scheduledAt);
		notification.setType(type);
		notification.setStatus(NotificationDeliveryStatus.PENDING);
		notification.setRead(false);
		notification.setCreatedAt(now);
		Notification saved = notificationRepository.save(notification);
		deliver(saved);
	}

	public void deliverPending() {
		for (Notification notification : notificationRepository.findByStatus(NotificationDeliveryStatus.PENDING)) {
			deliver(notification);
		}
	}

	public List<NotificationItem> listByUser(UUID userId, boolean read) {
		return notificationRepository.findByUserIdAndRead(userId, read).stream()
			.sorted(Comparator.comparing(Notification::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
			.map(this::toItem)
			.toList();
	}

	public long countUnread(UUID userId) {
		return notificationRepository.countByUserIdAndRead(userId, false);
	}

	public NotificationItem markRead(UUID externalId, UUID userId) {
		Notification notification = requireOwned(externalId, userId);
		notification.setRead(true);
		notificationRepository.save(notification);
		return toItem(notification);
	}

	public int markReadBulk(List<UUID> externalIds, UUID userId) {
		if (externalIds == null || externalIds.isEmpty()) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		int updated = 0;
		for (UUID externalId : externalIds) {
			Notification notification = requireOwned(externalId, userId);
			if (!notification.isRead()) {
				notification.setRead(true);
				notificationRepository.save(notification);
				updated++;
			}
		}
		return updated;
	}

	private Notification requireOwned(UUID externalId, UUID userId) {
		Notification notification = notificationRepository.findByExternalId(externalId)
			.orElseThrow(() -> new DomainException(
				"NOTIFICATION_NOT_FOUND",
				"La notificación no existe o no pertenece al usuario autenticado.",
				404
			));
		if (!userId.equals(notification.getUserId())) {
			throw new DomainException(
				"NOTIFICATION_NOT_FOUND",
				"La notificación no existe o no pertenece al usuario autenticado.",
				404
			);
		}
		return notification;
	}

	private void deliver(Notification notification) {
		try {
			for (NotificationChannel channel : channels) {
				channel.deliver(notification);
			}
			notification.setStatus(NotificationDeliveryStatus.SENT);
			notification.setSentAt(Instant.now(clock));
			notificationRepository.save(notification);
		}
		catch (RuntimeException ex) {
			notification.setStatus(NotificationDeliveryStatus.FAILED);
			notificationRepository.save(notification);
		}
	}

	private NotificationItem toItem(Notification notification) {
		UUID activityExternalId = null;
		String activityTitle = null;
		if (notification.getActivityId() != null) {
			var activityOpt = activityRepository.findById(notification.getActivityId());
			activityExternalId = activityOpt.map(Activity::getExternalId).orElse(null);
			activityTitle = activityOpt.map(Activity::getTitle).orElse(null);
		}
		UUID votingExternalId = null;
		if (notification.getVotingId() != null) {
			votingExternalId = votingRepository.findById(notification.getVotingId())
				.map(Voting::getExternalId)
				.orElse(null);
		}
		return new NotificationItem(
			notification.getExternalId(),
			notification.getType().name(),
			notification.isRead(),
			notification.getCreatedAt(),
			activityExternalId,
			votingExternalId,
			titleFor(notification.getType()),
			activityTitle,
			ctaFor(notification.getType())
		);
	}

	static String titleFor(NotificationType type) {
		return switch (type) {
			case STARTING_SOON -> "Actividad por empezar";
			case RESCHEDULED -> "Actividad reprogramada";
			case MAINTAINED -> "Fecha mantenida";
			case CANCELLED -> "Actividad cancelada";
			case UNFAVORABLE_WEATHER -> "Clima desfavorable";
			case VOTING_OPENED -> "Votación abierta";
			case UPDATED -> "Actividad modificada";
		};
	}

	static String ctaFor(NotificationType type) {
		return switch (type) {
			case CANCELLED -> null;
			case VOTING_OPENED -> "VOTE";
			case STARTING_SOON, RESCHEDULED, MAINTAINED, UNFAVORABLE_WEATHER, UPDATED -> "VIEW_ACTIVITY";
		};
	}

	public record NotificationItem(
		UUID externalId,
		String type,
		boolean read,
		Instant createdAt,
		UUID activityExternalId,
		UUID votingExternalId,
		String title,
		String activityTitle,
		String cta
	) {
	}
}
