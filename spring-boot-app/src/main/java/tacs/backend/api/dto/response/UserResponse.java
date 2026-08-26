package tacs.backend.api.dto.response;

import java.util.UUID;

public record UserResponse(
	UUID externalId,
	String username,
	String phone,
	String email,
	boolean admin
) {
}
