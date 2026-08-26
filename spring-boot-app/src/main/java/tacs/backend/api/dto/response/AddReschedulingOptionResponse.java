package tacs.backend.api.dto.response;

import java.util.UUID;

public record AddReschedulingOptionResponse(
	UUID votingExternalId,
	VotingOptionResponse option
) {
}
