package tacs.backend.infrastructure.persistence.memory;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import tacs.backend.domain.model.Notification;
import tacs.backend.domain.model.NotificationDeliveryStatus;
import tacs.backend.domain.model.NotificationType;
import tacs.backend.domain.port.NotificationRepository;
import tacs.backend.infrastructure.persistence.IdGenerator;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryNotificationRepository implements NotificationRepository {

	private final Map<String, Notification> byId = new ConcurrentHashMap<>();
	private final Map<UUID, String> byExternalId = new ConcurrentHashMap<>();

	@Override
	public synchronized Notification save(Notification notification) {
		if (notification.getId() == null) {
			notification.setId(IdGenerator.newInternalId());
		}
		if (notification.getExternalId() == null) {
			notification.setExternalId(IdGenerator.newExternalId());
		}
		byId.put(notification.getId(), notification);
		byExternalId.put(notification.getExternalId(), notification.getId());
		return notification;
	}

	@Override
	public Optional<Notification> findById(String id) {
		return Optional.ofNullable(byId.get(id));
	}

	@Override
	public Optional<Notification> findByExternalId(UUID externalId) {
		return Optional.ofNullable(byExternalId.get(externalId)).flatMap(this::findById);
	}

	@Override
	public List<Notification> findByUserId(UUID userId) {
		return byId.values().stream()
			.filter(notification -> userId.equals(notification.getUserId()))
			.toList();
	}

	@Override
	public List<Notification> findByUserIdAndRead(UUID userId, boolean read) {
		return byId.values().stream()
			.filter(notification -> userId.equals(notification.getUserId()))
			.filter(notification -> notification.isRead() == read)
			.toList();
	}

	@Override
	public long countByUserIdAndRead(UUID userId, boolean read) {
		return byId.values().stream()
			.filter(notification -> userId.equals(notification.getUserId()))
			.filter(notification -> notification.isRead() == read)
			.count();
	}

	@Override
	public List<Notification> findByStatus(NotificationDeliveryStatus status) {
		return byId.values().stream()
			.filter(notification -> notification.getStatus() == status)
			.toList();
	}

	@Override
	public boolean existsByUserIdAndActivityIdAndTypeAndVotingIdAndScheduledAt(
		UUID userId,
		String activityId,
		NotificationType type,
		String votingId,
		Instant scheduledAt
	) {
		return byId.values().stream().anyMatch(notification ->
			Objects.equals(userId, notification.getUserId())
				&& Objects.equals(activityId, notification.getActivityId())
				&& notification.getType() == type
				&& Objects.equals(votingId, notification.getVotingId())
				&& Objects.equals(scheduledAt, notification.getScheduledAt())
		);
	}

	@Override
	public long count() {
		return byId.size();
	}
}
