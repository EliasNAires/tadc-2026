package tacs.backend.infrastructure.persistence.mongodb;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

import tacs.backend.domain.model.VotingStatus;

interface SpringDataVotingMongoRepository extends MongoRepository<VotingDocument, ObjectId> {

	Optional<VotingDocument> findByExternalId(UUID externalId);

	Optional<VotingDocument> findByActivityIdAndStatus(String activityId, VotingStatus status);

	List<VotingDocument> findByActivityId(String activityId);

	List<VotingDocument> findByStatus(VotingStatus status);
}
