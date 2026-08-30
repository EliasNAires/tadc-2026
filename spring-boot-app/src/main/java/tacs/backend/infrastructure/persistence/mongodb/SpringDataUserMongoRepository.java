package tacs.backend.infrastructure.persistence.mongodb;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.mongodb.repository.MongoRepository;

interface SpringDataUserMongoRepository extends MongoRepository<UserDocument, UUID> {

	Optional<UserDocument> findByEmailIgnoreCase(String email);

	boolean existsByEmailIgnoreCase(String email);
}
