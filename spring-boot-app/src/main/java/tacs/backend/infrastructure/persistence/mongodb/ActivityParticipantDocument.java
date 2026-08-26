package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Instant;

public class ActivityParticipantDocument {

	private String userId;
	private Instant joinedAt;

	public ActivityParticipantDocument() {
	}

	public ActivityParticipantDocument(String userId, Instant joinedAt) {
		this.userId = userId;
		this.joinedAt = joinedAt;
	}

	public String getUserId() {
		return userId;
	}

	public void setUserId(String userId) {
		this.userId = userId;
	}

	public Instant getJoinedAt() {
		return joinedAt;
	}

	public void setJoinedAt(Instant joinedAt) {
		this.joinedAt = joinedAt;
	}
}
