package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "MyActivityItemResponse", description = "Actividad del usuario, con su rol y su votacion abierta si la hay")
public record MyActivityItemResponse(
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
	@Schema(description = "Vinculo del usuario con la actividad; si organiza y participa, es ORGANIZER",
		example = "ORGANIZER", allowableValues = {"ORGANIZER", "PARTICIPANT"})
	String role,
	@Schema(description = "Votacion abierta de la actividad, o null si no hay ninguna")
	UUID openVotingExternalId
) {
}
