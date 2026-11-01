package tacs.backend.infrastructure.persistence.mongodb;

import java.util.ArrayList;
import java.util.List;

import org.bson.types.ObjectId;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityParticipant;
import tacs.backend.domain.model.Notification;
import tacs.backend.domain.model.User;
import tacs.backend.domain.model.Vote;
import tacs.backend.domain.model.Voting;
import tacs.backend.domain.model.VotingOption;
import tacs.backend.domain.model.WeatherObservation;

final class DocumentMapper {

	private DocumentMapper() {
	}

	static String toDomainId(ObjectId id) {
		return id == null ? null : id.toHexString();
	}

	static ObjectId toObjectId(String id) {
		if (id == null || id.isBlank()) {
			return null;
		}
		return new ObjectId(id);
	}

	static UserDocument toDocument(User user) {
		UserDocument doc = new UserDocument();
		doc.setId(user.getId());
		doc.setUsername(user.getUsername());
		doc.setPasswordHash(user.getPasswordHash());
		doc.setPhone(user.getPhone());
		doc.setEmail(user.getEmail());
		doc.setRole(user.getRole());
		doc.setCreatedAt(user.getCreatedAt());
		doc.setTelegramChatId(user.getTelegramChatId());
		doc.setWeatherProvider(user.getWeatherProvider());
		return doc;
	}

	static User toDomain(UserDocument doc) {
		User user = new User();
		user.setId(doc.getId());
		user.setUsername(doc.getUsername());
		user.setPasswordHash(doc.getPasswordHash());
		user.setPhone(doc.getPhone());
		user.setEmail(doc.getEmail());
		user.setRole(doc.getRole());
		user.setCreatedAt(doc.getCreatedAt());
		user.setTelegramChatId(doc.getTelegramChatId());
		// Documentos anteriores a la entrega 4 no tienen el campo: se leen como CURRENT (ADR-048).
		user.setWeatherProvider(doc.getWeatherProvider());
		return user;
	}

	static ActivityDocument toDocument(Activity activity) {
		ActivityDocument doc = new ActivityDocument();
		doc.setId(toObjectId(activity.getId()));
		doc.setExternalId(activity.getExternalId());
		doc.setOrganizerId(activity.getOrganizerId());
		doc.setTitle(activity.getTitle());
		doc.setDescription(activity.getDescription());
		doc.setActivityType(activity.getActivityType());
		doc.setLocationName(activity.getLocationName());
		doc.setLatitude(activity.getLatitude());
		doc.setLongitude(activity.getLongitude());
		doc.setScheduledAt(activity.getScheduledAt());
		doc.setMinParticipants(activity.getMinParticipants());
		doc.setMaxParticipants(activity.getMaxParticipants());
		doc.setStatus(activity.getStatus());
		doc.setWarningAnticipation(activity.getWarningAnticipation());
		doc.setJoinClosesHoursBefore(activity.getJoinClosesHoursBefore());
		doc.setLeaveClosesHoursBefore(activity.getLeaveClosesHoursBefore());
		doc.setVotingClosesHoursBefore(activity.getVotingClosesHoursBefore());
		doc.setRequiredQuorum(activity.getRequiredQuorum());
		doc.setMaxRainProbability(activity.getMaxRainProbability());
		doc.setMinTemperature(activity.getMinTemperature());
		doc.setMaxTemperature(activity.getMaxTemperature());
		doc.setMaxWindSpeed(activity.getMaxWindSpeed());
		doc.setMaxDaysAfter(activity.getMaxDaysAfter());
		doc.setAllowedFrom(activity.getAllowedFrom());
		doc.setAllowedTo(activity.getAllowedTo());
		doc.setParticipants(toParticipantDocuments(activity.getParticipants()));
		doc.setCreatedAt(activity.getCreatedAt());
		doc.setUpdatedAt(activity.getUpdatedAt());
		doc.setVersion(activity.getVersion());
		return doc;
	}

