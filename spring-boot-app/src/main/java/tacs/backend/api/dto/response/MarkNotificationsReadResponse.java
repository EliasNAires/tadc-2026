package tacs.backend.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "MarkNotificationsReadResponse", description = "Resultado de marcar varias notificaciones como leidas")
public record MarkNotificationsReadResponse(
	@Schema(description = "Cantidad de notificaciones marcadas como leidas", example = "3")
	int updated
) {
}
