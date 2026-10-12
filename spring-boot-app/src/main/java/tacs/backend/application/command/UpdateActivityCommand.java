package tacs.backend.application.command;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

public record UpdateActivityCommand(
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
	UUID actorUserId
) {
}
