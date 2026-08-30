package tacs.backend.api.dto.response;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "CancelActivityResponse", description = "Resultado de la cancelacion de una actividad")
public record CancelActivityResponse(
	@Schema(description = "Identificador publico de la actividad cancelada", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID externalId,

	@Schema(description = "Estado resultante de la actividad", example = "CANCELADA",
		allowableValues = {"PROPUESTA", "CONFIRMADA", "REPROGRAMADA", "CANCELADA", "FINALIZADA"})
	String status
) {
}
