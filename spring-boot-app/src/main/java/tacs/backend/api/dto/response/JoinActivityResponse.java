package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.UUID;

public record JoinActivityResponse(
	UUID activityExternalId,
	int participantsCount,
	Instant joinedAt
) {
}
