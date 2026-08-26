package tacs.backend.domain.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import tacs.backend.domain.model.Vote;
import tacs.backend.domain.model.Voting;
import tacs.backend.domain.model.VotingOption;

/**
 * Quórum absoluto (ADR-019). Empate entre opciones con quórum → sin ganador (ADR-030).
 */
public final class QuorumPolicy {

	private QuorumPolicy() {
	}

	public static Map<UUID, Long> countVotes(List<Vote> votes) {
		Map<UUID, Long> counts = new HashMap<>();
		for (Vote vote : votes) {
			counts.merge(vote.getOptionExternalId(), 1L, Long::sum);
		}
		return counts;
	}

	/**
	 * @return winner option externalId, or null if no quorum / tie
	 */
	public static UUID resolveWinner(Voting voting, List<Vote> votes) {
		Map<UUID, Long> counts = countVotes(votes);
		int quorum = voting.getRequiredQuorum();

		List<ScoredOption> withQuorum = new ArrayList<>();
		for (VotingOption option : voting.getOptions()) {
			long count = counts.getOrDefault(option.getExternalId(), 0L);
			if (count >= quorum) {
				withQuorum.add(new ScoredOption(option.getExternalId(), count));
			}
		}

		if (withQuorum.isEmpty()) {
			return null;
		}

		withQuorum.sort(Comparator.comparingLong(ScoredOption::votes).reversed());
		long top = withQuorum.getFirst().votes();
		List<ScoredOption> tied = withQuorum.stream().filter(s -> s.votes() == top).toList();
		if (tied.size() > 1) {
			return null;
		}
		return tied.getFirst().optionExternalId();
	}

	private record ScoredOption(UUID optionExternalId, long votes) {
	}
}
