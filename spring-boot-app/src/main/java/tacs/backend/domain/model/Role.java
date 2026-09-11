package tacs.backend.domain.model;

import tacs.backend.domain.DomainException;

/**
 * Rol del usuario dentro del sistema (ADR-038).
 *
 * <p>Reemplaza al flag booleano {@code admin}. La promoción a {@link #ADMIN} se hace
 * únicamente por actualización directa en base; no hay UI ni API para ello.
 */
public enum Role {
	USER,
	ADMIN;

	public static Role parse(String raw) {
		if (raw == null || raw.isBlank()) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		try {
			return Role.valueOf(raw.trim());
		} catch (IllegalArgumentException ex) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
	}
}
