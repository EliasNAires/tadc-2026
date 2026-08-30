package tacs.backend.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "TokenResponse", description = "JWT emitido junto con los datos publicos del usuario")
public record TokenResponse(
	@Schema(description = "JWT de acceso", example = "eyJhbGciOiJIUzI1NiJ9...")
	String token,
	@Schema(description = "Esquema de autorizacion a usar en el header", example = "Bearer")
	String tokenType,
	@Schema(description = "Datos publicos del usuario autenticado")
	UserResponse user
) {
}
