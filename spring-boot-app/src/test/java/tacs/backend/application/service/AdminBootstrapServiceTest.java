package tacs.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.PasswordHasher;
import tacs.backend.infrastructure.persistence.memory.InMemoryUserRepository;

class AdminBootstrapServiceTest {

	private static final String EMAIL = "admin@plancast.demo";
	private static final String PASSWORD = "password123";

	private InMemoryUserRepository users;
	private PasswordHasher hasher;

	@BeforeEach
	void setUp() {
		users = new InMemoryUserRepository();
		hasher = new PasswordHasher() {
			@Override
			public String hash(String rawPassword) {
				return "hash:" + rawPassword;
			}

			@Override
			public boolean matches(String rawPassword, String passwordHash) {
				return passwordHash.equals("hash:" + rawPassword);
			}
		};
	}

	@Test
	void createsAdminWhenStoreIsEmpty() {
		service(true).ensureFirstAdmin();

		User admin = users.findByEmail(EMAIL).orElseThrow();
		assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
		assertThat(admin.getUsername()).isEqualTo("admin");
		assertThat(admin.getPasswordHash()).isEqualTo("hash:" + PASSWORD);
		assertThat(admin.getCreatedAt()).isNotNull();
	}

	@Test
	void isIdempotentWhenAdminAlreadyExists() {
		service(true).ensureFirstAdmin();
		UUID firstId = users.findByEmail(EMAIL).orElseThrow().getId();

		service(true).ensureFirstAdmin();

		assertThat(users.findByEmail(EMAIL).orElseThrow().getId()).isEqualTo(firstId);
		assertThat(users.findByEmail(EMAIL).orElseThrow().getRole()).isEqualTo(Role.ADMIN);
	}

	@Test
	void promotesExistingUserByEmail() {
		User existing = new User(EMAIL, "admin", hasher.hash("old-pass"));
		existing.setRole(Role.USER);
		existing.setCreatedAt(Instant.now());
		users.save(existing);
		UUID id = existing.getId();

		service(true).ensureFirstAdmin();

		User updated = users.findByEmail(EMAIL).orElseThrow();
		assertThat(updated.getId()).isEqualTo(id);
		assertThat(updated.getRole()).isEqualTo(Role.ADMIN);
	}

	@Test
	void doesNothingWhenDisabled() {
		service(false).ensureFirstAdmin();

		assertThat(users.findByEmail(EMAIL)).isEmpty();
	}

	private AdminBootstrapService service(boolean enabled) {
		return new AdminBootstrapService(users, hasher, enabled, EMAIL, PASSWORD);
	}
}
