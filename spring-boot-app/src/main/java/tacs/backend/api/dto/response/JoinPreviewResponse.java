package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "JoinPreviewResponse", description = "Datos publicos de la actividad para la landing de invitacion")
public record JoinPreviewResponse(
	@Schema(description = "Identificador publico del recurso (UUID)", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID externalId,
	@Schema(description = "Titulo de la actividad", example = "Asado en el parque")
	String title,
	@Schema(description = "Fecha y hora de la actividad en UTC", example = "2026-09-12T18:00:00Z")
	Instant scheduledAt,
	@Schema(description = "Nombre del lugar", example = "Parque Centenario")
	String locationName,
	@Schema(description = "Estado de la actividad", example = "CONFIRMADA",
		allowableValues = {"PROPUESTA", "CONFIRMADA", "REPROGRAMADA", "CANCELADA", "FINALIZADA"})
	String status,
	@Schema(description = "Participantes activos en este momento", example = "7")
	int participantsCount,
	@Schema(description = "Cupo maximo", example = "12")
	int maxParticipants,
	@Schema(description = "Horas antes del inicio en que cierran las altas", example = "12")
	int joinClosesHoursBefore,
	@Schema(description = "Horas antes del inicio en que cierran las bajas", example = "6")
	int leaveClosesHoursBefore
) {
}
