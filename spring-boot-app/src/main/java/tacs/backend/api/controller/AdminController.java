package tacs.backend.api.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

/**
 * Stub mínimo para el guard admin de F-002. Completado en F-017.
 */
@RestController
@RequestMapping("/api/admin")
@SecurityRequirement(name = "bearerAuth")
public class AdminController {

	@GetMapping("/statistics")
	@Operation(summary = "Estadisticas de uso de la plataforma (solo ADMIN)")
	public Map<String, Object> statistics() {
		return Map.of("status", "ok");
	}
}
