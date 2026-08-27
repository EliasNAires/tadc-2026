package tacs.backend.infrastructure.persistence.mongodb;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

interface SpringDataActivityMongoRepository extends MongoRepository<ActivityDocument, ObjectId> {

	Optional<ActivityDocument> findByExternalId(UUID externalId);

	List<ActivityDocument> findByParticipantsUserId(String userId);

	List<ActivityDocument> findByOrganizerId(String organizerId);

	boolean existsByTitleIgnoreCaseAndOrganizerId(String title, String organizerId);
}
