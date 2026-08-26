package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ActivitySummaryResponse(
	UUID externalId,
	String title,
	Instant scheduledAt,
	String locationName,
	String status,
	int participantsCount,
	int maxParticipants
) {
}
