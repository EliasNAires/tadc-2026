package tacs.backend.domain.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import tacs.backend.domain.model.Voting;
import tacs.backend.domain.model.VotingStatus;

public interface VotingRepository {

	Voting save(Voting voting);

	Optional<Voting> findById(String id);

	Optional<Voting> findByExternalId(UUID externalId);

	Optional<Voting> findOpenByActivityId(String activityId);

	List<Voting> findByActivityId(String activityId);

	List<Voting> findByStatus(VotingStatus status);
}
