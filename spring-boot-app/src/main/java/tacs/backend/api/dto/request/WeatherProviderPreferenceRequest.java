package tacs.backend.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(name = "WeatherProviderPreferenceRequest",
	description = "Proveedor de clima que la aplicación usa para el usuario autenticado (F-029)")
public record WeatherProviderPreferenceRequest(
	@Schema(description = "CURRENT es la cadena de proveedores actual; LEGACY es el proveedor heredado",
		example = "LEGACY", allowableValues = {"CURRENT", "LEGACY"})
	@NotBlank String provider
) {
}
