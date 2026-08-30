package tacs.backend.domain.model;

/**
 * Rol del usuario dentro del sistema (ADR-036).
 *
 * <p>Reemplaza al flag booleano {@code admin}. La promoción a {@link #ADMIN} se hace
 * únicamente por actualización directa en base; no hay UI ni API para ello.
 */
public enum Role {
	USER,
	ADMIN
}
