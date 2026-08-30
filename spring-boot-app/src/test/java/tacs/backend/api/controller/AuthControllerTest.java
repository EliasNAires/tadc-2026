package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.PasswordHasher;
import tacs.backend.domain.port.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordHasher passwordHasher;

	@Value("${plancast.jwt.secret}")
	private String jwtSecret;

	@Test
	void signup_happy() throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "alice@example.com",
					  "password": "secret"
					}
					"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.token").isNotEmpty())
			.andExpect(jsonPath("$.tokenType").value("Bearer"))
			.andExpect(jsonPath("$.user.role").value("USER"))
			.andExpect(jsonPath("$.user.email").value("alice@example.com"))
			.andExpect(jsonPath("$.user.password").doesNotExist())
			.andExpect(jsonPath("$.user.passwordHash").doesNotExist())
			.andReturn();

		JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
		var claims = parseClaims(body.get("token").asText());
		assertThat(claims.getExpiration()).isNull();
		assertThat(claims.getIssuedAt()).isNotNull();
		assertThat(claims.getSubject()).isEqualTo(body.path("user").path("id").asText());
		assertThat(claims.get("role", String.class)).isEqualTo("USER");
	}

	@Test
	void signup_derivesUsernameFromEmail() throws Exception {
		mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "  Ana.Perez@Example.COM  ",
					  "password": "secret"
					}
					"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.user.username").value("ana.perez"))
			.andExpect(jsonPath("$.user.email").value("ana.perez@example.com"));
	}

	@Test
	void signup_duplicateEmailIgnoringCase() throws Exception {
		signup("bob@example.com");
		mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "BOB@Example.com",
					  "password": "secret"
					}
					"""))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("USER_ALREADY_EXISTS"));
	}

	@Test
	void signup_shortPassword() throws Exception {
		mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "short@example.com",
					  "password": "ab"
					}
					"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void login_happy() throws Exception {
		signup("carol@example.com");
		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "  CAROL@Example.com ",
					  "password": "secret"
					}
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.token").isNotEmpty())
			.andExpect(jsonPath("$.tokenType").value("Bearer"))
			.andExpect(jsonPath("$.user.email").value("carol@example.com"));
	}

	@Test
	void login_invalid() throws Exception {
		signup("dave@example.com");
		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "dave@example.com",
					  "password": "wrong"
					}
					"""))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void login_unknownEmail() throws Exception {
		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "nadie@example.com",
					  "password": "secret"
					}
					"""))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void login_roleClaimFromDatabase() throws Exception {
		persistUser("admin@example.com", Role.ADMIN);

		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "admin@example.com",
					  "password": "secret"
					}
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.user.role").value("ADMIN"));
	}

	@Test
	void protectedWithoutJwt() throws Exception {
		mockMvc.perform(get("/api/admin/statistics"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	/** Un token corrupto ya no produce INVALID_TOKEN: el filtro no corta, decide la cadena (ADR-039). */
	@Test
	void protectedWithMalformedJwt() throws Exception {
		mockMvc.perform(get("/api/admin/statistics").header("Authorization", "Bearer basura"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	/** Un header malformado ya no rompe las rutas públicas. */
	@Test
	void publicRouteIgnoresMalformedAuthorizationHeader() throws Exception {
		signup("frank@example.com");
		mockMvc.perform(post("/api/auth/login")
				.header("Authorization", "basura")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "frank@example.com",
					  "password": "secret"
					}
					"""))
			.andExpect(status().isOk());
	}

	/** Revocación (ADR-039): la firma sigue siendo válida, pero el usuario ya no existe. */
	@Test
	void validTokenOfDeletedUserIsRejected() throws Exception {
		String token = Jwts.builder()
			.subject(UUID.randomUUID().toString())
			.claim("role", Role.ADMIN.name())
			.issuedAt(new Date())
			.signWith(secretKey())
			.compact();

		mockMvc.perform(get("/api/admin/statistics").header("Authorization", "Bearer " + token))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	@Test
	void adminGuard_forbidden() throws Exception {
		String token = signup("eve@example.com");
		mockMvc.perform(get("/api/admin/statistics").header("Authorization", "Bearer " + token))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
	}

	@Test
	void jwtDoesNotExpire() throws Exception {
		User user = persistUser("old@example.com", Role.ADMIN);

		String oldToken = Jwts.builder()
			.subject(user.getId().toString())
			.claim("role", Role.ADMIN.name())
			.issuedAt(Date.from(Instant.parse("2020-01-01T00:00:00Z")))
			.signWith(secretKey())
			.compact();

		mockMvc.perform(get("/api/admin/statistics").header("Authorization", "Bearer " + oldToken))
			.andExpect(status().isOk());
	}

	/** El rol se resuelve siempre desde la base; el claim del token no se lee (ADR-038). */
	@Test
	void roleClaimIsNotTrusted() throws Exception {
		User user = persistUser("impostor@example.com", Role.USER);

		String forgedToken = Jwts.builder()
			.subject(user.getId().toString())
			.claim("role", Role.ADMIN.name())
			.issuedAt(new Date())
			.signWith(secretKey())
			.compact();

		mockMvc.perform(get("/api/admin/statistics").header("Authorization", "Bearer " + forgedToken))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
	}

	private User persistUser(String email, Role role) {
		User user = new User(email, email.substring(0, email.indexOf('@')), passwordHasher.hash("secret"));
		user.setRole(role);
		user.setCreatedAt(Instant.now());
		return userRepository.save(user);
	}

	private String signup(String email) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "%s",
					  "password": "secret"
					}
					""".formatted(email)))
			.andExpect(status().isCreated())
			.andReturn();
		JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
		return body.get("token").asText();
	}

	private io.jsonwebtoken.Claims parseClaims(String token) {
		return Jwts.parser().verifyWith(secretKey()).build().parseSignedClaims(token).getPayload();
	}

	private SecretKey secretKey() {
		return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
	}
}
