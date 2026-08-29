package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class UserMeActivitiesControllerTest {

	private static final AtomicInteger USER_SEQ = new AtomicInteger((int) (System.nanoTime() % 100_000));

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void obtenerMisActividades_happy() throws Exception {
		String organizerToken = register();
		UUID activityA = createActivity(organizerToken, "OrganizoA", Instant.now().plus(5, ChronoUnit.DAYS));

		String participantToken = register();
		UUID activityB = createActivity(participantToken, "OrganizoB", Instant.now().plus(6, ChronoUnit.DAYS));
		mockMvc.perform(post("/api/activities/{id}/participants", activityA)
				.header("Authorization", "Bearer " + participantToken))
			.andExpect(status().isCreated());

		MvcResult result = mockMvc.perform(get("/api/users/me/activities")
				.param("filter", "all")
				.header("Authorization", "Bearer " + participantToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items").isArray())
			.andReturn();

		JsonNode items = objectMapper.readTree(result.getResponse().getContentAsString()).get("items");
		assertThat(items).hasSize(2);

		JsonNode itemA = findByExternalId(items, activityA);
		JsonNode itemB = findByExternalId(items, activityB);
		assertThat(itemA.get("role").asText()).isEqualTo("PARTICIPANT");
		assertThat(itemB.get("role").asText()).isEqualTo("ORGANIZER");
		assertThat(itemA.get("openVotingExternalId").isNull()).isTrue();
	}

	@Test
	void obtenerMisActividades_organizerAlsoParticipant_noDuplicate() throws Exception {
		String token = register();
		UUID activityA = createActivity(token, "SoloOrganizo", Instant.now().plus(4, ChronoUnit.DAYS));

		MvcResult result = mockMvc.perform(get("/api/users/me/activities")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andReturn();

		JsonNode items = objectMapper.readTree(result.getResponse().getContentAsString()).get("items");
		assertThat(items).hasSize(1);
		assertThat(items.get(0).get("externalId").asText()).isEqualTo(activityA.toString());
		assertThat(items.get(0).get("role").asText()).isEqualTo("ORGANIZER");
	}

	@Test
	void obtenerMisActividades_sinJwt() throws Exception {
		mockMvc.perform(get("/api/users/me/activities"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	private static JsonNode findByExternalId(JsonNode items, UUID externalId) {
		for (JsonNode item : items) {
			if (externalId.toString().equals(item.get("externalId").asText())) {
				return item;
			}
		}
		throw new AssertionError("Activity not found: " + externalId);
	}

	private String register() throws Exception {
		int n = USER_SEQ.getAndIncrement();
		MvcResult result = mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "username": "meact%d",
					  "password": "secret",
					  "phone": "+5491200%06d",
					  "email": "meact%d@example.com"
					}
					""".formatted(n, n, n)))
			.andExpect(status().isCreated())
			.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
	}

	private UUID createActivity(String token, String title, Instant scheduledAt) throws Exception {
		String body = """
			{
			  "title": "%s",
			  "description": "desc",
			  "activityType": "AIRE_LIBRE",
			  "locationName": "Parque",
			  "latitude": -34.60,
			  "longitude": -58.38,
			  "scheduledAt": "%s",
			  "minParticipants": 1,
			  "maxParticipants": 10,
			  "warningAnticipation": "PT24H",
			  "joinClosesHoursBefore": 24,
			  "leaveClosesHoursBefore": 24,
			  "votingClosesHoursBefore": 12,
			  "requiredQuorum": 1,
			  "maxRainProbability": 40,
			  "minTemperature": 10,
			  "maxTemperature": 35,
			  "maxWindSpeed": 40,
			  "maxDaysAfter": 7,
			  "allowedFrom": "09:00:00",
			  "allowedTo": "20:00:00"
			}
			""".formatted(title, scheduledAt.toString());

		MvcResult result = mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andExpect(status().isCreated())
			.andReturn();
		return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("externalId").asText());
	}
}
