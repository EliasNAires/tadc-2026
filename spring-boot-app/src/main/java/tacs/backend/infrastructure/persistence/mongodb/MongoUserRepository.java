package tacs.backend.infrastructure.persistence.mongodb;

import java.util.Optional;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import tacs.backend.domain.model.User;
import tacs.backend.domain.port.UserRepository;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "mongodb")
public class MongoUserRepository implements UserRepository {

	private final SpringDataUserMongoRepository springData;

	public MongoUserRepository(SpringDataUserMongoRepository springData) {
		this.springData = springData;
	}

	@Override
	public User save(User user) {
		UserDocument saved = springData.save(DocumentMapper.toDocument(user));
		return DocumentMapper.toDomain(saved);
	}

	@Override
	public Optional<User> findById(UUID id) {
		return springData.findById(id).map(DocumentMapper::toDomain);
	}

	@Override
	public Optional<User> findByEmail(String email) {
		return springData.findByEmailIgnoreCase(User.normalizeEmail(email)).map(DocumentMapper::toDomain);
	}

	@Override
	public boolean existsByEmail(String email) {
		return springData.existsByEmailIgnoreCase(User.normalizeEmail(email));
	}

	@Override
	public long count() {
		return springData.count();
	}
}
