package tacs.backend.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class VotingOption {

	private UUID externalId;
	private Instant proposedAt;
	private VotingOptionSource source;

	public VotingOption() {
	}

	public VotingOption(UUID externalId, Instant proposedAt, VotingOptionSource source) {
		this.externalId = externalId;
		this.proposedAt = proposedAt;
		this.source = source;
	}

	public UUID getExternalId() {
		return externalId;
	}

	public void setExternalId(UUID externalId) {
		this.externalId = externalId;
	}

	public Instant getProposedAt() {
		return proposedAt;
	}

	public void setProposedAt(Instant proposedAt) {
		this.proposedAt = proposedAt;
	}

	public VotingOptionSource getSource() {
		return source;
	}

	public void setSource(VotingOptionSource source) {
		this.source = source;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof VotingOption that)) {
			return false;
		}
		return Objects.equals(externalId, that.externalId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(externalId);
	}
}
