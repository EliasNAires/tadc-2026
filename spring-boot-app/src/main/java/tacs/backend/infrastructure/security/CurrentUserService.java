package tacs.backend.infrastructure.security;

import java.util.UUID;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.TokenProvider;
import tacs.backend.domain.port.UserRepository;

@Component
public class CurrentUserService {

	private final UserRepository userRepository;

	public CurrentUserService(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	public TokenProvider.AuthenticatedUser requireAuthenticated() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !(authentication.getPrincipal() instanceof TokenProvider.AuthenticatedUser user)) {
			throw new DomainException("AUTHENTICATION_REQUIRED", "Se requiere autenticación.", 401);
		}
		return user;
	}

	public User requireUser() {
		TokenProvider.AuthenticatedUser auth = requireAuthenticated();
		return userRepository.findByExternalId(UUID.fromString(auth.externalId()))
			.orElseThrow(() -> new DomainException("AUTHENTICATION_REQUIRED", "Se requiere autenticación.", 401));
	}
}
