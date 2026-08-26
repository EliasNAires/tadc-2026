package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OpenVotingResponse(
	UUID externalId,
	UUID activityExternalId,
	String status,
	Instant openedAt,
	Instant closesAt,
	int requiredQuorum,
	List<VotingOptionResponse> options
) {
}
