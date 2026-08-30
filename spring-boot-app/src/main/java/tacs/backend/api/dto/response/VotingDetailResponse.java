package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "VotingDetailResponse", description = "Detalle de una votacion con sus opciones")
public record VotingDetailResponse(
	@Schema(description = "Identificador publico del recurso (UUID)", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID externalId,
	@Schema(description = "Identificador publico de la actividad", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID activityExternalId,
	@Schema(description = "Estado de la votacion", example = "OPEN",
		allowableValues = {"OPEN", "CLOSED", "RESOLVED"})
	String status,
	@Schema(description = "Momento de apertura de la votacion, en UTC", example = "2026-09-05T10:00:00Z")
	Instant openedAt,
	@Schema(description = "Momento de cierre programado de la votacion, en UTC", example = "2026-09-06T10:00:00Z")
	Instant closesAt,
	@Schema(description = "Votos necesarios para que una alternativa gane", example = "4")
	int requiredQuorum,
	@Schema(description = "Alternativas de la votacion")
	List<VotingOptionResponse> options,
	@Schema(description = "Opcion votada por el usuario autenticado, o null si aun no voto")
	UUID currentUserOptionExternalId
) {
}
