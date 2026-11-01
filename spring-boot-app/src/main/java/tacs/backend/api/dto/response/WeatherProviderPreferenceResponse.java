package tacs.backend.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "WeatherProviderPreferenceResponse",
	description = "Proveedor de clima elegido por el usuario autenticado (F-029)")
public record WeatherProviderPreferenceResponse(
	@Schema(description = "Preferencia vigente; CURRENT por defecto (ADR-048)",
		example = "CURRENT", allowableValues = {"CURRENT", "LEGACY"})
	String provider
) {
}
