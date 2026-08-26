package tacs.backend.api.dto.response;

import java.util.UUID;

public record CancelActivityResponse(UUID externalId, String status) {
}
