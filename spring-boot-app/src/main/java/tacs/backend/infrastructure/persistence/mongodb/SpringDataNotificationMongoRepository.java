package tacs.backend.infrastructure.persistence.mongodb;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

import tacs.backend.domain.model.NotificationDeliveryStatus;
import tacs.backend.domain.model.NotificationType;

interface SpringDataNotificationMongoRepository extends MongoRepository<NotificationDocument, ObjectId> {

	Optional<NotificationDocument> findByExternalId(UUID externalId);

	List<NotificationDocument> findByUserId(String userId);

	List<NotificationDocument> findByUserIdAndRead(String userId, boolean read);

	List<NotificationDocument> findByStatus(NotificationDeliveryStatus status);

	boolean existsByUserIdAndActivityIdAndTypeAndVotingId(
		String userId,
		String activityId,
		NotificationType type,
		String votingId
	);
}
