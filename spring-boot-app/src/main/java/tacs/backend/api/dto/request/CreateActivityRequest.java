package tacs.backend.api.dto.request;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(name = "CreateActivityRequest",
	description = "Alta de actividad con sus reglas climaticas y su politica de reprogramacion. "
		+ "Reglas: minParticipants <= requiredQuorum <= maxParticipants (HTTP 400 VALIDATION_ERROR si no se cumple)")
public record CreateActivityRequest(
	@Schema(description = "Titulo visible de la actividad", example = "Asado en el parque")
	@NotBlank String title,

	@Schema(description = "Descripcion libre", example = "Traemos parrilla y reposeras")
	String description,

	@Schema(description = "Tipo de actividad; catalogo cerrado (ADR-036)",
		example = "AIRE_LIBRE", allowableValues = {"AIRE_LIBRE", "TECHADA", "MIXTA"})
	@NotBlank String activityType,

	@Schema(description = "Nombre del lugar elegido", example = "Parque Centenario")
	@NotBlank String locationName,

	@Schema(description = "Latitud del lugar; obligatoria para consultar el pronostico (ADR-034)",
		example = "-34.606")
	@NotNull BigDecimal latitude,

	@Schema(description = "Longitud del lugar; obligatoria para consultar el pronostico (ADR-034)",
		example = "-58.436")
	@NotNull BigDecimal longitude,

	@Schema(description = "Fecha y hora de la actividad en UTC", example = "2026-09-12T18:00:00Z")
	@NotNull Instant scheduledAt,

	@Schema(description = "Minimo de participantes para que la actividad se sostenga",
		example = "4", minimum = "1")
	@Min(1) int minParticipants,

	@Schema(description = "Cupo maximo; debe ser mayor o igual a minParticipants",
		example = "12", minimum = "1")
	@Min(1) int maxParticipants,

	@Schema(description = "Anticipacion con la que avisar si el pronostico es desfavorable, en formato ISO-8601 (ADR-032)",
		example = "PT24H")
	@NotNull Duration warningAnticipation,

	@Schema(description = "Horas antes del inicio en que se cierran las altas de participantes (ADR-031)",
		example = "12", minimum = "1")
	@Min(1) int joinClosesHoursBefore,

	@Schema(description = "Horas antes del inicio en que se cierran las bajas de participantes (ADR-031)",
		example = "6", minimum = "1")
	@Min(1) int leaveClosesHoursBefore,

	@Schema(description = "Horas antes del inicio en que se cierra la votacion de reprogramacion (ADR-019)",
		example = "6", minimum = "1")
	@Min(1) int votingClosesHoursBefore,

	@Schema(description = "Votos necesarios para que una alternativa gane; entre minParticipants y maxParticipants (ADR-019)",
		example = "4", minimum = "1")
	@Min(1) int requiredQuorum,

	@Schema(description = "Probabilidad de lluvia maxima aceptada, en porcentaje",
		example = "40", minimum = "0", maximum = "100")
	@NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal maxRainProbability,

	@Schema(description = "Temperatura minima aceptada, en grados Celsius", example = "12")
	@NotNull BigDecimal minTemperature,

	@Schema(description = "Temperatura maxima aceptada, en grados Celsius", example = "32")
	@NotNull BigDecimal maxTemperature,

	@Schema(description = "Velocidad de viento maxima aceptada, en km/h", example = "30")
	@NotNull BigDecimal maxWindSpeed,

	@Schema(description = "Cuantos dias despues de la fecha original se admite reprogramar",
		example = "7", minimum = "1")
	@Min(1) int maxDaysAfter,

	@Schema(description = "Hora mas temprana admitida al reprogramar", example = "10:00:00")
	@NotNull LocalTime allowedFrom,

	@Schema(description = "Hora mas tardia admitida al reprogramar", example = "20:00:00")
	@NotNull LocalTime allowedTo
) {
}
