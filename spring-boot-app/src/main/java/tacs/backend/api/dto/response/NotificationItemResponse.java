package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "NotificationItemResponse", description = "Notificacion del usuario autenticado")
public record NotificationItemResponse(
	@Schema(description = "Identificador publico del recurso (UUID)", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID externalId,
	@Schema(description = "Tipo de notificacion", example = "UNFAVORABLE_WEATHER",
		allowableValues = {"STARTING_SOON", "RESCHEDULED", "MAINTAINED", "CANCELLED", "UNFAVORABLE_WEATHER", "VOTING_OPENED"})
	String type,
	@Schema(description = "Indica si la notificacion fue leida", example = "true")
	boolean read,
	@Schema(description = "Fecha de creacion en UTC", example = "2026-08-30T12:00:00Z")
	Instant createdAt,
	@Schema(description = "Identificador publico de la actividad", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID activityExternalId,
	@Schema(description = "Identificador publico de la votacion", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID votingExternalId,
	@Schema(description = "Titulo descriptivo de la notificacion", example = "Actividad cancelada")
	String title,
	@Schema(description = "Titulo de la actividad asociada", example = "Asado en el parque")
	String activityTitle,
	@Schema(description = "Accion sugerida para la notificacion", example = "VIEW_ACTIVITY", allowableValues = {"VIEW_ACTIVITY", "VOTE"})
	String cta
) {
}
