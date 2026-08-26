package tacs.backend.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class Vote {

	private String id;
	private UUID externalId;
	private String votingId;
	private UUID optionExternalId;
	private String userId;
	private Instant createdAt;
	private Instant updatedAt;

	public Vote() {
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public UUID getExternalId() {
		return externalId;
	}

	public void setExternalId(UUID externalId) {
		this.externalId = externalId;
	}

	public String getVotingId() {
		return votingId;
	}

	public void setVotingId(String votingId) {
		this.votingId = votingId;
	}

	public UUID getOptionExternalId() {
		return optionExternalId;
	}

	public void setOptionExternalId(UUID optionExternalId) {
		this.optionExternalId = optionExternalId;
	}

	public String getUserId() {
		return userId;
	}

	public void setUserId(String userId) {
		this.userId = userId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof Vote vote)) {
			return false;
		}
		return Objects.equals(id, vote.id);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id);
	}
}
