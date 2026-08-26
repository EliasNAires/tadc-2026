package tacs.backend.infrastructure.persistence.memory;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import tacs.backend.domain.model.Vote;
import tacs.backend.domain.port.VoteRepository;
import tacs.backend.infrastructure.persistence.IdGenerator;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryVoteRepository implements VoteRepository {

	private final Map<String, Vote> byId = new ConcurrentHashMap<>();
	private final Map<UUID, String> byExternalId = new ConcurrentHashMap<>();
	private final Map<String, String> byVotingAndUser = new ConcurrentHashMap<>();

	@Override
	public Vote save(Vote vote) {
		if (vote.getId() == null) {
			vote.setId(IdGenerator.newInternalId());
		}
		if (vote.getExternalId() == null) {
			vote.setExternalId(IdGenerator.newExternalId());
		}
		byId.put(vote.getId(), vote);
		byExternalId.put(vote.getExternalId(), vote.getId());
		byVotingAndUser.put(key(vote.getVotingId(), vote.getUserId()), vote.getId());
		return vote;
	}

	@Override
	public Optional<Vote> findById(String id) {
		return Optional.ofNullable(byId.get(id));
	}

	@Override
	public Optional<Vote> findByExternalId(UUID externalId) {
		return Optional.ofNullable(byExternalId.get(externalId)).flatMap(this::findById);
	}

	@Override
	public Optional<Vote> findByVotingIdAndUserId(String votingId, String userId) {
		return Optional.ofNullable(byVotingAndUser.get(key(votingId, userId))).flatMap(this::findById);
	}

	@Override
	public List<Vote> findByVotingId(String votingId) {
		return byId.values().stream()
			.filter(vote -> votingId.equals(vote.getVotingId()))
			.toList();
	}

	private static String key(String votingId, String userId) {
		return votingId + ":" + userId;
	}
}
