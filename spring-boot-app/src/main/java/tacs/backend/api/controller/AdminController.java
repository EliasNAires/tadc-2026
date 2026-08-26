package tacs.backend.api.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Stub mínimo para el guard admin de F-002. Completado en F-017.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

	@GetMapping("/statistics")
	public Map<String, Object> statistics() {
		return Map.of("status", "ok");
	}
}
