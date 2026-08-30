package tacs.backend.api.dto.request;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "MarkNotificationsReadRequest",
	description = "Notificaciones a marcar como leidas; la operacion es idempotente")
public record MarkNotificationsReadRequest(
	@Schema(description = "external_id de las notificaciones del usuario autenticado",
		example = "[\"3fa85f64-5717-4562-b3fc-2c963f66afa6\"]")
	List<UUID> externalIds
) {
}
