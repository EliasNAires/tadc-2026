package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

import tacs.backend.domain.model.ActivityStatus;

interface SpringDataActivityMongoRepository extends MongoRepository<ActivityDocument, ObjectId> {

	Optional<ActivityDocument> findByExternalId(UUID externalId);

	List<ActivityDocument> findByStatusInAndScheduledAtBetween(
		List<ActivityStatus> statuses,
		Instant from,
		Instant to
	);

	List<ActivityDocument> findByParticipantsUserId(UUID userId);

	List<ActivityDocument> findByOrganizerId(UUID organizerId);

	boolean existsByTitleIgnoreCaseAndOrganizerId(String title, UUID organizerId);
}
