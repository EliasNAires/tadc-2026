package tacs.backend.application.service;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.PasswordHasher;
import tacs.backend.domain.port.UserRepository;

/**
 * Crea o promueve el primer {@code ADMIN} al arranque (F-002). Idempotente; no expone HTTP.
 */
@Service
public class AdminBootstrapService {

	private static final Logger log = LoggerFactory.getLogger(AdminBootstrapService.class);

	private final UserRepository userRepository;
	private final PasswordHasher passwordHasher;
	private final boolean enabled;
	private final String email;
	private final String password;

	public AdminBootstrapService(
		UserRepository userRepository,
		PasswordHasher passwordHasher,
		@Value("${plancast.bootstrap.admin.enabled:true}") boolean enabled,
		@Value("${plancast.bootstrap.admin.email:admin@plancast.demo}") String email,
		@Value("${plancast.bootstrap.admin.password:password123}") String password
	) {
		this.userRepository = userRepository;
		this.passwordHasher = passwordHasher;
		this.enabled = enabled;
		this.email = email;
		this.password = password;
	}

	public void ensureFirstAdmin() {
		if (!enabled) {
			log.debug("Admin bootstrap disabled");
			return;
		}

		String normalizedEmail = User.normalizeEmail(email);
		if (normalizedEmail == null || normalizedEmail.isBlank()) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		if (password == null || password.length() <= 2) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}

		userRepository.findByEmail(normalizedEmail).ifPresentOrElse(this::promoteIfNeeded, () -> create(normalizedEmail));
	}

	private void promoteIfNeeded(User user) {
		if (user.getRole() == Role.ADMIN) {
			log.debug("Admin bootstrap skipped: {} is already ADMIN", user.getEmail());
			return;
		}
		user.setRole(Role.ADMIN);
		userRepository.save(user);
		log.info("Promoted existing user {} to ADMIN", user.getEmail());
	}

	private void create(String normalizedEmail) {
		User user = new User(normalizedEmail, User.deriveUsername(normalizedEmail), passwordHasher.hash(password));
		user.setRole(Role.ADMIN);
		user.setCreatedAt(Instant.now());
		userRepository.save(user);
		log.info("Created bootstrap ADMIN {}", normalizedEmail);
	}
}
