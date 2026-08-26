package tacs.backend.infrastructure.security;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.TokenProvider;

@Component
public class JwtTokenProvider implements TokenProvider {

	private final SecretKey secretKey;

	public JwtTokenProvider(@Value("${plancast.jwt.secret}") String secret) {
		byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
		if (keyBytes.length < 32) {
			byte[] padded = new byte[32];
			System.arraycopy(keyBytes, 0, padded, 0, Math.min(keyBytes.length, 32));
			keyBytes = padded;
		}
		this.secretKey = Keys.hmacShaKeyFor(keyBytes);
	}

	@Override
	public String issueToken(User user) {
		return Jwts.builder()
			.subject(user.getExternalId().toString())
			.claim("username", user.getUsername())
			.claim("phone", user.getPhone())
			.claim("email", user.getEmail())
			.claim("admin", user.isAdmin())
			.issuedAt(new Date())
			.signWith(secretKey)
			.compact();
	}

	@Override
	public AuthenticatedUser parse(String token) {
		try {
			Claims claims = Jwts.parser()
				.verifyWith(secretKey)
				.build()
				.parseSignedClaims(token)
				.getPayload();

			Boolean admin = claims.get("admin", Boolean.class);
			return new AuthenticatedUser(
				claims.getSubject(),
				claims.get("username", String.class),
				claims.get("phone", String.class),
				claims.get("email", String.class),
				Boolean.TRUE.equals(admin)
			);
		} catch (JwtException | IllegalArgumentException ex) {
			throw new DomainException("INVALID_TOKEN", "El token de acceso es inválido.", 401);
		}
	}
}
