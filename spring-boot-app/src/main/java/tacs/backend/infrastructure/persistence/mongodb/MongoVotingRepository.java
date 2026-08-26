package tacs.backend.infrastructure.persistence.mongodb;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import tacs.backend.domain.model.Voting;
import tacs.backend.domain.model.VotingStatus;
import tacs.backend.domain.port.VotingRepository;
import tacs.backend.infrastructure.persistence.IdGenerator;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "mongodb")
public class MongoVotingRepository implements VotingRepository {

	private final SpringDataVotingMongoRepository springData;

	public MongoVotingRepository(SpringDataVotingMongoRepository springData) {
		this.springData = springData;
	}

	@Override
	public Voting save(Voting voting) {
		if (voting.getExternalId() == null) {
			voting.setExternalId(IdGenerator.newExternalId());
		}
		VotingDocument saved = springData.save(DocumentMapper.toDocument(voting));
		return DocumentMapper.toDomain(saved);
	}

	@Override
	public Optional<Voting> findById(String id) {
		return springData.findById(DocumentMapper.toObjectId(id)).map(DocumentMapper::toDomain);
	}

	@Override
	public Optional<Voting> findByExternalId(UUID externalId) {
		return springData.findByExternalId(externalId).map(DocumentMapper::toDomain);
	}

	@Override
	public Optional<Voting> findOpenByActivityId(String activityId) {
		return springData.findByActivityIdAndStatus(activityId, VotingStatus.OPEN).map(DocumentMapper::toDomain);
	}

	@Override
	public List<Voting> findByActivityId(String activityId) {
		return springData.findByActivityId(activityId).stream()
			.map(DocumentMapper::toDomain)
			.toList();
	}

	@Override
	public List<Voting> findByStatus(VotingStatus status) {
		return springData.findByStatus(status).stream()
			.map(DocumentMapper::toDomain)
			.toList();
	}
}
