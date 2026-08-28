package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.Voting;
import tacs.backend.domain.model.VotingStatus;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.VotingRepository;
import tacs.backend.domain.port.WeatherProvider;
import tacs.backend.infrastructure.weather.WeatherProviderException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc
class ActivityFeaturesControllerTest {

	private static final AtomicInteger USER_SEQ = new AtomicInteger(1);

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private VotingRepository votingRepository;

	@Autowired
	private ActivityRepository activityRepository;

	@MockitoBean
	private WeatherProvider weatherProvider;

	@Test
	void buscarActividades_happy() throws Exception {
		String token = register();
		createActivity(token, "Picnic", "OUTDOOR", "Parque Centenario", Instant.now().plus(5, ChronoUnit.DAYS));
		UUID cancelledId = createActivity(token, "Cancelada", "OUTDOOR", "Otro Lugar", Instant.now().plus(6, ChronoUnit.DAYS));
		mockMvc.perform(post("/api/activities/{id}/cancel", cancelledId)
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk());

		MvcResult result = mockMvc.perform(get("/api/activities")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items").isArray())
			.andExpect(jsonPath("$.page").value(0))
			.andExpect(jsonPath("$.size").value(20))
			.andReturn();

		JsonNode items = objectMapper.readTree(result.getResponse().getContentAsString()).get("items");
		assertThat(items).isNotEmpty();
		for (JsonNode item : items) {
			assertThat(item.get("externalId").asText()).isNotBlank();
			assertThat(item.get("status").asText()).isIn("PROPUESTA", "CONFIRMADA", "REPROGRAMADA");
			assertThat(item.get("status").asText()).isNotIn("CANCELADA", "FINALIZADA");
		}
	}

	@Test
	void buscarActividades_filtroTipo() throws Exception {
		String token = register();
		String uniqueType = "SPORT_" + USER_SEQ.get();
		createActivity(token, "Futbol", uniqueType, "Cancha", Instant.now().plus(4, ChronoUnit.DAYS));
		createActivity(token, "Asado", "SOCIAL_" + USER_SEQ.get(), "Quincho", Instant.now().plus(5, ChronoUnit.DAYS));

		mockMvc.perform(get("/api/activities")
				.param("type", uniqueType)
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.items[0].title").value("Futbol"));
	}

	@Test
	void buscarActividades_vacio() throws Exception {
		String token = register();
		mockMvc.perform(get("/api/activities")
				.param("type", "NO_EXISTE_" + USER_SEQ.get())
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items").isEmpty())
			.andExpect(jsonPath("$.total").value(0))
			.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void buscarActividades_sinJwt() throws Exception {
		mockMvc.perform(get("/api/activities"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	@Test
	void previewJoin_publico() throws Exception {
		String token = register();
		UUID externalId = createActivity(token, "JoinPreview", "OUTDOOR", "Plaza", Instant.now().plus(3, ChronoUnit.DAYS));

		mockMvc.perform(get("/api/activities/{id}/join", externalId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.externalId").value(externalId.toString()))
			.andExpect(jsonPath("$.title").value("JoinPreview"))
			.andExpect(jsonPath("$.participantsCount").value(1))
			.andExpect(jsonPath("$.maxParticipants").exists())
			.andExpect(jsonPath("$.organizerId").doesNotExist());
	}

	@Test
	void sumarseAActividad_happy() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivity(organizerToken, "JoinHappy", "OUTDOOR", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
		String joinerToken = register();

		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.activityExternalId").value(externalId.toString()))
			.andExpect(jsonPath("$.participantsCount").value(2))
			.andExpect(jsonPath("$.joinedAt").exists());
	}

	@Test
	void sumarseAActividad_alcanzaMinimo() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivity(organizerToken, "MinQuorum", "OUTDOOR", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
		mockMvc.perform(get("/api/activities/{id}", externalId).header("Authorization", "Bearer " + organizerToken))
			.andExpect(jsonPath("$.status").value("PROPUESTA"));

		String joinerToken = register();
		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.participantsCount").value(2));

		mockMvc.perform(get("/api/activities/{id}", externalId).header("Authorization", "Bearer " + organizerToken))
			.andExpect(jsonPath("$.status").value("CONFIRMADA"));
	}

	@Test
	void sumarseAActividad_cupoLleno() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivity(organizerToken, "Full", "OUTDOOR", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 1, 1);
		String joinerToken = register();

		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ACTIVITY_FULL"));
	}

	@Test
	void sumarseAActividad_plazoCerrado() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivityWithDeadlines(
			organizerToken,
			"LateJoin",
			Instant.now().plus(2, ChronoUnit.HOURS),
			3,
			1,
			2,
			10
		);
		String joinerToken = register();

		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("JOIN_DEADLINE_PASSED"));
	}

	@Test
	void sumarseAActividad_duplicado() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivity(organizerToken, "Dup", "OUTDOOR", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);

		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + organizerToken))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ALREADY_PARTICIPATING"));
	}

	@Test
	void bajarseDeActividad_happy() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivity(organizerToken, "LeaveHappy", "OUTDOOR", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
		String joinerToken = register();
		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isCreated());

		mockMvc.perform(delete("/api/activities/{id}/participants/me", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isNoContent());
	}

	@Test
	void bajarseDeActividad_caeBajoMinimo() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivity(organizerToken, "UnderMin", "OUTDOOR", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 3, 10);
		String joiner1 = register();
		String joiner2 = register();
		mockMvc.perform(post("/api/activities/{id}/participants", externalId).header("Authorization", "Bearer " + joiner1))
			.andExpect(status().isCreated());
		mockMvc.perform(post("/api/activities/{id}/participants", externalId).header("Authorization", "Bearer " + joiner2))
			.andExpect(status().isCreated());
		mockMvc.perform(get("/api/activities/{id}", externalId).header("Authorization", "Bearer " + organizerToken))
			.andExpect(jsonPath("$.status").value("CONFIRMADA"))
			.andExpect(jsonPath("$.participantsCount").value(3));

		mockMvc.perform(delete("/api/activities/{id}/participants/me", externalId)
				.header("Authorization", "Bearer " + joiner2))
			.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/activities/{id}", externalId).header("Authorization", "Bearer " + organizerToken))
			.andExpect(jsonPath("$.status").value("PROPUESTA"))
			.andExpect(jsonPath("$.participantsCount").value(2));
	}

	@Test
	void bajarseDeActividad_plazoCerrado() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivityWithDeadlines(
			organizerToken,
			"LateLeave",
			Instant.now().plus(2, ChronoUnit.HOURS),
			1,
			3,
			2,
			10
		);
		String joinerToken = register();
		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isCreated());

		mockMvc.perform(delete("/api/activities/{id}/participants/me", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("LEAVE_DEADLINE_PASSED"));
	}

	@Test
	void consultarPronostico_aceptable() throws Exception {
		String token = register();
		UUID externalId = createActivity(token, "WeatherOk", "OUTDOOR", "Parque", Instant.now().plus(2, ChronoUnit.DAYS));
		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenReturn(new Forecast(
				Instant.now().plus(2, ChronoUnit.DAYS),
				BigDecimal.valueOf(10),
				BigDecimal.valueOf(22),
				BigDecimal.valueOf(5)
			));

		mockMvc.perform(get("/api/activities/{id}/weather", externalId)
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.activityExternalId").value(externalId.toString()))
			.andExpect(jsonPath("$.evaluation").value("ACCEPTABLE"))
			.andExpect(jsonPath("$.rainProbability").value(10))
			.andExpect(jsonPath("$.provider").doesNotExist());
	}

	@Test
	void consultarPronostico_unavailable() throws Exception {
		String token = register();
		UUID externalId = createActivity(token, "WeatherDown", "OUTDOOR", "Parque", Instant.now().plus(2, ChronoUnit.DAYS));
		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenThrow(new WeatherProviderException("all failed"));

		mockMvc.perform(get("/api/activities/{id}/weather", externalId)
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.evaluation").value("UNAVAILABLE"));
	}

	@Test
	void consultarPronostico_fechaLejana() throws Exception {
		String token = register();
		UUID externalId = createActivity(token, "FarFuture", "OUTDOOR", "Parque", Instant.now().plus(20, ChronoUnit.DAYS));

		mockMvc.perform(get("/api/activities/{id}/weather", externalId)
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.evaluation").value("UNAVAILABLE"));
	}

	private String register() throws Exception {
		int n = USER_SEQ.getAndIncrement();
		MvcResult result = mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "username": "user%d",
					  "password": "secret",
					  "phone": "+5491100%06d",
					  "email": "user%d@example.com"
					}
					""".formatted(n, n, n)))
			.andExpect(status().isCreated())
			.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
	}

	private UUID createActivity(String token, String title, String type, String location, Instant scheduledAt) throws Exception {
		return createActivity(token, title, type, location, scheduledAt, 1, 10);
	}

	private UUID createActivity(
		String token,
		String title,
		String type,
		String location,
		Instant scheduledAt,
		int minParticipants,
		int maxParticipants
	) throws Exception {
		return createActivityWithDeadlines(
			token,
			title,
			scheduledAt,
			24,
			24,
			minParticipants,
			maxParticipants,
			type,
			location
		);
	}

	private UUID createActivityWithDeadlines(
		String token,
		String title,
		Instant scheduledAt,
		int joinClosesHoursBefore,
		int leaveClosesHoursBefore,
		int minParticipants,
		int maxParticipants
	) throws Exception {
		return createActivityWithDeadlines(
			token,
			title,
			scheduledAt,
			joinClosesHoursBefore,
			leaveClosesHoursBefore,
			minParticipants,
			maxParticipants,
			"OUTDOOR",
			"Parque"
		);
	}

	private UUID createActivityWithDeadlines(
		String token,
		String title,
		Instant scheduledAt,
		int joinClosesHoursBefore,
		int leaveClosesHoursBefore,
		int minParticipants,
		int maxParticipants,
		String type,
		String location
	) throws Exception {
		String body = """
			{
			  "title": "%s",
			  "description": "desc",
			  "activityType": "%s",
			  "locationName": "%s",
			  "latitude": -34.60,
			  "longitude": -58.38,
			  "scheduledAt": "%s",
			  "minParticipants": %d,
			  "maxParticipants": %d,
			  "warningAnticipation": "PT24H",
			  "joinClosesHoursBefore": %d,
			  "leaveClosesHoursBefore": %d,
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
			""".formatted(
			title,
			type,
			location,
			scheduledAt.toString(),
			minParticipants,
			maxParticipants,
			joinClosesHoursBefore,
			leaveClosesHoursBefore
		);

		MvcResult result = mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andExpect(status().isCreated())
			.andReturn();
		return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("externalId").asText());
	}

	@Test
	void sumarseAActividad_actividadCancelada() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivity(organizerToken, "CancelJoin", "OUTDOOR", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
		String joinerToken = register();

		// Cancelar la actividad
		mockMvc.perform(post("/api/activities/{id}/cancel", externalId)
				.header("Authorization", "Bearer " + organizerToken))
			.andExpect(status().isOk());

		// Intentar sumarse
		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ACTIVITY_ALREADY_CANCELLED"));
	}

	@Test
	void sumarseAActividad_votacionEnCurso() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivity(organizerToken, "VoteInProgressJoin", "OUTDOOR", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
		String joinerToken = register();

		// Buscar la actividad para obtener su ID interno y crear una votación abierta
		Activity activity = activityRepository.findByExternalId(externalId).orElseThrow();
		Voting voting = new Voting();
		voting.setActivityId(activity.getId());
		voting.setStatus(VotingStatus.OPEN);
		voting.setOpenedAt(Instant.now());
		voting.setClosesAt(activity.getScheduledAt().minus(12, ChronoUnit.HOURS));
		voting.setRequiredQuorum(1);
		votingRepository.save(voting);

		// Intentar sumarse
		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("VOTING_IN_PROGRESS"));
	}

	@Test
	void bajarseDeActividad_organizador() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivity(organizerToken, "OrgLeave", "OUTDOOR", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);

		// El organizador intenta bajarse
		mockMvc.perform(delete("/api/activities/{id}/participants/me", externalId)
				.header("Authorization", "Bearer " + organizerToken))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ORGANIZER_CANNOT_LEAVE"));
	}

	@Test
	void bajarseDeActividad_actividadCancelada() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivity(organizerToken, "CancelLeave", "OUTDOOR", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
		String joinerToken = register();

		// El invitado se suma
		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isCreated());

		// Cancelar la actividad
		mockMvc.perform(post("/api/activities/{id}/cancel", externalId)
				.header("Authorization", "Bearer " + organizerToken))
			.andExpect(status().isOk());

		// El invitado intenta bajarse
		mockMvc.perform(delete("/api/activities/{id}/participants/me", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ACTIVITY_ALREADY_CANCELLED"));
	}

	@Test
	void bajarseDeActividad_votacionEnCurso() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivity(organizerToken, "VoteInProgressLeave", "OUTDOOR", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
		String joinerToken = register();

		// El invitado se suma
		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isCreated());

		// Buscar la actividad para obtener su ID interno y crear una votación abierta
		Activity activity = activityRepository.findByExternalId(externalId).orElseThrow();
		Voting voting = new Voting();
		voting.setActivityId(activity.getId());
		voting.setStatus(VotingStatus.OPEN);
		voting.setOpenedAt(Instant.now());
		voting.setClosesAt(activity.getScheduledAt().minus(12, ChronoUnit.HOURS));
		voting.setRequiredQuorum(1);
		votingRepository.save(voting);

		// El invitado intenta bajarse
		mockMvc.perform(delete("/api/activities/{id}/participants/me", externalId)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("VOTING_IN_PROGRESS"));
	}
}
