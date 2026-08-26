package tacs.backend.infrastructure.persistence.memory;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import tacs.backend.domain.model.User;
import tacs.backend.domain.port.UserRepository;
import tacs.backend.infrastructure.persistence.IdGenerator;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryUserRepository implements UserRepository {

	private final Map<String, User> byId = new ConcurrentHashMap<>();
	private final Map<UUID, String> byExternalId = new ConcurrentHashMap<>();
	private final Map<String, String> byEmail = new ConcurrentHashMap<>();
	private final Map<String, String> byUsername = new ConcurrentHashMap<>();
	private final Map<String, String> byPhone = new ConcurrentHashMap<>();

	@Override
	public User save(User user) {
		if (user.getId() == null) {
			user.setId(IdGenerator.newInternalId());
		}
		if (user.getExternalId() == null) {
			user.setExternalId(IdGenerator.newExternalId());
		}
		byId.put(user.getId(), user);
		byExternalId.put(user.getExternalId(), user.getId());
		byEmail.put(normalize(user.getEmail()), user.getId());
		byUsername.put(normalize(user.getUsername()), user.getId());
		byPhone.put(user.getPhone(), user.getId());
		return user;
	}

	@Override
	public Optional<User> findById(String id) {
		return Optional.ofNullable(byId.get(id));
	}

	@Override
	public Optional<User> findByExternalId(UUID externalId) {
		return Optional.ofNullable(byExternalId.get(externalId)).flatMap(this::findById);
	}

	@Override
	public Optional<User> findByEmail(String email) {
		return Optional.ofNullable(byEmail.get(normalize(email))).flatMap(this::findById);
	}

	@Override
	public Optional<User> findByUsername(String username) {
		return Optional.ofNullable(byUsername.get(normalize(username))).flatMap(this::findById);
	}

	@Override
	public boolean existsByUsername(String username) {
		return byUsername.containsKey(normalize(username));
	}

	@Override
	public boolean existsByEmail(String email) {
		return byEmail.containsKey(normalize(email));
	}

	@Override
	public boolean existsByPhone(String phone) {
		return byPhone.containsKey(phone);
	}

	private static String normalize(String value) {
		return value == null ? null : value.trim().toLowerCase();
	}
}
