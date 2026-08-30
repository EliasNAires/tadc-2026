package tacs.backend.api.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "WeatherForecastResponse", description = "Pronostico evaluado contra las reglas climaticas de la actividad")
public record WeatherForecastResponse(
	@Schema(description = "Identificador publico de la actividad", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID activityExternalId,
	@Schema(description = "Momento del pronostico consultado, en UTC", example = "2026-09-12T18:00:00Z")
	Instant forecastFor,
	@Schema(description = "Probabilidad de lluvia pronosticada, en porcentaje", example = "20")
	BigDecimal rainProbability,
	@Schema(description = "Temperatura pronosticada, en grados Celsius", example = "24")
	BigDecimal temperature,
	@Schema(description = "Velocidad de viento pronosticada, en km/h", example = "15")
	BigDecimal windSpeed,
	@Schema(description = "Veredicto climatico contra las reglas de la actividad; UNAVAILABLE si ningun proveedor respondio (HTTP 200, no es error)",
		example = "ACCEPTABLE", allowableValues = {"ACCEPTABLE", "UNFAVORABLE", "UNAVAILABLE"})
	String evaluation
) {
}
