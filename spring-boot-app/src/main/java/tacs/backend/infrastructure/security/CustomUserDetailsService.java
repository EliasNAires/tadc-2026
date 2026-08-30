package tacs.backend.infrastructure.security;

import java.util.UUID;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import tacs.backend.domain.port.UserRepository;

/**
 * Resuelve la identidad del request contra el repositorio de usuarios.
 *
 * <p>Este lookup por request es el mecanismo de revocación que compensa que el token no expire
 * (ADR-039): si el usuario deja de existir, el token deja de servir. También es lo que permite
 * cambiar de adaptador de persistencia sin tocar el filtro.
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

	private final UserRepository userRepository;

	public CustomUserDetailsService(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	/**
	 * El nombre del método viene impuesto por {@link UserDetailsService}, pero el parámetro
	 * <strong>no</strong> es un email ni un username: es el UUID del usuario en formato string,
	 * tal como viaja en el claim {@code sub} del JWT.
	 */
	@Override
	public UserDetails loadUserByUsername(String userId) throws UsernameNotFoundException {
		UUID id;
		try {
			id = UUID.fromString(userId);
		} catch (IllegalArgumentException ex) {
			throw new UsernameNotFoundException("Identificador de usuario inválido: " + userId, ex);
		}
		return userRepository.findById(id)
			.map(UserPrincipal::new)
			.orElseThrow(() -> new UsernameNotFoundException("No existe el usuario " + userId));
	}
}
