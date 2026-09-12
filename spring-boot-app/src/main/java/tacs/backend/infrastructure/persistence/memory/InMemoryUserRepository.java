package tacs.backend.infrastructure.persistence.memory;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import tacs.backend.domain.model.PagedList;
import tacs.backend.domain.model.Pagination;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.UserRepository;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryUserRepository implements UserRepository {

	private final Map<UUID, User> byId = new ConcurrentHashMap<>();
	/** El email se indexa normalizado, igual que en el adaptador Mongo, para que la unicidad no dependa del casing. */
	private final Map<String, UUID> byEmail = new ConcurrentHashMap<>();
	private final Map<Long, UUID> byTelegramChatId = new ConcurrentHashMap<>();

	@Override
	public User save(User user) {
		byTelegramChatId.entrySet().removeIf(entry -> user.getId().equals(entry.getValue()));
		byId.put(user.getId(), user);
		byEmail.put(User.normalizeEmail(user.getEmail()), user.getId());
		if (user.getTelegramChatId() != null) {
			byTelegramChatId.put(user.getTelegramChatId(), user.getId());
		}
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
	public Optional<User> findByTelegramChatId(long telegramChatId) {
		return Optional.ofNullable(byTelegramChatId.get(telegramChatId)).flatMap(this::findById);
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
		String needle = StringUtils.hasText(q) ? q.trim().toLowerCase(Locale.ROOT) : "";
		List<User> matching = byId.values().stream()
			.filter(user -> role == null || user.getRole() == role)
			.filter(user -> needle.isEmpty() || containsIgnoreCase(user.getEmail(), needle)
				|| containsIgnoreCase(user.getUsername(), needle))
			.sorted(Comparator.comparing(User::getUsername, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
			.toList();
		return pagination.paginate(matching);
	}

	private static boolean containsIgnoreCase(String value, String needle) {
		return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
	}
}
