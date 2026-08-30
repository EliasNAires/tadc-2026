package tacs.backend.api.dto.response;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "AddReschedulingOptionResponse", description = "Alternativa manual agregada a una votacion abierta")
public record AddReschedulingOptionResponse(
	@Schema(description = "Identificador publico de la votacion", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID votingExternalId,
	@Schema(description = "Alternativa agregada")
	VotingOptionResponse option
) {
}
