package tacs.backend.infrastructure.persistence.mongodb;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

interface SpringDataUserMongoRepository extends MongoRepository<UserDocument, ObjectId> {

	Optional<UserDocument> findByExternalId(UUID externalId);

	Optional<UserDocument> findByEmailIgnoreCase(String email);

	Optional<UserDocument> findByUsernameIgnoreCase(String username);

	boolean existsByUsernameIgnoreCase(String username);

	boolean existsByEmailIgnoreCase(String email);

	boolean existsByPhone(String phone);
}
