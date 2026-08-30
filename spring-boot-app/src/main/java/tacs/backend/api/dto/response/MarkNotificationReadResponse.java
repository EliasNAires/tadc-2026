package tacs.backend.api.dto.response;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "MarkNotificationReadResponse", description = "Confirmacion de lectura de una notificacion")
public record MarkNotificationReadResponse(
	@Schema(description = "Identificador publico de la notificacion", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
	UUID externalId,

	@Schema(description = "Siempre true; la operacion es idempotente", example = "true")
	boolean read
) {
}
