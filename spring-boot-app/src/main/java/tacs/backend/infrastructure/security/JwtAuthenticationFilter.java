package tacs.backend.infrastructure.security;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tacs.backend.domain.DomainException;
import tacs.backend.domain.port.TokenProvider;

/**
 * Puebla el {@code SecurityContext} a partir del header {@code Authorization: Bearer <JWT>}.
 *
 * <p>El filtro <strong>nunca corta la cadena</strong>: si no hay token, si el token es inválido o
 * si el usuario ya no existe, la request sigue sin autenticar y es la {@code SecurityFilterChain}
 * la que decide si eso es un 401, un 403 o una ruta pública (ADR-041). Eso concentra el manejo de
 * errores en un solo lugar y evita que un header malformado rompa las rutas públicas.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
	private static final String BEARER_PREFIX = "Bearer ";

	private final TokenProvider tokenProvider;
	private final CustomUserDetailsService userDetailsService;

	public JwtAuthenticationFilter(TokenProvider tokenProvider, CustomUserDetailsService userDetailsService) {
		this.tokenProvider = tokenProvider;
		this.userDetailsService = userDetailsService;
	}

	@Override
	protected void doFilterInternal(
		HttpServletRequest request,
		HttpServletResponse response,
		FilterChain filterChain
	) throws ServletException, IOException {
		String header = request.getHeader("Authorization");
		if (header == null || !header.startsWith(BEARER_PREFIX)) {
			filterChain.doFilter(request, response);
			return;
		}

		String token = header.substring(BEARER_PREFIX.length()).trim();
		if (token.isEmpty()) {
			filterChain.doFilter(request, response);
			return;
		}

		try {
			TokenProvider.JwtPayload payload = tokenProvider.parse(token);
			UserDetails userDetails = userDetailsService.loadUserByUsername(payload.userId().toString());

			var authentication = new UsernamePasswordAuthenticationToken(
				userDetails,
				null,
				userDetails.getAuthorities()
			);
			authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
			SecurityContextHolder.getContext().setAuthentication(authentication);
		} catch (DomainException | UsernameNotFoundException ex) {
			SecurityContextHolder.clearContext();
			log.debug("Request sin autenticar: {}", ex.getMessage());
		}

		filterChain.doFilter(request, response);
	}
}
