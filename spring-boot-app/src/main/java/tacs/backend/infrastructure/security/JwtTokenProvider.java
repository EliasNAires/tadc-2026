package tacs.backend.infrastructure.security;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.TokenProvider;

@Component
public class JwtTokenProvider implements TokenProvider {

	private final SecretKey secretKey;

	/**
	 * HS256 exige una clave de 256 bits, o sea al menos 32 caracteres ASCII. Un secreto más corto
	 * hace fallar el arranque a propósito: es un error de configuración que conviene que sea ruidoso
	 * y no quede tapado por un relleno silencioso (ADR-040).
	 */
	public JwtTokenProvider(@Value("${plancast.jwt.secret}") String secret) {
		this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
	}

	/**
	 * Claims mínimos (ADR-038): {@code sub}, {@code role} e {@code iat}.
	 *
	 * <p>El claim {@code role} viaja para que el front pueda decidir qué renderizar sin pegarle a la
	 * API. <strong>El backend no lo lee</strong>: las authorities se resuelven siempre desde el
	 * repositorio, en {@code CustomUserDetailsService}.
	 *
	 * <p>Sin expiración deliberadamente: el TP tiene alcance educativo y la revocación se resuelve
	 * porque el filtro consulta el repositorio en cada request (ADR-022, ADR-039).
	 */
	@Override
	public String issueToken(User user) {
		return Jwts.builder()
			.subject(user.getId().toString())
			.claim("role", user.getRole().name())
			.issuedAt(new Date())
			.signWith(secretKey)
			.compact();
	}

	@Override
	public JwtPayload parse(String token) {
		try {
			Claims claims = Jwts.parser()
				.verifyWith(secretKey)
				.build()
				.parseSignedClaims(token)
				.getPayload();

			return new JwtPayload(
				UUID.fromString(claims.getSubject()),
				Role.valueOf(claims.get("role", String.class))
			);
		} catch (JwtException | IllegalArgumentException | NullPointerException ex) {
			throw new DomainException("INVALID_TOKEN", "El token de acceso es inválido.", 401);
		}
	}
}
