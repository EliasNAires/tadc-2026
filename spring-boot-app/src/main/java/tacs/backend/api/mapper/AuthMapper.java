package tacs.backend.api.mapper;

import tacs.backend.api.dto.response.TokenResponse;
import tacs.backend.api.dto.response.UserResponse;
import tacs.backend.application.service.AuthService;
import tacs.backend.domain.model.User;

public final class AuthMapper {

	private AuthMapper() {
	}

	public static TokenResponse toTokenResponse(AuthService.AuthResult result) {
		return new TokenResponse(result.token(), "Bearer", toUserResponse(result.user()));
	}

	public static UserResponse toUserResponse(User user) {
		return new UserResponse(
			user.getExternalId(),
			user.getUsername(),
			user.getPhone(),
			user.getEmail(),
			user.isAdmin()
		);
	}
}
