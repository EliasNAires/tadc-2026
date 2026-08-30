package tacs.backend.domain.port;

import java.util.UUID;

import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;

public interface TokenProvider {

	String issueToken(User user);

	JwtPayload parse(String token);

	/**
	 * Contenido del token, no un usuario autenticado del sistema: quién es realmente el usuario
	 * se resuelve contra el repositorio en cada request (ADR-041).
	 */
	record JwtPayload(
		UUID userId,
		Role role
	) {
	}
}
