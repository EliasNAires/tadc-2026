package tacs.backend.infrastructure.security;

import java.io.IOException;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tacs.backend.api.dto.response.ApiErrorResponse;
import tacs.backend.domain.DomainException;
import tacs.backend.domain.port.TokenProvider;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private final TokenProvider tokenProvider;
	private final ObjectMapper objectMapper;

	public JwtAuthenticationFilter(TokenProvider tokenProvider, ObjectMapper objectMapper) {
		this.tokenProvider = tokenProvider;
		this.objectMapper = objectMapper;
	}

	@Override
	protected void doFilterInternal(
		HttpServletRequest request,
		HttpServletResponse response,
		FilterChain filterChain
	) throws ServletException, IOException {
		String header = request.getHeader("Authorization");
		if (header == null || header.isBlank()) {
			filterChain.doFilter(request, response);
			return;
		}

		if (!header.startsWith("Bearer ")) {
			writeError(response, 401, "INVALID_TOKEN", "El token de acceso es inválido.");
			return;
		}

		String token = header.substring("Bearer ".length()).trim();
		try {
			TokenProvider.AuthenticatedUser user = tokenProvider.parse(token);
			var authorities = user.admin()
				? List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("ROLE_USER"))
				: List.of(new SimpleGrantedAuthority("ROLE_USER"));
			var authentication = new UsernamePasswordAuthenticationToken(user, null, authorities);
			SecurityContextHolder.getContext().setAuthentication(authentication);
			filterChain.doFilter(request, response);
		} catch (DomainException ex) {
			SecurityContextHolder.clearContext();
			writeError(response, ex.getHttpStatus(), ex.getCode(), ex.getMessage());
		}
	}

	private void writeError(HttpServletResponse response, int status, String code, String message) throws IOException {
		response.setStatus(status);
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		objectMapper.writeValue(response.getOutputStream(), new ApiErrorResponse(code, message));
	}
}
