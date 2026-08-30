package tacs.backend.application.service;

import java.time.Instant;

import org.springframework.stereotype.Service;

import tacs.backend.application.command.LoginUserCommand;
import tacs.backend.application.command.SignupUserCommand;
import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.PasswordHasher;
import tacs.backend.domain.port.TokenProvider;
import tacs.backend.domain.port.UserRepository;

@Service
public class AuthService {

	private final UserRepository userRepository;
	private final PasswordHasher passwordHasher;
	private final TokenProvider tokenProvider;

	public AuthService(UserRepository userRepository, PasswordHasher passwordHasher, TokenProvider tokenProvider) {
		this.userRepository = userRepository;
		this.passwordHasher = passwordHasher;
		this.tokenProvider = tokenProvider;
	}

	public AuthResult signup(SignupUserCommand command) {
		validatePassword(command.password());
		String email = User.normalizeEmail(command.email());
		if (email == null || email.isBlank()) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		if (userRepository.existsByEmail(email)) {
			throw new DomainException("USER_ALREADY_EXISTS", "Este email ya está registrado.", 409);
		}

		User user = new User(email, deriveUsername(email), passwordHasher.hash(command.password()));
		user.setRole(Role.USER);
		user.setCreatedAt(Instant.now());
		User saved = userRepository.save(user);
		return new AuthResult(tokenProvider.issueToken(saved), saved);
	}

	public AuthResult login(LoginUserCommand command) {
		User user = userRepository.findByEmail(User.normalizeEmail(command.email()))
			.filter(found -> passwordHasher.matches(command.password(), found.getPasswordHash()))
			.orElseThrow(() -> new DomainException(
				"INVALID_CREDENTIALS",
				"Credenciales inválidas.",
				401
			));
		return new AuthResult(tokenProvider.issueToken(user), user);
	}

	/**
	 * Username = la parte del email anterior a la {@code @}. No se chequea unicidad ni colisiones:
	 * es un valor de display, no identifica a nadie (ADR-037).
	 */
	private static String deriveUsername(String email) {
		int at = email.indexOf('@');
		String derived = at > 0 ? email.substring(0, at) : email;
		if (derived.isBlank()) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		return derived;
	}

	private static void validatePassword(String password) {
		if (password == null || password.length() <= 2) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
	}

	public record AuthResult(String token, User user) {
	}
}
