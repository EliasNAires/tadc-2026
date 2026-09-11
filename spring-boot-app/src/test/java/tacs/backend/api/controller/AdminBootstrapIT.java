package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import tacs.backend.domain.model.Role;
import tacs.backend.domain.port.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
class AdminBootstrapIT {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Test
	void login_bootstrapAdmin() throws Exception {
		assertThat(userRepository.findByEmail("admin@plancast.demo"))
			.hasValueSatisfying(user -> assertThat(user.getRole()).isEqualTo(Role.ADMIN));

		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "admin@plancast.demo",
					  "password": "password123"
					}
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.user.role").value("ADMIN"))
			.andExpect(jsonPath("$.user.email").value("admin@plancast.demo"))
			.andExpect(jsonPath("$.user.username").value("admin"));
	}

	@Test
	void signup_stillCreatesUserRole() throws Exception {
		mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "bootstrap-signup@example.com",
					  "password": "secret"
					}
					"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.user.role").value("USER"));
	}
}
