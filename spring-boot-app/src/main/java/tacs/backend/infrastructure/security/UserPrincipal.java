package tacs.backend.infrastructure.security;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import tacs.backend.domain.model.User;

/**
 * Envoltorio de {@link User} para Spring Security.
 *
 * <p>Existe para no meter Spring Security dentro del dominio: {@code User} no implementa
 * {@link UserDetails}.
 */
public class UserPrincipal implements UserDetails {

	private final User user;

	public UserPrincipal(User user) {
		this.user = user;
	}

	public User getUser() {
		return user;
	}

	/**
	 * El prefijo {@code ROLE_} es obligatorio: {@code hasRole("ADMIN")} en {@code SecurityConfig}
	 * compara contra la authority {@code ROLE_ADMIN}. Sin el prefijo no falla nada visible,
	 * simplemente todo da 403.
	 */
	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
	}

	@Override
	public String getPassword() {
		return user.getPasswordHash();
	}

	/** El email es el identificador real del usuario (ADR-039). */
	@Override
	public String getUsername() {
		return user.getEmail();
	}

	@Override
	public boolean isAccountNonExpired() {
		return true;
	}

	@Override
	public boolean isAccountNonLocked() {
		return true;
	}

	@Override
	public boolean isCredentialsNonExpired() {
		return true;
	}

	@Override
	public boolean isEnabled() {
		return true;
	}
}
