package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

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
	void registerUser_happy() throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "username": "alice",
					  "password": "secret",
					  "phone": "+5491112345678",
					  "email": "alice@example.com"
					}
					"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.token").isNotEmpty())
			.andExpect(jsonPath("$.tokenType").value("Bearer"))
			.andExpect(jsonPath("$.user.admin").value(false))
			.andExpect(jsonPath("$.user.username").value("alice"))
			.andExpect(jsonPath("$.user.password").doesNotExist())
			.andExpect(jsonPath("$.user.passwordHash").doesNotExist())
			.andReturn();

		String token = objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
		var claims = parseClaims(token);
		assertThat(claims.getExpiration()).isNull();
		assertThat(claims.getIssuedAt()).isNotNull();
		assertThat(claims.getSubject()).isEqualTo(
			objectMapper.readTree(result.getResponse().getContentAsString()).path("user").path("externalId").asText()
		);
	}

	@Test
	void registerUser_duplicate() throws Exception {
		register("bob", "bob@example.com", "+5491111111111");
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "username": "bob",
					  "password": "secret",
					  "phone": "+5491222222222",
					  "email": "bob2@example.com"
					}
					"""))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("USER_ALREADY_EXISTS"));
	}

	@Test
	void registerUser_shortPassword() throws Exception {
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "username": "shortpwd",
					  "password": "ab",
					  "phone": "+5491333333333",
					  "email": "short@example.com"
					}
					"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void loginUser_happy() throws Exception {
		register("carol", "carol@example.com", "+5491444444444");
		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "username": "carol",
					  "password": "secret"
					}
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.token").isNotEmpty())
			.andExpect(jsonPath("$.tokenType").value("Bearer"))
			.andExpect(jsonPath("$.user.username").value("carol"));
	}

	@Test
	void loginUser_invalid() throws Exception {
		register("dave", "dave@example.com", "+5491555555555");
		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "username": "dave",
					  "password": "wrong"
					}
					"""))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void loginUser_adminClaimFromDatabase() throws Exception {
		User admin = new User();
		admin.setUsername("adminuser");
		admin.setEmail("admin@example.com");
		admin.setPhone("+5491666666666");
		admin.setPasswordHash(passwordHasher.hash("secret"));
		admin.setAdmin(true);
		admin.setCreatedAt(Instant.now());
		userRepository.save(admin);

		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "username": "adminuser",
					  "password": "secret"
					}
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.user.admin").value(true));
	}

	@Test
	void protectedWithoutJwt() throws Exception {
		mockMvc.perform(get("/api/admin/statistics"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	@Test
	void adminGuard_forbidden() throws Exception {
		String token = register("eve", "eve@example.com", "+5491777777777");
		mockMvc.perform(get("/api/admin/statistics").header("Authorization", "Bearer " + token))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
	}

	@Test
	void jwtDoesNotExpire() throws Exception {
		User user = new User();
		user.setUsername("oldtoken");
		user.setEmail("old@example.com");
		user.setPhone("+5491888888888");
		user.setPasswordHash(passwordHasher.hash("secret"));
		user.setAdmin(true);
		user.setCreatedAt(Instant.now());
		user = userRepository.save(user);

		String oldToken = Jwts.builder()
			.subject(user.getExternalId().toString())
			.claim("username", user.getUsername())
			.claim("phone", user.getPhone())
			.claim("email", user.getEmail())
			.claim("admin", true)
			.issuedAt(Date.from(Instant.parse("2020-01-01T00:00:00Z")))
			.signWith(secretKey())
			.compact();

		mockMvc.perform(get("/api/admin/statistics").header("Authorization", "Bearer " + oldToken))
			.andExpect(status().isOk());
	}

	private String register(String username, String email, String phone) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "username": "%s",
					  "password": "secret",
					  "phone": "%s",
					  "email": "%s"
					}
					""".formatted(username, phone, email)))
			.andExpect(status().isCreated())
			.andReturn();
		JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
		return body.get("token").asText();
	}

	private io.jsonwebtoken.Claims parseClaims(String token) {
		return Jwts.parser().verifyWith(secretKey()).build().parseSignedClaims(token).getPayload();
	}

	private SecretKey secretKey() {
		byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
		if (keyBytes.length < 32) {
			byte[] padded = new byte[32];
			System.arraycopy(keyBytes, 0, padded, 0, Math.min(keyBytes.length, 32));
			keyBytes = padded;
		}
		return Keys.hmacShaKeyFor(keyBytes);
	}
}
