package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Instant;
import java.util.UUID;

import tacs.backend.domain.model.VotingOptionSource;

public class VotingOptionDocument {

	private UUID externalId;
	private Instant proposedAt;
	private VotingOptionSource source;

	public VotingOptionDocument() {
	}

	public VotingOptionDocument(UUID externalId, Instant proposedAt, VotingOptionSource source) {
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
}
