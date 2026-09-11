package tacs.backend.infrastructure.persistence.memory;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import tacs.backend.domain.model.User;
import tacs.backend.domain.port.UserRepository;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryUserRepository implements UserRepository {

	private final Map<UUID, User> byId = new ConcurrentHashMap<>();
	/** El email se indexa normalizado, igual que en el adaptador Mongo, para que la unicidad no dependa del casing. */
	private final Map<String, UUID> byEmail = new ConcurrentHashMap<>();

	@Override
	public User save(User user) {
		byId.put(user.getId(), user);
		byEmail.put(User.normalizeEmail(user.getEmail()), user.getId());
		return user;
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
	public boolean existsByEmail(String email) {
		return byEmail.containsKey(User.normalizeEmail(email));
	}

	@Override
	public long count() {
		return byId.size();
	}
}
