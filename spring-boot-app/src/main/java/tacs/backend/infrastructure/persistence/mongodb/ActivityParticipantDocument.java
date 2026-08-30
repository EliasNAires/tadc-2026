package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Instant;
import java.util.UUID;

public class ActivityParticipantDocument {

	private UUID userId;
	private Instant joinedAt;

	public ActivityParticipantDocument() {
	}

	public ActivityParticipantDocument(UUID userId, Instant joinedAt) {
		this.userId = userId;
		this.joinedAt = joinedAt;
	}

	public UUID getUserId() {
		return userId;
	}

	public void setUserId(UUID userId) {
		this.userId = userId;
	}

	public Instant getJoinedAt() {
		return joinedAt;
	}

	public void setJoinedAt(Instant joinedAt) {
		this.joinedAt = joinedAt;
	}
}
