package tacs.backend.domain.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import tacs.backend.domain.model.Notification;
import tacs.backend.domain.model.NotificationDeliveryStatus;
import tacs.backend.domain.model.NotificationType;

public interface NotificationRepository {

	Notification save(Notification notification);

	Optional<Notification> findById(String id);

	Optional<Notification> findByExternalId(UUID externalId);

	List<Notification> findByUserId(String userId);

	List<Notification> findByUserIdAndRead(String userId, boolean read);

	List<Notification> findByStatus(NotificationDeliveryStatus status);

	/**
	 * Idempotencia de emisión: misma clave lógica (user + activity + type + voting).
	 * Mongo adapter (F-011) must implement the same query.
	 */
	boolean existsByUserIdAndActivityIdAndTypeAndVotingId(
		String userId,
		String activityId,
		NotificationType type,
		String votingId
	);
}
