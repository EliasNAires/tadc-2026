package tacs.backend.api.dto.response;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

public record ActivityResponse(
	UUID externalId,
	String title,
	String description,
	String activityType,
	String locationName,
	BigDecimal latitude,
	BigDecimal longitude,
	Instant scheduledAt,
	int minParticipants,
	int maxParticipants,
	String status,
	Duration warningAnticipation,
	int joinClosesHoursBefore,
	int leaveClosesHoursBefore,
	int votingClosesHoursBefore,
	int requiredQuorum,
	BigDecimal maxRainProbability,
	BigDecimal minTemperature,
	BigDecimal maxTemperature,
	BigDecimal maxWindSpeed,
	int maxDaysAfter,
	LocalTime allowedFrom,
	LocalTime allowedTo,
	UUID organizerExternalId,
	String organizerUsername,
	int participantsCount,
	boolean currentUserParticipant,
	Instant createdAt,
	Instant updatedAt
) {
}
