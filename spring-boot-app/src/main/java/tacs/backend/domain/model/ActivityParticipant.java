package tacs.backend.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class ActivityParticipant {

	private UUID userId;
	private Instant joinedAt;

	public ActivityParticipant() {
	}

	public ActivityParticipant(UUID userId, Instant joinedAt) {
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

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof ActivityParticipant that)) {
			return false;
		}
		return Objects.equals(userId, that.userId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(userId);
	}
}
