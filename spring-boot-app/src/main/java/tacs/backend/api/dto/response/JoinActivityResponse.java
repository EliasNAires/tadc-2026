package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "JoinActivityResponse", description = "Confirmacion de alta como participante")
public record JoinActivityResponse(
	@Schema(description = "Identificador publico de la actividad", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID activityExternalId,
	@Schema(description = "Participantes activos en este momento", example = "7")
	int participantsCount,
	@Schema(description = "Momento en que el usuario se sumo, en UTC", example = "2026-08-30T12:00:00Z")
	Instant joinedAt
) {
}
