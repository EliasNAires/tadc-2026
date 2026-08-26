package tacs.backend.domain.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import tacs.backend.domain.model.Vote;

public interface VoteRepository {

	Vote save(Vote vote);

	Optional<Vote> findById(String id);

	Optional<Vote> findByExternalId(UUID externalId);

	Optional<Vote> findByVotingIdAndUserId(String votingId, String userId);

	List<Vote> findByVotingId(String votingId);
}
