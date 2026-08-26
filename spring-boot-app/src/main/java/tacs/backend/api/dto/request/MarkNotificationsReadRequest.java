package tacs.backend.api.dto.request;

import java.util.List;
import java.util.UUID;

public record MarkNotificationsReadRequest(List<UUID> externalIds) {
}
