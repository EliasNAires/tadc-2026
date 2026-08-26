package tacs.backend.application.service;

import java.time.Instant;

import org.springframework.stereotype.Service;

import tacs.backend.application.command.LoginUserCommand;
import tacs.backend.application.command.RegisterUserCommand;
import tacs.backend.domain.DomainException;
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

	public AuthResult register(RegisterUserCommand command) {
		validatePassword(command.password());
		if (userRepository.existsByUsername(command.username())
			|| userRepository.existsByEmail(command.email())
			|| userRepository.existsByPhone(command.phone())) {
			throw new DomainException("USER_ALREADY_EXISTS", "Ya existe un usuario con esos datos.", 409);
		}

		User user = new User();
		user.setUsername(command.username().trim());
		user.setEmail(command.email().trim());
		user.setPhone(command.phone().trim());
		user.setPasswordHash(passwordHasher.hash(command.password()));
		user.setAdmin(false);
		user.setCreatedAt(Instant.now());
		User saved = userRepository.save(user);
		return new AuthResult(tokenProvider.issueToken(saved), saved);
	}

	public AuthResult login(LoginUserCommand command) {
		User user = userRepository.findByUsername(command.username())
			.filter(found -> passwordHasher.matches(command.password(), found.getPasswordHash()))
			.orElseThrow(() -> new DomainException(
				"INVALID_CREDENTIALS",
				"Credenciales inválidas.",
				401
			));
		return new AuthResult(tokenProvider.issueToken(user), user);
	}

	private static void validatePassword(String password) {
		if (password == null || password.length() <= 2) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
	}

	public record AuthResult(String token, User user) {
	}
}
