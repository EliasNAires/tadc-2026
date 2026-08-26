package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record VotingResultsResponse(
	UUID votingExternalId,
	String status,
	List<ResultOptionResponse> options,
	UUID winnerOptionExternalId
) {
	public record ResultOptionResponse(UUID externalId, Instant proposedAt, long votesCount) {
	}
}
