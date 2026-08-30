package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "VotingResultsResponse", description = "Resultado parcial o final de una votacion")
public record VotingResultsResponse(
	@Schema(description = "Identificador publico de la votacion", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID votingExternalId,
	@Schema(description = "Estado de la votacion", example = "OPEN",
		allowableValues = {"OPEN", "CLOSED", "RESOLVED"})
	String status,
	@Schema(description = "Alternativas de la votacion")
	List<ResultOptionResponse> options,
	@Schema(description = "Opcion ganadora, o null si la votacion sigue abierta o no hubo quorum")
	UUID winnerOptionExternalId
) {
	@Schema(name = "ResultOptionResponse", description = "Alternativa con su recuento de votos")
	public record ResultOptionResponse(
		@Schema(description = "Identificador publico de la opcion", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
		UUID externalId,

		@Schema(description = "Fecha y hora alternativa propuesta, en UTC", example = "2026-09-12T14:00:00Z")
		Instant proposedAt,

		@Schema(description = "Votos recibidos por la opcion", example = "3")
		long votesCount
	) {
	}
}
