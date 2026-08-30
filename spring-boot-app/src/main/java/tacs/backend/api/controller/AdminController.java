package tacs.backend.api.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import tacs.backend.api.dto.response.ApiErrorResponse;

/**
 * Stub mínimo para el guard admin de F-002. Completado en F-017.
 */
@RestController
@RequestMapping("/api/admin")
@SecurityRequirement(name = "bearerAuth")
public class AdminController {

	@GetMapping("/statistics")
	@Operation(summary = "Estadisticas de uso de la plataforma (solo ADMIN)")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Metricas de uso de la plataforma"),
		@ApiResponse(responseCode = "403", description = "ADMIN_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public Map<String, Object> statistics() {
		return Map.of("status", "ok");
	}
}
