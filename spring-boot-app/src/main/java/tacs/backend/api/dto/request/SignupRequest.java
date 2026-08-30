package tacs.backend.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Alta de usuario (ADR-039): solo email y contraseña.
 *
 * <p>Sin validación de formato de email a propósito: la validación real de un email es mandar un
 * mail de confirmación, cosa que este TP no hace, y el regex solo produce falsos negativos.
 */
@Schema(name = "SignupRequest", description = "Alta de usuario; el rol siempre es USER (ADR-039)")
public record SignupRequest(
	@Schema(description = "Email del nuevo usuario; unico, comparacion case-insensitive",
		example = "ana@example.com")
	@NotBlank String email,

	@Schema(description = "Contrasena de al menos 3 caracteres", example = "secreto123",
		minLength = 3, format = "password")
	@NotBlank @Size(min = 3) String password
) {
}
