package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
class AdminUsersControllerTest {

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
	void listarUsuariosAdmin_sinJwt() throws Exception {
		mockMvc.perform(get("/api/admin/users"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	@Test
	void asignarRolUsuario_sinJwt() throws Exception {
		mockMvc.perform(patch("/api/admin/users/{id}/role", UUID.randomUUID())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "role": "ADMIN" }
					"""))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	@Test
	void listarUsuariosAdmin_noAdmin() throws Exception {
		String token = signup("users-noadmin-" + UUID.randomUUID() + "@example.com");
		mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + token))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"))
			.andExpect(jsonPath("$.message").value("Se requiere acceso de administrador."));
	}

	@Test
	void listarUsuariosAdmin_admin() throws Exception {
		persistUser("list-user-" + UUID.randomUUID() + "@example.com", Role.USER);
		persistUser("list-admin-" + UUID.randomUUID() + "@example.com", Role.ADMIN);

		MvcResult result = mockMvc.perform(get("/api/admin/users")
				.header("Authorization", "Bearer " + adminToken()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items").isArray())
			.andExpect(jsonPath("$.page").value(0))
			.andExpect(jsonPath("$.size").value(20))
			.andExpect(jsonPath("$.total").isNumber())
			.andReturn();

		JsonNode items = objectMapper.readTree(result.getResponse().getContentAsString()).get("items");
		assertThat(items).isNotEmpty();
		for (JsonNode item : items) {
			assertThat(item.get("id").asText()).isNotBlank();
			assertThat(item.get("username").asText()).isNotBlank();
			assertThat(item.get("email").asText()).isNotBlank();
			assertThat(item.get("role").asText()).isIn("USER", "ADMIN");
			assertThat(item.has("password")).isFalse();
			assertThat(item.has("passwordHash")).isFalse();
		}
	}

	@Test
	void listarUsuariosAdmin_filtroQ() throws Exception {
		persistUser("maria@example.com", Role.USER);

		MvcResult result = mockMvc.perform(get("/api/admin/users")
				.param("q", "maria")
				.header("Authorization", "Bearer " + adminToken()))
			.andExpect(status().isOk())
			.andReturn();

		JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
		assertThat(body.get("total").asLong()).isGreaterThanOrEqualTo(1);
		boolean found = false;
		for (JsonNode item : body.get("items")) {
			if ("maria@example.com".equals(item.get("email").asText())) {
				found = true;
				break;
			}
		}
		assertThat(found).isTrue();
	}

	@Test
	void listarUsuariosAdmin_sinResultados() throws Exception {
		mockMvc.perform(get("/api/admin/users")
				.param("q", "zzz-inexistente")
				.header("Authorization", "Bearer " + adminToken()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items").isEmpty())
			.andExpect(jsonPath("$.page").value(0))
			.andExpect(jsonPath("$.size").value(20))
			.andExpect(jsonPath("$.total").value(0));
	}

	@Test
	void listarUsuariosAdmin_roleInvalido() throws Exception {
		mockMvc.perform(get("/api/admin/users")
				.param("role", "SUPER")
				.header("Authorization", "Bearer " + adminToken()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
	}

	@Test
	void asignarRolUsuario_promover() throws Exception {
		User user = persistUser("promote-" + UUID.randomUUID() + "@example.com", Role.USER);

		mockMvc.perform(patch("/api/admin/users/{id}/role", user.getId())
				.header("Authorization", "Bearer " + adminToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "role": "ADMIN" }
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(user.getId().toString()))
			.andExpect(jsonPath("$.role").value("ADMIN"))
			.andExpect(jsonPath("$.password").doesNotExist())
			.andExpect(jsonPath("$.passwordHash").doesNotExist());

		assertThat(userRepository.findById(user.getId()).orElseThrow().getRole()).isEqualTo(Role.ADMIN);
	}

	@Test
	void asignarRolUsuario_quitar() throws Exception {
		User otherAdmin = persistUser("demote-" + UUID.randomUUID() + "@example.com", Role.ADMIN);
		String otherToken = tokenFor(otherAdmin, Role.ADMIN);

		mockMvc.perform(patch("/api/admin/users/{id}/role", otherAdmin.getId())
				.header("Authorization", "Bearer " + adminToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "role": "USER" }
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.role").value("USER"));

		assertThat(userRepository.findById(otherAdmin.getId()).orElseThrow().getRole()).isEqualTo(Role.USER);

		mockMvc.perform(get("/api/admin/statistics").header("Authorization", "Bearer " + otherToken))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
	}

	@Test
	void asignarRolUsuario_idempotente() throws Exception {
		User user = persistUser("idempotent-" + UUID.randomUUID() + "@example.com", Role.ADMIN);

		mockMvc.perform(patch("/api/admin/users/{id}/role", user.getId())
				.header("Authorization", "Bearer " + adminToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "role": "ADMIN" }
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.role").value("ADMIN"));

		assertThat(userRepository.findById(user.getId()).orElseThrow().getRole()).isEqualTo(Role.ADMIN);
	}

	@Test
	void asignarRolUsuario_propio() throws Exception {
		JsonNode admin = loginAdmin();
		UUID adminId = UUID.fromString(admin.get("user").get("id").asText());
		String token = admin.get("token").asText();

		mockMvc.perform(patch("/api/admin/users/{id}/role", adminId)
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "role": "USER" }
					"""))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("CANNOT_CHANGE_OWN_ROLE"))
			.andExpect(jsonPath("$.message").value("No podés cambiar tu propio permiso."));

		assertThat(userRepository.findById(adminId).orElseThrow().getRole()).isEqualTo(Role.ADMIN);
	}

	@Test
	void asignarRolUsuario_inexistente() throws Exception {
		mockMvc.perform(patch("/api/admin/users/{id}/role", UUID.randomUUID())
				.header("Authorization", "Bearer " + adminToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "role": "ADMIN" }
					"""))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
	}

	@Test
	void asignarRolUsuario_roleInvalido() throws Exception {
		User user = persistUser("invalid-role-" + UUID.randomUUID() + "@example.com", Role.USER);

		mockMvc.perform(patch("/api/admin/users/{id}/role", user.getId())
				.header("Authorization", "Bearer " + adminToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "role": "SUPER" }
					"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void asignarRolUsuario_tokenAdminForged() throws Exception {
		User impostor = persistUser("forged-users-" + UUID.randomUUID() + "@example.com", Role.USER);
		User target = persistUser("forged-target-" + UUID.randomUUID() + "@example.com", Role.USER);

		mockMvc.perform(patch("/api/admin/users/{id}/role", target.getId())
				.header("Authorization", "Bearer " + tokenFor(impostor, Role.ADMIN))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "role": "ADMIN" }
					"""))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
	}

	private String adminToken() throws Exception {
		return loginAdmin().get("token").asText();
	}

	private JsonNode loginAdmin() throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "admin@plancast.demo",
					  "password": "password123"
					}
					"""))
			.andExpect(status().isOk())
			.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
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
		return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
	}

	private User persistUser(String email, Role role) {
		User user = userRepository.findByEmail(email).orElseGet(() -> {
			User created = new User(email, email.substring(0, email.indexOf('@')), passwordHasher.hash("secret"));
			created.setCreatedAt(Instant.now());
			return created;
		});
		user.setRole(role);
		return userRepository.save(user);
	}

	private String tokenFor(User user, Role claimedRole) {
		return Jwts.builder()
			.subject(user.getId().toString())
			.claim("role", claimedRole.name())
			.issuedAt(new Date())
			.signWith(secretKey())
			.compact();
	}

	private SecretKey secretKey() {
		return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
	}
}
