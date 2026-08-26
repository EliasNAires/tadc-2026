package tacs.backend.infrastructure.persistence.mongodb;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import tacs.backend.domain.model.User;
import tacs.backend.domain.port.UserRepository;
import tacs.backend.infrastructure.persistence.IdGenerator;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "mongodb")
public class MongoUserRepository implements UserRepository {

	private final SpringDataUserMongoRepository springData;

	public MongoUserRepository(SpringDataUserMongoRepository springData) {
		this.springData = springData;
	}

	@Override
	public User save(User user) {
		if (user.getExternalId() == null) {
			user.setExternalId(IdGenerator.newExternalId());
		}
		UserDocument saved = springData.save(DocumentMapper.toDocument(user));
		return DocumentMapper.toDomain(saved);
	}

	@Override
	public Optional<User> findById(String id) {
		return springData.findById(DocumentMapper.toObjectId(id)).map(DocumentMapper::toDomain);
	}

	@Override
	public Optional<User> findByExternalId(UUID externalId) {
		return springData.findByExternalId(externalId).map(DocumentMapper::toDomain);
	}

	@Override
	public Optional<User> findByEmail(String email) {
		return springData.findByEmailIgnoreCase(normalize(email)).map(DocumentMapper::toDomain);
	}

	@Override
	public Optional<User> findByUsername(String username) {
		return springData.findByUsernameIgnoreCase(normalize(username)).map(DocumentMapper::toDomain);
	}

	@Override
	public boolean existsByUsername(String username) {
		return springData.existsByUsernameIgnoreCase(normalize(username));
	}

	@Override
	public boolean existsByEmail(String email) {
		return springData.existsByEmailIgnoreCase(normalize(email));
	}

	@Override
	public boolean existsByPhone(String phone) {
		return springData.existsByPhone(phone);
	}

	private static String normalize(String value) {
		return value == null ? null : value.trim().toLowerCase(Locale.ROOT);
	}
}
