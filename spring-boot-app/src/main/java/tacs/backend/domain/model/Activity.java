package tacs.backend.domain.model;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class Activity {

	private String id;
	private Long version;
	private UUID externalId;
	private UUID organizerId;
	private String title;
	private String description;
	private String activityType;
	private String locationName;
	private BigDecimal latitude;
	private BigDecimal longitude;
	private Instant scheduledAt;
	private int minParticipants;
	private int maxParticipants;
	private ActivityStatus status;
	private Duration warningAnticipation;
	private int joinClosesHoursBefore;
	private int leaveClosesHoursBefore;
	private int votingClosesHoursBefore;
	private int requiredQuorum;
	private BigDecimal maxRainProbability;
	private BigDecimal minTemperature;
	private BigDecimal maxTemperature;
	private BigDecimal maxWindSpeed;
	private int maxDaysAfter;
	private LocalTime allowedFrom;
	private LocalTime allowedTo;
	private List<ActivityParticipant> participants = new ArrayList<>();
	private Instant createdAt;
	private Instant updatedAt;

	public Activity() {
	}

	public int participantsCount() {
		return participants.size();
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

	public UUID getOrganizerId() {
		return organizerId;
	}

	public void setOrganizerId(UUID organizerId) {
		this.organizerId = organizerId;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public String getActivityType() {
		return activityType;
	}

	public void setActivityType(String activityType) {
		this.activityType = activityType;
	}

	public String getLocationName() {
		return locationName;
	}

	public void setLocationName(String locationName) {
		this.locationName = locationName;
	}

	public BigDecimal getLatitude() {
		return latitude;
	}

	public void setLatitude(BigDecimal latitude) {
		this.latitude = latitude;
	}

	public BigDecimal getLongitude() {
		return longitude;
	}

	public void setLongitude(BigDecimal longitude) {
		this.longitude = longitude;
	}

	public Instant getScheduledAt() {
		return scheduledAt;
	}

	public void setScheduledAt(Instant scheduledAt) {
		this.scheduledAt = scheduledAt;
	}

	public int getMinParticipants() {
		return minParticipants;
	}

	public void setMinParticipants(int minParticipants) {
		this.minParticipants = minParticipants;
	}

	public int getMaxParticipants() {
		return maxParticipants;
	}

	public void setMaxParticipants(int maxParticipants) {
		this.maxParticipants = maxParticipants;
	}

	public ActivityStatus getStatus() {
		return status;
	}

	public void setStatus(ActivityStatus status) {
		this.status = status;
	}

	public Duration getWarningAnticipation() {
		return warningAnticipation;
	}

	public void setWarningAnticipation(Duration warningAnticipation) {
		this.warningAnticipation = warningAnticipation;
	}

	public int getJoinClosesHoursBefore() {
		return joinClosesHoursBefore;
	}

	public void setJoinClosesHoursBefore(int joinClosesHoursBefore) {
		this.joinClosesHoursBefore = joinClosesHoursBefore;
	}

	public int getLeaveClosesHoursBefore() {
		return leaveClosesHoursBefore;
	}

	public void setLeaveClosesHoursBefore(int leaveClosesHoursBefore) {
		this.leaveClosesHoursBefore = leaveClosesHoursBefore;
	}

	public int getVotingClosesHoursBefore() {
		return votingClosesHoursBefore;
	}

	public void setVotingClosesHoursBefore(int votingClosesHoursBefore) {
		this.votingClosesHoursBefore = votingClosesHoursBefore;
	}

	public int getRequiredQuorum() {
		return requiredQuorum;
	}

	public void setRequiredQuorum(int requiredQuorum) {
		this.requiredQuorum = requiredQuorum;
	}

	public BigDecimal getMaxRainProbability() {
		return maxRainProbability;
	}

	public void setMaxRainProbability(BigDecimal maxRainProbability) {
		this.maxRainProbability = maxRainProbability;
	}

	public BigDecimal getMinTemperature() {
		return minTemperature;
	}

	public void setMinTemperature(BigDecimal minTemperature) {
		this.minTemperature = minTemperature;
	}

	public BigDecimal getMaxTemperature() {
		return maxTemperature;
	}

	public void setMaxTemperature(BigDecimal maxTemperature) {
		this.maxTemperature = maxTemperature;
	}

	public BigDecimal getMaxWindSpeed() {
		return maxWindSpeed;
	}

	public void setMaxWindSpeed(BigDecimal maxWindSpeed) {
		this.maxWindSpeed = maxWindSpeed;
	}

	public int getMaxDaysAfter() {
		return maxDaysAfter;
	}

	public void setMaxDaysAfter(int maxDaysAfter) {
		this.maxDaysAfter = maxDaysAfter;
	}

	public LocalTime getAllowedFrom() {
		return allowedFrom;
	}

	public void setAllowedFrom(LocalTime allowedFrom) {
		this.allowedFrom = allowedFrom;
	}

	public LocalTime getAllowedTo() {
		return allowedTo;
	}

	public void setAllowedTo(LocalTime allowedTo) {
		this.allowedTo = allowedTo;
	}

	public List<ActivityParticipant> getParticipants() {
		return participants;
	}

	public void setParticipants(List<ActivityParticipant> participants) {
		this.participants = participants != null ? participants : new ArrayList<>();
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
		if (!(o instanceof Activity activity)) {
			return false;
		}
		return Objects.equals(id, activity.id);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id);
	}
}
