package tacs.backend.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class Voting {

	private String id;
	private Long version;
	private UUID externalId;
	private String activityId;
	private VotingStatus status;
	private Instant openedAt;
	private Instant closesAt;
	private int requiredQuorum;
	private UUID winnerOptionExternalId;
	private List<VotingOption> options = new ArrayList<>();

	public Voting() {
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public Long getVersion() {
		return version;
	}

	public void setVersion(Long version) {
		this.version = version;
	}

	public UUID getExternalId() {
		return externalId;
	}

	public void setExternalId(UUID externalId) {
		this.externalId = externalId;
	}

	public String getActivityId() {
		return activityId;
	}

	public void setActivityId(String activityId) {
		this.activityId = activityId;
	}

	public VotingStatus getStatus() {
		return status;
	}

	public void setStatus(VotingStatus status) {
		this.status = status;
	}

	public Instant getOpenedAt() {
		return openedAt;
	}

	public void setOpenedAt(Instant openedAt) {
		this.openedAt = openedAt;
	}

	public Instant getClosesAt() {
		return closesAt;
	}

	public void setClosesAt(Instant closesAt) {
		this.closesAt = closesAt;
	}

	public int getRequiredQuorum() {
		return requiredQuorum;
	}

	public void setRequiredQuorum(int requiredQuorum) {
		this.requiredQuorum = requiredQuorum;
	}

	public UUID getWinnerOptionExternalId() {
		return winnerOptionExternalId;
	}

	public void setWinnerOptionExternalId(UUID winnerOptionExternalId) {
		this.winnerOptionExternalId = winnerOptionExternalId;
	}

	public List<VotingOption> getOptions() {
		return options;
	}

	public void setOptions(List<VotingOption> options) {
		this.options = options != null ? options : new ArrayList<>();
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof Voting voting)) {
			return false;
		}
		return Objects.equals(id, voting.id);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id);
	}
}
