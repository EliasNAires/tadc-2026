package tacs.backend.domain.port;

import java.util.Optional;
import java.util.UUID;

import tacs.backend.domain.model.User;

public interface UserRepository {

	User save(User user);

	Optional<User> findById(String id);

	Optional<User> findByExternalId(UUID externalId);

	Optional<User> findByEmail(String email);

	Optional<User> findByUsername(String username);

	boolean existsByUsername(String username);

	boolean existsByEmail(String email);

	boolean existsByPhone(String phone);
}
