package tacs.backend.api.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record WeatherForecastResponse(
	UUID activityExternalId,
	Instant forecastFor,
	BigDecimal rainProbability,
	BigDecimal temperature,
	BigDecimal windSpeed,
	String evaluation
) {
}