	static Activity toDomain(ActivityDocument doc) {
		Activity activity = new Activity();
		activity.setId(toDomainId(doc.getId()));
		activity.setVersion(doc.getVersion());
		activity.setExternalId(doc.getExternalId());
		activity.setOrganizerId(doc.getOrganizerId());
		activity.setTitle(doc.getTitle());
		activity.setDescription(doc.getDescription());
		activity.setActivityType(doc.getActivityType());
		activity.setLocationName(doc.getLocationName());
		activity.setLatitude(doc.getLatitude());
		activity.setLongitude(doc.getLongitude());
		activity.setScheduledAt(doc.getScheduledAt());
		activity.setMinParticipants(doc.getMinParticipants());
		activity.setMaxParticipants(doc.getMaxParticipants());
		activity.setStatus(doc.getStatus());
		activity.setWarningAnticipation(doc.getWarningAnticipation());
		activity.setJoinClosesHoursBefore(doc.getJoinClosesHoursBefore());
		activity.setLeaveClosesHoursBefore(doc.getLeaveClosesHoursBefore());
		activity.setVotingClosesHoursBefore(doc.getVotingClosesHoursBefore());
		activity.setRequiredQuorum(doc.getRequiredQuorum());
		activity.setMaxRainProbability(doc.getMaxRainProbability());
		activity.setMinTemperature(doc.getMinTemperature());
		activity.setMaxTemperature(doc.getMaxTemperature());
		activity.setMaxWindSpeed(doc.getMaxWindSpeed());
		activity.setMaxDaysAfter(doc.getMaxDaysAfter());
		activity.setAllowedFrom(doc.getAllowedFrom());
		activity.setAllowedTo(doc.getAllowedTo());
		activity.setParticipants(toParticipants(doc.getParticipants()));
		activity.setCreatedAt(doc.getCreatedAt());
		activity.setUpdatedAt(doc.getUpdatedAt());
		return activity;
	}

	static VotingDocument toDocument(Voting voting) {
		VotingDocument doc = new VotingDocument();
		doc.setId(toObjectId(voting.getId()));
		doc.setVersion(voting.getVersion());
		doc.setExternalId(voting.getExternalId());
		doc.setActivityId(voting.getActivityId());
		doc.setStatus(voting.getStatus());
		doc.setOpenedAt(voting.getOpenedAt());
		doc.setClosesAt(voting.getClosesAt());
		doc.setRequiredQuorum(voting.getRequiredQuorum());
		doc.setWinnerOptionExternalId(voting.getWinnerOptionExternalId());
		doc.setOptions(toOptionDocuments(voting.getOptions()));
		return doc;
	}

	static Voting toDomain(VotingDocument doc) {
		Voting voting = new Voting();
		voting.setId(toDomainId(doc.getId()));
		voting.setVersion(doc.getVersion());
		voting.setExternalId(doc.getExternalId());
		voting.setActivityId(doc.getActivityId());
		voting.setStatus(doc.getStatus());
		voting.setOpenedAt(doc.getOpenedAt());
		voting.setClosesAt(doc.getClosesAt());
		voting.setRequiredQuorum(doc.getRequiredQuorum());
		voting.setWinnerOptionExternalId(doc.getWinnerOptionExternalId());
		voting.setOptions(toOptions(doc.getOptions()));
		return voting;
	}

	static VoteDocument toDocument(Vote vote) {
		VoteDocument doc = new VoteDocument();
		doc.setId(toObjectId(vote.getId()));
		doc.setExternalId(vote.getExternalId());
		doc.setVotingId(vote.getVotingId());
		doc.setOptionExternalId(vote.getOptionExternalId());
		doc.setUserId(vote.getUserId());
		doc.setCreatedAt(vote.getCreatedAt());
		doc.setUpdatedAt(vote.getUpdatedAt());
		return doc;
	}

	static Vote toDomain(VoteDocument doc) {
		Vote vote = new Vote();
		vote.setId(toDomainId(doc.getId()));
		vote.setExternalId(doc.getExternalId());
		vote.setVotingId(doc.getVotingId());
		vote.setOptionExternalId(doc.getOptionExternalId());
		vote.setUserId(doc.getUserId());
		vote.setCreatedAt(doc.getCreatedAt());
		vote.setUpdatedAt(doc.getUpdatedAt());
		return vote;
	}

