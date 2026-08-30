package tacs.backend.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Alta de usuario (ADR-037): solo email y contraseña.
 *
 * <p>Sin validación de formato de email a propósito: la validación real de un email es mandar un
 * mail de confirmación, cosa que este TP no hace, y el regex solo produce falsos negativos.
 */
public record SignupRequest(
	@NotBlank String email,
	@NotBlank @Size(min = 3) String password
) {
}
