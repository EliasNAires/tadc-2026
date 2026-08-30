package tacs.backend.api.dto.response;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ActivityResponse", description = "Detalle completo de una actividad, con sus reglas climaticas y su politica de reprogramacion")
public record ActivityResponse(
	@Schema(description = "Identificador publico del recurso (UUID)", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID externalId,
	@Schema(description = "Titulo de la actividad", example = "Asado en el parque")
	String title,
	@Schema(description = "Descripcion libre", example = "Traemos parrilla y reposeras")
	String description,
	@Schema(description = "Tipo de actividad (ADR-036)", example = "AIRE_LIBRE")
	String activityType,
	@Schema(description = "Nombre del lugar", example = "Parque Centenario")
	String locationName,
	@Schema(description = "Latitud del lugar", example = "-34.606")
	BigDecimal latitude,
	@Schema(description = "Longitud del lugar", example = "-58.436")
	BigDecimal longitude,
	@Schema(description = "Fecha y hora de la actividad en UTC", example = "2026-09-12T18:00:00Z")
	Instant scheduledAt,
	@Schema(description = "Minimo de participantes", example = "4")
	int minParticipants,
	@Schema(description = "Cupo maximo", example = "12")
	int maxParticipants,
	@Schema(description = "Estado de la actividad", example = "CONFIRMADA",
		allowableValues = {"PROPUESTA", "CONFIRMADA", "REPROGRAMADA", "CANCELADA", "FINALIZADA"})
	String status,
	@Schema(description = "Anticipacion del aviso por mal clima, en ISO-8601", example = "PT24H")
	Duration warningAnticipation,
	@Schema(description = "Horas antes del inicio en que cierran las altas", example = "12")
	int joinClosesHoursBefore,
	@Schema(description = "Horas antes del inicio en que cierran las bajas", example = "6")
	int leaveClosesHoursBefore,
	@Schema(description = "Horas antes del inicio en que cierra la votacion", example = "6")
	int votingClosesHoursBefore,
	@Schema(description = "Votos necesarios para que una alternativa gane", example = "4")
	int requiredQuorum,
	@Schema(description = "Probabilidad de lluvia maxima aceptada, en porcentaje", example = "40")
	BigDecimal maxRainProbability,
	@Schema(description = "Temperatura minima aceptada, en grados Celsius", example = "12")
	BigDecimal minTemperature,
	@Schema(description = "Temperatura maxima aceptada, en grados Celsius", example = "32")
	BigDecimal maxTemperature,
	@Schema(description = "Velocidad de viento maxima aceptada, en km/h", example = "30")
	BigDecimal maxWindSpeed,
	@Schema(description = "Dias posteriores admitidos al reprogramar", example = "7")
	int maxDaysAfter,
	@Schema(description = "Hora mas temprana admitida al reprogramar", example = "10:00:00")
	LocalTime allowedFrom,
	@Schema(description = "Hora mas tardia admitida al reprogramar", example = "20:00:00")
	LocalTime allowedTo,
	@Schema(description = "Identificador publico del organizador", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID organizerId,
	@Schema(description = "Nombre visible del organizador", example = "ana")
	String organizerUsername,
	@Schema(description = "Participantes activos en este momento", example = "7")
	int participantsCount,
	@Schema(description = "Indica si el usuario autenticado participa de la actividad", example = "true")
	boolean currentUserParticipant,
	@Schema(description = "Fecha de creacion en UTC", example = "2026-08-30T12:00:00Z")
	Instant createdAt,
	@Schema(description = "Fecha de ultima modificacion en UTC", example = "2026-08-30T12:00:00Z")
	Instant updatedAt
) {
}
