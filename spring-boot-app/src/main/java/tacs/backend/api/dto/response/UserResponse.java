package tacs.backend.api.dto.response;

import java.util.UUID;

import tacs.backend.domain.model.Role;

public record UserResponse(
	UUID id,
	String username,
	String email,
	Role role
) {
}
