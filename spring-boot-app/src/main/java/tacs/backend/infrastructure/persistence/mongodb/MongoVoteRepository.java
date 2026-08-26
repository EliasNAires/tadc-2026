package tacs.backend.infrastructure.persistence.mongodb;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import tacs.backend.domain.model.Vote;
import tacs.backend.domain.port.VoteRepository;
import tacs.backend.infrastructure.persistence.IdGenerator;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "mongodb")
public class MongoVoteRepository implements VoteRepository {

	private final SpringDataVoteMongoRepository springData;

	public MongoVoteRepository(SpringDataVoteMongoRepository springData) {
		this.springData = springData;
	}

	@Override
	public Vote save(Vote vote) {
		if (vote.getExternalId() == null) {
			vote.setExternalId(IdGenerator.newExternalId());
		}
		VoteDocument saved = springData.save(DocumentMapper.toDocument(vote));
		return DocumentMapper.toDomain(saved);
	}

	@Override
	public Optional<Vote> findById(String id) {
		return springData.findById(DocumentMapper.toObjectId(id)).map(DocumentMapper::toDomain);
	}

	@Override
	public Optional<Vote> findByExternalId(UUID externalId) {
		return springData.findByExternalId(externalId).map(DocumentMapper::toDomain);
	}

	@Override
	public Optional<Vote> findByVotingIdAndUserId(String votingId, String userId) {
		return springData.findByVotingIdAndUserId(votingId, userId).map(DocumentMapper::toDomain);
	}

	@Override
	public List<Vote> findByVotingId(String votingId) {
		return springData.findByVotingId(votingId).stream()
			.map(DocumentMapper::toDomain)
			.toList();
	}
}
