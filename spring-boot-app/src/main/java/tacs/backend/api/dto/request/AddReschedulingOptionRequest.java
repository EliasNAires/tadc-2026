package tacs.backend.api.dto.request;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(name = "AddReschedulingOptionRequest",
	description = "Alternativa manual de reprogramacion propuesta por el organizador")
public record AddReschedulingOptionRequest(
	@Schema(description = "Fecha y hora propuesta en UTC; debe caer dentro de la politica de reprogramacion",
		example = "2026-09-12T14:00:00Z")
	@NotNull Instant proposedAt
) {
}
