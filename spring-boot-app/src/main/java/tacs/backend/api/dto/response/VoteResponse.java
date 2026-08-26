package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.UUID;

public record VoteResponse(
	UUID externalId,
	UUID votingExternalId,
	UUID optionExternalId,
	Instant createdAt,
	Instant updatedAt
) {
}
