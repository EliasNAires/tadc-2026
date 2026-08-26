package tacs.backend.api.dto.request;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateActivityRequest(
	@NotBlank String title,
	String description,
	@NotBlank String activityType,
	@NotBlank String locationName,
	@NotNull BigDecimal latitude,
	@NotNull BigDecimal longitude,
	@NotNull Instant scheduledAt,
	@Min(1) int minParticipants,
	@Min(1) int maxParticipants,
	@NotNull Duration warningAnticipation,
	@Min(1) int joinClosesHoursBefore,
	@Min(1) int leaveClosesHoursBefore,
	@Min(1) int votingClosesHoursBefore,
	@Min(1) int requiredQuorum,
	@NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal maxRainProbability,
	@NotNull BigDecimal minTemperature,
	@NotNull BigDecimal maxTemperature,
	@NotNull BigDecimal maxWindSpeed,
	@Min(1) int maxDaysAfter,
	@NotNull LocalTime allowedFrom,
	@NotNull LocalTime allowedTo
) {
}
