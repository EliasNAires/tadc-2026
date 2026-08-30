package tacs.backend.api.mapper;

import java.time.Instant;
import java.util.UUID;

import tacs.backend.api.dto.response.ActivityResponse;
import tacs.backend.api.dto.response.ActivitySummaryResponse;
import tacs.backend.api.dto.response.JoinActivityResponse;
import tacs.backend.api.dto.response.JoinPreviewResponse;
import tacs.backend.api.dto.response.WeatherForecastResponse;
import tacs.backend.application.service.WeatherService;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.User;

public final class ActivityMapper {

	private ActivityMapper() {
	}

	public static ActivityResponse toResponse(Activity activity, User organizer, String currentUserId) {
		return toResponse(activity, organizer.getExternalId(), organizer.getUsername(), currentUserId);
	}

	public static ActivityResponse toResponse(Activity activity, UUID organizerExternalId, String organizerUsername, String currentUserId) {
		boolean isParticipant = currentUserId != null && activity.getParticipants().stream()
				.anyMatch(p -> currentUserId.equals(p.getUserId()));
		return new ActivityResponse(
			activity.getExternalId(),
			activity.getTitle(),
			activity.getDescription(),
			activity.getActivityType(),
			activity.getLocationName(),
			activity.getLatitude(),
			activity.getLongitude(),
			activity.getScheduledAt(),
			activity.getMinParticipants(),
			activity.getMaxParticipants(),
			activity.getStatus().name(),
			activity.getWarningAnticipation(),
			activity.getJoinClosesHoursBefore(),
			activity.getLeaveClosesHoursBefore(),
			activity.getVotingClosesHoursBefore(),
			activity.getRequiredQuorum(),
			activity.getMaxRainProbability(),
			activity.getMinTemperature(),
			activity.getMaxTemperature(),
			activity.getMaxWindSpeed(),
			activity.getMaxDaysAfter(),
			activity.getAllowedFrom(),
			activity.getAllowedTo(),
			organizerExternalId,
			organizerUsername,
			activity.participantsCount(),
			isParticipant,
			activity.getCreatedAt(),
			activity.getUpdatedAt()
		);
	}

	public static ActivitySummaryResponse toSummary(Activity activity) {
		return new ActivitySummaryResponse(
			activity.getExternalId(),
			activity.getTitle(),
			activity.getScheduledAt(),
			activity.getLocationName(),
			activity.getStatus().name(),
			activity.participantsCount(),
			activity.getMaxParticipants()
		);
	}

	public static JoinPreviewResponse toJoinPreview(Activity activity) {
		return new JoinPreviewResponse(
			activity.getExternalId(),
			activity.getTitle(),
			activity.getScheduledAt(),
			activity.getLocationName(),
			activity.getStatus().name(),
			activity.participantsCount(),
			activity.getMaxParticipants(),
			activity.getJoinClosesHoursBefore(),
			activity.getLeaveClosesHoursBefore()
		);
	}

	public static JoinActivityResponse toJoinResponse(Activity activity, String userId) {
		Instant joinedAt = activity.getParticipants().stream()
			.filter(participant -> userId.equals(participant.getUserId()))
			.map(participant -> participant.getJoinedAt())
			.findFirst()
			.orElse(null);
		return new JoinActivityResponse(activity.getExternalId(), activity.participantsCount(), joinedAt);
	}

	public static WeatherForecastResponse toWeatherResponse(WeatherService.WeatherResult result) {
		return new WeatherForecastResponse(
			result.activityExternalId(),
			result.forecastFor(),
			result.rainProbability(),
			result.temperature(),
			result.windSpeed(),
			result.evaluation().name()
		);
	}
}
