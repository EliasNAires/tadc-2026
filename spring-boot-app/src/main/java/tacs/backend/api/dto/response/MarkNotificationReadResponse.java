package tacs.backend.api.dto.response;

import java.util.UUID;

public record MarkNotificationReadResponse(UUID externalId, boolean read) {
}
