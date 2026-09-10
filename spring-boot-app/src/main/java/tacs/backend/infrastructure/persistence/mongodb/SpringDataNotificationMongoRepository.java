package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

import tacs.backend.domain.model.NotificationDeliveryStatus;
import tacs.backend.domain.model.NotificationType;

interface SpringDataNotificationMongoRepository extends MongoRepository<NotificationDocument, ObjectId> {

	Optional<NotificationDocument> findByExternalId(UUID externalId);

	List<NotificationDocument> findByUserId(UUID userId);

	List<NotificationDocument> findByUserIdAndRead(UUID userId, boolean read);

	long countByUserIdAndRead(UUID userId, boolean read);

	List<NotificationDocument> findByStatus(NotificationDeliveryStatus status);

	boolean existsByUserIdAndActivityIdAndTypeAndVotingIdAndScheduledAt(
		UUID userId,
		String activityId,
		NotificationType type,
		String votingId,
		Instant scheduledAt
	);
}
