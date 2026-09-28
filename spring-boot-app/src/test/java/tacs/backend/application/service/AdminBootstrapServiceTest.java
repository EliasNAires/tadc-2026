package tacs.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tacs.backend.domain.model.PagedList;
import tacs.backend.domain.model.Pagination;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.PasswordHasher;
import tacs.backend.domain.port.UserRepository;

class AdminBootstrapServiceTest {

	private static final String EMAIL = "admin@plancast.demo";
	private static final String PASSWORD = "password123";

	private FakeUserRepository users;
	private PasswordHasher hasher;

	@BeforeEach
	void setUp() {
		users = new FakeUserRepository();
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

	private static final class FakeUserRepository implements UserRepository {

		private final Map<UUID, User> byId = new HashMap<>();
		private final Map<String, UUID> byEmail = new HashMap<>();

		@Override
		public User save(User user) {
			byId.put(user.getId(), user);
			byEmail.put(User.normalizeEmail(user.getEmail()), user.getId());
			return user;
		}

		@Override
		public User create(User user) {
			return save(user);
		}

		@Override
		public Optional<User> findById(UUID id) {
			return Optional.ofNullable(byId.get(id));
		}

		@Override
		public Optional<User> findByEmail(String email) {
			return Optional.ofNullable(byEmail.get(User.normalizeEmail(email))).flatMap(this::findById);
		}

		@Override
		public Optional<User> findByTelegramChatId(long telegramChatId) {
			throw new UnsupportedOperationException();
		}

		@Override
		public boolean existsByEmail(String email) {
			return byEmail.containsKey(User.normalizeEmail(email));
		}

		@Override
		public long count() {
			return byId.size();
		}

		@Override
		public PagedList<User> search(String q, Role role, Pagination pagination) {
			throw new UnsupportedOperationException();
		}
	}
}
