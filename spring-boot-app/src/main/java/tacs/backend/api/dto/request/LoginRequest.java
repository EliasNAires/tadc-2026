package tacs.backend.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(name = "LoginRequest", description = "Credenciales para iniciar sesion")
public record LoginRequest(
	@Schema(description = "Email registrado", example = "ana@example.com")
	@NotBlank String email,

	@Schema(description = "Contrasena del usuario", example = "secreto123", format = "password")
	@NotBlank String password
) {
}
