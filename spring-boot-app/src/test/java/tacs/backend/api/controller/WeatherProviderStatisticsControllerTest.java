package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import tacs.backend.domain.model.HttpCircuitState;
import tacs.backend.domain.model.HttpClientMetric;
import tacs.backend.domain.port.HttpClientMetrics;
import tacs.backend.domain.port.HttpClientStatusRepository;
import tacs.backend.domain.port.WeatherCacheStats;

@SpringBootTest
@AutoConfigureMockMvc
class WeatherProviderStatisticsControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private MongoTemplate mongoTemplate;

	@Autowired
	private HttpClientStatusRepository statusRepository;

	@MockitoBean
	private HttpClientMetrics httpClientMetrics;

	@MockitoBean
	private WeatherCacheStats weatherCacheStats;

	@Test
	void estadisticasProveedor_noAdmin() throws Exception {
		mockMvc.perform(get("/api/admin/weather-providers/history")
				.header("Authorization", "Bearer " + signup("stats-provider-" + UUID.randomUUID() + "@example.com")))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
	}

	@Test
	void estadisticasProveedor_snapshot() throws Exception {
		when(weatherCacheStats.currentHitRatio()).thenReturn(0.42d);
		when(weatherCacheStats.legacyHitRatio()).thenReturn(0.25d);
		when(httpClientMetrics.list()).thenReturn(List.of(
			new HttpClientMetric("open-meteo", HttpCircuitState.CLOSED, 0),
			new HttpClientMetric("legacy-weather", HttpCircuitState.OPEN, 4)
		));

		MvcResult result = mockMvc.perform(get("/api/admin/statistics")
				.header("Authorization", "Bearer " + adminToken()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.activitiesTotal").isNumber())
			.andExpect(jsonPath("$.weatherObservationsCached").isNumber())
			.andReturn();

		JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
		assertThat(body.get("weatherCaches").get("legacy").get("cacheHitRatio").asDouble()).isCloseTo(0.25d, within(0.0001d));
		assertThat(body.get("weatherCaches").get("current").get("cacheHitRatio").asDouble()).isCloseTo(0.42d, within(0.0001d));
		JsonNode legacy = client(body.get("httpClients"), "legacy-weather");
		JsonNode current = client(body.get("httpClients"), "open-meteo");
		assertThat(legacy.get("circuitBreaker").asText()).isEqualTo("OPEN");
		assertThat(legacy.get("status").asText()).isEqualTo("DOWN");
		assertThat(legacy.get("errors").asLong()).isEqualTo(4);
		assertThat(current.get("circuitBreaker").asText()).isEqualTo("CLOSED");
		assertThat(current.get("status").asText()).isEqualTo("OK");
	}

	@Test
	void estadisticasProveedor_historial() throws Exception {
		Instant insideEarly = Instant.parse("2020-01-01T18:00:00Z");
		Instant insideLate = Instant.parse("2020-01-01T19:00:00Z");
		Instant outside = Instant.parse("2020-01-02T18:00:00Z");
		mongoTemplate.remove(
			Query.query(Criteria.where("at").gte(insideEarly).lte(outside)),
			"httpClientStatusPoints"
		);
		statusRepository.append(insideLate, "legacy-weather", HttpCircuitState.HALF_OPEN);
		statusRepository.append(insideEarly, "legacy-weather", HttpCircuitState.OPEN);
		statusRepository.append(outside, "legacy-weather", HttpCircuitState.CLOSED);

		mockMvc.perform(get("/api/admin/weather-providers/history")
				.header("Authorization", "Bearer " + adminToken())
				.param("from", "2020-01-01T00:00:00Z")
				.param("to", "2020-01-01T23:00:00Z"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.points.length()").value(2))
			.andExpect(jsonPath("$.points[0].at").value("2020-01-01T18:00:00Z"))
			.andExpect(jsonPath("$.points[0].client").value("legacy-weather"))
			.andExpect(jsonPath("$.points[0].circuitBreaker").value("OPEN"))
			.andExpect(jsonPath("$.points[0].status").value("DOWN"))
			.andExpect(jsonPath("$.points[1].at").value("2020-01-01T19:00:00Z"))
			.andExpect(jsonPath("$.points[1].circuitBreaker").value("HALF_OPEN"))
			.andExpect(jsonPath("$.points[1].status").value("DEGRADED"));
	}

	@Test
	void estadisticasProveedor_rangoInvalido() throws Exception {
		mockMvc.perform(get("/api/admin/weather-providers/history")
				.header("Authorization", "Bearer " + adminToken())
				.param("from", "ayer"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
	}

	private static JsonNode client(JsonNode clients, String name) {
		for (JsonNode node : clients) {
			if (name.equals(node.get("name").asText())) {
				return node;
			}
		}
		throw new AssertionError("cliente ausente: " + name);
	}

	private String adminToken() throws Exception {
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
		return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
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
}
