package tacs.backend.config;

import java.io.IOException;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.fasterxml.jackson.databind.ObjectMapper;

import tacs.backend.api.dto.response.ApiErrorResponse;
import tacs.backend.infrastructure.security.JwtAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(
		HttpSecurity http,
		JwtAuthenticationFilter jwtAuthenticationFilter,
		ObjectMapper objectMapper
	) throws Exception {
		http
			.csrf(csrf -> csrf.disable())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.httpBasic(basic -> basic.disable())
			.formLogin(form -> form.disable())
			.exceptionHandling(ex -> ex
				.authenticationEntryPoint(authenticationEntryPoint(objectMapper))
				.accessDeniedHandler(accessDeniedHandler(objectMapper))
			)
			.authorizeHttpRequests(auth -> {
				auth.requestMatchers("/actuator/health").permitAll();
				auth.requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/signup").permitAll();
				auth.requestMatchers(HttpMethod.POST, "/api/telegram/webhook").permitAll();
				auth.requestMatchers(HttpMethod.GET, "/api/activities/*/join").permitAll();
				// /man/** público; en prod springdoc.enabled=false → 404 sin UI
				auth.requestMatchers("/man/**").permitAll();
				auth.requestMatchers("/api/admin/**").hasRole("ADMIN");
				auth.anyRequest().authenticated();
			})
			.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

		return http.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	/**
	 * Spring Boot registra automáticamente cualquier bean de tipo {@code Filter} en la cadena de
	 * servlets general, además de la de Spring Security. Sin esto, el filtro JWT se ejecutaría dos
	 * veces por request.
	 */
	@Bean
	FilterRegistrationBean<JwtAuthenticationFilter> jwtFilterRegistration(JwtAuthenticationFilter filter) {
		FilterRegistrationBean<JwtAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
		registration.setEnabled(false);
		return registration;
	}

	private static AuthenticationEntryPoint authenticationEntryPoint(ObjectMapper objectMapper) {
		return (request, response, authException) -> writeJson(
			response,
			401,
			"AUTHENTICATION_REQUIRED",
			"Se requiere autenticación.",
			objectMapper
		);
	}

	private static AccessDeniedHandler accessDeniedHandler(ObjectMapper objectMapper) {
		return (request, response, accessDeniedException) -> writeJson(
			response,
			403,
			"ADMIN_REQUIRED",
			"Se requiere acceso de administrador.",
			objectMapper
		);
	}

	private static void writeJson(
		jakarta.servlet.http.HttpServletResponse response,
		int status,
		String code,
		String message,
		ObjectMapper objectMapper
	) throws IOException {
		response.setStatus(status);
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		objectMapper.writeValue(response.getOutputStream(), new ApiErrorResponse(code, message));
	}
}
