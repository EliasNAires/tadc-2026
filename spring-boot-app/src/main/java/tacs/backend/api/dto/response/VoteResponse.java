package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "VoteResponse", description = "Voto registrado o actualizado")
public record VoteResponse(
	@Schema(description = "Identificador publico del recurso (UUID)", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID externalId,
	@Schema(description = "Identificador publico de la votacion", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID votingExternalId,
	@Schema(description = "Identificador publico de la opcion votada", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID optionExternalId,
	@Schema(description = "Fecha de creacion en UTC", example = "2026-08-30T12:00:00Z")
	Instant createdAt,
	@Schema(description = "Fecha de ultima modificacion en UTC", example = "2026-08-30T12:00:00Z")
	Instant updatedAt
) {
}
