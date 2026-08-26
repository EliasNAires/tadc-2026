package tacs.backend.infrastructure.persistence.memory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import tacs.backend.domain.model.Voting;
import tacs.backend.domain.model.VotingStatus;
import tacs.backend.domain.port.VotingRepository;
import tacs.backend.infrastructure.persistence.IdGenerator;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryVotingRepository implements VotingRepository {

	private final Map<String, Voting> byId = new ConcurrentHashMap<>();
	private final Map<UUID, String> byExternalId = new ConcurrentHashMap<>();

	@Override
	public Voting save(Voting voting) {
		if (voting.getId() == null) {
			voting.setId(IdGenerator.newInternalId());
		}
		if (voting.getExternalId() == null) {
			voting.setExternalId(IdGenerator.newExternalId());
		}
		byId.put(voting.getId(), voting);
		byExternalId.put(voting.getExternalId(), voting.getId());
		return voting;
	}

	@Override
	public Optional<Voting> findById(String id) {
		return Optional.ofNullable(byId.get(id));
	}

	@Override
	public Optional<Voting> findByExternalId(UUID externalId) {
		return Optional.ofNullable(byExternalId.get(externalId)).flatMap(this::findById);
	}

	@Override
	public Optional<Voting> findOpenByActivityId(String activityId) {
		return byId.values().stream()
			.filter(voting -> activityId.equals(voting.getActivityId()))
			.filter(voting -> voting.getStatus() == VotingStatus.OPEN)
			.findFirst();
	}

	@Override
	public List<Voting> findByActivityId(String activityId) {
		return byId.values().stream()
			.filter(voting -> activityId.equals(voting.getActivityId()))
			.toList();
	}

	@Override
	public List<Voting> findByStatus(VotingStatus status) {
		List<Voting> result = new ArrayList<>();
		for (Voting voting : byId.values()) {
			if (voting.getStatus() == status) {
				result.add(voting);
			}
		}
		return result;
	}
}
