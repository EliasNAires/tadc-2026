package tacs.backend.infrastructure.persistence.mongodb;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import tacs.backend.domain.model.Notification;
import tacs.backend.domain.model.NotificationDeliveryStatus;
import tacs.backend.domain.model.NotificationType;
import tacs.backend.domain.port.NotificationRepository;
import tacs.backend.infrastructure.persistence.IdGenerator;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "mongodb")
public class MongoNotificationRepository implements NotificationRepository {

	private final SpringDataNotificationMongoRepository springData;

	public MongoNotificationRepository(SpringDataNotificationMongoRepository springData) {
		this.springData = springData;
	}

	@Override
	public Notification save(Notification notification) {
		if (notification.getExternalId() == null) {
			notification.setExternalId(IdGenerator.newExternalId());
		}
		NotificationDocument saved = springData.save(DocumentMapper.toDocument(notification));
		return DocumentMapper.toDomain(saved);
	}

	@Override
	public Optional<Notification> findById(String id) {
		return springData.findById(DocumentMapper.toObjectId(id)).map(DocumentMapper::toDomain);
	}

	@Override
	public Optional<Notification> findByExternalId(UUID externalId) {
		return springData.findByExternalId(externalId).map(DocumentMapper::toDomain);
	}

	@Override
	public List<Notification> findByUserId(UUID userId) {
		return springData.findByUserId(userId).stream()
			.map(DocumentMapper::toDomain)
			.toList();
	}

	@Override
	public List<Notification> findByUserIdAndRead(UUID userId, boolean read) {
		return springData.findByUserIdAndRead(userId, read).stream()
			.map(DocumentMapper::toDomain)
			.toList();
	}

	@Override
	public long countByUserIdAndRead(UUID userId, boolean read) {
		return springData.countByUserIdAndRead(userId, read);
	}

	@Override
	public List<Notification> findByStatus(NotificationDeliveryStatus status) {
		return springData.findByStatus(status).stream()
			.map(DocumentMapper::toDomain)
			.toList();
	}

	@Override
	public boolean existsByUserIdAndActivityIdAndTypeAndVotingId(
		UUID userId,
		String activityId,
		NotificationType type,
		String votingId
	) {
		return springData.existsByUserIdAndActivityIdAndTypeAndVotingId(userId, activityId, type, votingId);
	}

	@Override
	public long count() {
		return springData.count();
	}
}