	static NotificationDocument toDocument(Notification notification) {
		NotificationDocument doc = new NotificationDocument();
		doc.setId(toObjectId(notification.getId()));
		doc.setExternalId(notification.getExternalId());
		doc.setUserId(notification.getUserId());
		doc.setActivityId(notification.getActivityId());
		doc.setVotingId(notification.getVotingId());
		doc.setType(notification.getType());
		doc.setStatus(notification.getStatus());
		doc.setRead(notification.isRead());
		doc.setCreatedAt(notification.getCreatedAt());
		doc.setSentAt(notification.getSentAt());
		doc.setScheduledAt(notification.getScheduledAt());
		return doc;
	}

	static Notification toDomain(NotificationDocument doc) {
		Notification notification = new Notification();
		notification.setId(toDomainId(doc.getId()));
		notification.setExternalId(doc.getExternalId());
		notification.setUserId(doc.getUserId());
		notification.setActivityId(doc.getActivityId());
		notification.setVotingId(doc.getVotingId());
		notification.setType(doc.getType());
		notification.setStatus(doc.getStatus());
		notification.setRead(doc.isRead());
		notification.setCreatedAt(doc.getCreatedAt());
		notification.setSentAt(doc.getSentAt());
		notification.setScheduledAt(doc.getScheduledAt());
		return notification;
	}

	static WeatherObservationDocument toDocument(WeatherObservation observation) {
		WeatherObservationDocument doc = new WeatherObservationDocument();
		doc.setId(toObjectId(observation.getId()));
		doc.setActivityId(observation.getActivityId());
		doc.setForecastFor(observation.getForecastFor());
		doc.setFetchedAt(observation.getFetchedAt());
		doc.setRainProbability(observation.getRainProbability());
		doc.setTemperature(observation.getTemperature());
		doc.setWindSpeed(observation.getWindSpeed());
		doc.setEvaluationResult(observation.getEvaluationResult());
		doc.setSource(observation.getSource());
		return doc;
	}

	static WeatherObservation toDomain(WeatherObservationDocument doc) {
		WeatherObservation observation = new WeatherObservation();
		observation.setId(toDomainId(doc.getId()));
		observation.setActivityId(doc.getActivityId());
		observation.setForecastFor(doc.getForecastFor());
		observation.setFetchedAt(doc.getFetchedAt());
		observation.setRainProbability(doc.getRainProbability());
		observation.setTemperature(doc.getTemperature());
		observation.setWindSpeed(doc.getWindSpeed());
		observation.setEvaluationResult(doc.getEvaluationResult());
		observation.setSource(doc.getSource());
		return observation;
	}

	private static List<ActivityParticipantDocument> toParticipantDocuments(List<ActivityParticipant> participants) {
		if (participants == null || participants.isEmpty()) {
			return new ArrayList<>();
		}
		List<ActivityParticipantDocument> result = new ArrayList<>(participants.size());
		for (ActivityParticipant participant : participants) {
			result.add(new ActivityParticipantDocument(participant.getUserId(), participant.getJoinedAt()));
		}
		return result;
	}

	private static List<ActivityParticipant> toParticipants(List<ActivityParticipantDocument> documents) {
		if (documents == null || documents.isEmpty()) {
			return new ArrayList<>();
		}
		List<ActivityParticipant> result = new ArrayList<>(documents.size());
		for (ActivityParticipantDocument document : documents) {
			result.add(new ActivityParticipant(document.getUserId(), document.getJoinedAt()));
		}
		return result;
	}

	private static List<VotingOptionDocument> toOptionDocuments(List<VotingOption> options) {
		if (options == null || options.isEmpty()) {
			return new ArrayList<>();
		}
		List<VotingOptionDocument> result = new ArrayList<>(options.size());
		for (VotingOption option : options) {
			result.add(new VotingOptionDocument(option.getExternalId(), option.getProposedAt(), option.getSource()));
		}
		return result;
	}

	private static List<VotingOption> toOptions(List<VotingOptionDocument> documents) {
		if (documents == null || documents.isEmpty()) {
			return new ArrayList<>();
		}
		List<VotingOption> result = new ArrayList<>(documents.size());
		for (VotingOptionDocument document : documents) {
			result.add(new VotingOption(document.getExternalId(), document.getProposedAt(), document.getSource()));
		}
		return result;
	}
}
