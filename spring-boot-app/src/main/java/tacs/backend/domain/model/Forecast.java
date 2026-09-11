package tacs.backend.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

public record Forecast(
	Instant forecastFor,
	BigDecimal rainProbability,
	BigDecimal temperature,
	BigDecimal windSpeed,
	WeatherSource source
) {
}
