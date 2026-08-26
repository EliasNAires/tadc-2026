package tacs.backend.api.dto.response;

public record TokenResponse(
	String token,
	String tokenType,
	UserResponse user
) {
}
