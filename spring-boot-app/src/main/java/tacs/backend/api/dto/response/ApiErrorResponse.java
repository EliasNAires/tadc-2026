package tacs.backend.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Cuerpo unico de las respuestas de error funcionales bajo /api/**.
 * Se publica en OpenAPI como "ApiError" segun docs/arquitecture/error_catalog.md.
 */
@Schema(name = "ApiError", description = "Error funcional de la API")
public record ApiErrorResponse(
	@Schema(description = "Codigo estable en UPPER_SNAKE_CASE", example = "ACTIVITY_NOT_FOUND")
	String code,

	@Schema(description = "Explicacion legible; puede cambiar sin romper el contrato",
		example = "No se encontro la actividad solicitada.")
	String message
) {
}
