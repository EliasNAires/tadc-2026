package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.UUID;

public record MyActivityItemResponse(
	UUID externalId,
	String title,
	Instant scheduledAt,
	String locationName,
	String status,
	String role,
	UUID openVotingExternalId
) {
}
