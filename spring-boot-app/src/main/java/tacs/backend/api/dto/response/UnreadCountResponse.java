package tacs.backend.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "UnreadCountResponse", description = "Cantidad de notificaciones no leidas del usuario")
public record UnreadCountResponse(
	@Schema(description = "Total de notificaciones no leidas", example = "3")
	long unreadCount
) {
}
