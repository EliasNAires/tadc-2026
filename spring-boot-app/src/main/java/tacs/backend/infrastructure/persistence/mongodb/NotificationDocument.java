package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Instant;
import java.util.UUID;

import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import tacs.backend.domain.model.NotificationDeliveryStatus;
import tacs.backend.domain.model.NotificationType;

@Document(collection = "notifications")
@CompoundIndex(
	name = "uniq_notification_event",
	def = "{'userId': 1, 'activityId': 1, 'type': 1, 'votingId': 1, 'scheduledAt': 1}",
	unique = true
)
public class NotificationDocument {

	@Id
	private ObjectId id;
	private UUID externalId;
	private UUID userId;
	private String activityId;
	private String votingId;
	private NotificationType type;
	private NotificationDeliveryStatus status;
	private boolean read;
	private Instant createdAt;
	private Instant sentAt;
	private Instant scheduledAt;

	public ObjectId getId() {
		return id;
	}

	public void setId(ObjectId id) {
		this.id = id;
	}

	public UUID getExternalId() {
		return externalId;
	}

	public void setExternalId(UUID externalId) {
		this.externalId = externalId;
	}

	public UUID getUserId() {
		return userId;
	}

	public void setUserId(UUID userId) {
		this.userId = userId;
	}

	public String getActivityId() {
		return activityId;
	}

	public void setActivityId(String activityId) {
		this.activityId = activityId;
	}

	public String getVotingId() {
		return votingId;
	}

	public void setVotingId(String votingId) {
		this.votingId = votingId;
	}

	public NotificationType getType() {
		return type;
	}

	public void setType(NotificationType type) {
		this.type = type;
	}

	public NotificationDeliveryStatus getStatus() {
		return status;
	}

	public void setStatus(NotificationDeliveryStatus status) {
		this.status = status;
	}

	public boolean isRead() {
		return read;
	}

	public void setRead(boolean read) {
		this.read = read;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Instant getSentAt() {
		return sentAt;
	}

	public void setSentAt(Instant sentAt) {
		this.sentAt = sentAt;
	}

	public Instant getScheduledAt() {
		return scheduledAt;
	}

	public void setScheduledAt(Instant scheduledAt) {
		this.scheduledAt = scheduledAt;
	}
}
