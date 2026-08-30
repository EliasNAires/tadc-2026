package tacs.backend.api.dto.request;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(name = "CastVoteRequest", description = "Voto por una de las alternativas de la votacion")
public record CastVoteRequest(
	@Schema(description = "external_id de la opcion elegida; debe pertenecer a la votacion",
		example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	@NotNull UUID optionExternalId
) {
}
