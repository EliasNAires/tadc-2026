package tacs.backend.infrastructure.persistence.mongodb;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.PagedList;
import tacs.backend.domain.model.Pagination;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.UserRepository;

@Repository
public class MongoUserRepository implements UserRepository {

	private final SpringDataUserMongoRepository springData;
	private final MongoTemplate mongoTemplate;

	public MongoUserRepository(SpringDataUserMongoRepository springData, MongoTemplate mongoTemplate) {
		this.springData = springData;
		this.mongoTemplate = mongoTemplate;
	}

	@Override
	public User save(User user) {
		UserDocument saved = springData.save(DocumentMapper.toDocument(user));
		return DocumentMapper.toDomain(saved);
	}

	@Override
	public User create(User user) {
		try {
			// insert (no save): el _id UUID viene del dominio y save haría upsert por _id.
			UserDocument saved = mongoTemplate.insert(DocumentMapper.toDocument(user));
			return DocumentMapper.toDomain(saved);
		}
		catch (DuplicateKeyException ex) {
			// Signup concurrente con el mismo email: lo rechaza el índice único de MongoIndexConfig.
			throw new DomainException("USER_ALREADY_EXISTS", "Este email ya está registrado.", 409);
		}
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
	public Optional<User> findByTelegramChatId(long telegramChatId) {
		return springData.findByTelegramChatId(telegramChatId).map(DocumentMapper::toDomain);
	}

	@Override
	public boolean existsByEmail(String email) {
		return springData.existsByEmailIgnoreCase(User.normalizeEmail(email));
	}

	@Override
	public long count() {
		return springData.count();
	}

	@Override
	public PagedList<User> search(String q, Role role, Pagination pagination) {
		Query query = new Query();
		if (StringUtils.hasText(q)) {
			String needle = Pattern.quote(q.trim());
			query.addCriteria(new Criteria().orOperator(
				Criteria.where("email").regex(needle, "i"),
				Criteria.where("username").regex(needle, "i")
			));
		}
		if (role != null) {
			query.addCriteria(Criteria.where("role").is(role));
		}
		long total = mongoTemplate.count(query, UserDocument.class);
		query.with(Sort.by(Sort.Direction.ASC, "username"));
		query.skip(pagination.skip());
		query.limit(pagination.limit());
		List<User> items = mongoTemplate.find(query, UserDocument.class).stream()
			.map(DocumentMapper::toDomain)
			.toList();
		return new PagedList<>(items, pagination, total);
	}
}
