package tacs.backend.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(name = "AssignUserRoleRequest", description = "Nuevo permiso del usuario; solo USER o ADMIN")
public record AssignUserRoleRequest(
	@Schema(description = "Rol a asignar", example = "ADMIN", allowableValues = {"USER", "ADMIN"})
	@NotBlank String role
) {
}
