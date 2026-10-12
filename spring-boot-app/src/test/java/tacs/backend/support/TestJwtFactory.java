package tacs.backend.support;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import tacs.backend.domain.model.Role;

/**
 * Firma JWT con el mismo secreto que la API para armar tokens que el login no emite:
 * claim {@code role} distinto al de base, {@code sub} inexistente o {@code iat} viejo (ADR-041).
 */
@Component
public class TestJwtFactory {

	private final SecretKey secretKey;

	public TestJwtFactory(@Value("${plancast.jwt.secret}") String secret) {
		this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
	}

	public String tokenFor(UUID subject, Role claimedRole) {
		return tokenFor(subject, claimedRole, new Date());
	}

	public String tokenFor(UUID subject, Role claimedRole, Date issuedAt) {
		return Jwts.builder()
			.subject(subject.toString())
			.claim("role", claimedRole.name())
			.issuedAt(issuedAt)
			.signWith(secretKey)
			.compact();
	}

	public SecretKey secretKey() {
		return secretKey;
	}
}
