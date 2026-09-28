package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

import tacs.backend.domain.model.VotingStatus;

@Document(collection = "votings")
public class VotingDocument {

	@Id
	private ObjectId id;
	@Version
	private Long version;
	private UUID externalId;
	private String activityId;
	private VotingStatus status;
	private Instant openedAt;
	private Instant closesAt;
	private int requiredQuorum;
	private UUID winnerOptionExternalId;
	private List<VotingOptionDocument> options = new ArrayList<>();

	public ObjectId getId() {
		return id;
	}

	public void setId(ObjectId id) {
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

	public List<VotingOptionDocument> getOptions() {
		return options;
	}

	public void setOptions(List<VotingOptionDocument> options) {
		this.options = options != null ? options : new ArrayList<>();
	}
}
