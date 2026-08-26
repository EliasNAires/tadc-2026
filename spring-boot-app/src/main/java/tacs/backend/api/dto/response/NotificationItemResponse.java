package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.UUID;

public record NotificationItemResponse(
	UUID externalId,
	String type,
	boolean read,
	Instant createdAt,
	UUID activityExternalId,
	UUID votingExternalId,
	String title,
	String cta
) {
}
