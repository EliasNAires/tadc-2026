package tacs.backend.domain.port;

import tacs.backend.domain.model.User;

public interface TokenProvider {

	String issueToken(User user);

	AuthenticatedUser parse(String token);

	record AuthenticatedUser(
		String externalId,
		String username,
		String phone,
		String email,
		boolean admin
	) {
	}
}
