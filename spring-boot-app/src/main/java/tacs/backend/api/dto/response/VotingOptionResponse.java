package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "VotingOptionResponse", description = "Alternativa de reprogramacion; votesCount se omite si aun no aplica")
public record VotingOptionResponse(
	@Schema(description = "Identificador publico del recurso (UUID)", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID externalId,
	@Schema(description = "Fecha y hora alternativa propuesta, en UTC", example = "2026-09-12T14:00:00Z")
	Instant proposedAt,
	@Schema(description = "Origen de la alternativa", example = "AUTOMATIC",
		allowableValues = {"AUTOMATIC", "MANUAL", "KEEP"})
	String source,
	@Schema(description = "Cantidad de votos recibidos por la opcion", example = "3")
	Long votesCount
) {
	public VotingOptionResponse(UUID externalId, Instant proposedAt, String source) {
		this(externalId, proposedAt, source, null);
	}
}
