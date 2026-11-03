package tacs.backend.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.ObjectMapper;

/** F-029: preferencia de proveedor de clima del usuario autenticado. */
@SpringBootTest
@AutoConfigureMockMvc
class WeatherProviderPreferenceControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void leerPreferencia_sinJwt() throws Exception {
		mockMvc.perform(get("/api/users/me/weather-provider"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	@Test
	void guardarPreferencia_sinJwt() throws Exception {
		mockMvc.perform(put("/api/users/me/weather-provider")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "provider": "LEGACY" }
					"""))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	@Test
	void usuarioNuevo_arrancaEnCurrent() throws Exception {
		String token = signup();

		mockMvc.perform(get("/api/users/me/weather-provider").header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.provider").value("CURRENT"));
	}

	@Test
	void guardarPreferencia_legacy_sePersiste() throws Exception {
		String token = signup();

		mockMvc.perform(put("/api/users/me/weather-provider")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "provider": "LEGACY" }
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.provider").value("LEGACY"));

		mockMvc.perform(get("/api/users/me/weather-provider").header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.provider").value("LEGACY"));
	}

	@Test
	void guardarPreferencia_valorInvalido() throws Exception {
		String token = signup();

		mockMvc.perform(put("/api/users/me/weather-provider")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "provider": "OPEN_METEO" }
					"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		mockMvc.perform(get("/api/users/me/weather-provider").header("Authorization", "Bearer " + token))
			.andExpect(jsonPath("$.provider").value("CURRENT"));
	}

	@Test
	void guardarPreferencia_bodyVacio() throws Exception {
		String token = signup();

		mockMvc.perform(put("/api/users/me/weather-provider")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void guardarPreferencia_jsonInvalido() throws Exception {
		String token = signup();

		mockMvc.perform(put("/api/users/me/weather-provider")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"provider\": "))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void guardarPreferencia_noAfectaAOtroUsuario() throws Exception {
		String tokenA = signup();
		String tokenB = signup();

		mockMvc.perform(put("/api/users/me/weather-provider")
				.header("Authorization", "Bearer " + tokenA)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "provider": "LEGACY" }
					"""))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/users/me/weather-provider").header("Authorization", "Bearer " + tokenB))
			.andExpect(jsonPath("$.provider").value("CURRENT"));
	}

	private String signup() throws Exception {
		String email = "weather-pref-" + UUID.randomUUID() + "@example.com";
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
}
