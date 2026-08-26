package tacs.backend.infrastructure.persistence.mongodb;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

interface SpringDataVoteMongoRepository extends MongoRepository<VoteDocument, ObjectId> {

	Optional<VoteDocument> findByExternalId(UUID externalId);

	Optional<VoteDocument> findByVotingIdAndUserId(String votingId, String userId);

	List<VoteDocument> findByVotingId(String votingId);
}
