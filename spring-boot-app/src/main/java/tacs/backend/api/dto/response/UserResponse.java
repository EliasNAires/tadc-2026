package tacs.backend.api.dto.response;

import java.util.UUID;

import tacs.backend.domain.model.Role;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "UserResponse", description = "Datos publicos de un usuario; nunca incluye el hash de contrasena")
public record UserResponse(
	UUID id,
	@Schema(description = "Nombre visible del usuario", example = "ana")
	String username,
	@Schema(description = "Email del usuario", example = "ana@example.com")
	String email,
	@Schema(description = "Rol del usuario en la plataforma", example = "USER",
		allowableValues = {"USER", "ADMIN"})
	Role role
) {
}
