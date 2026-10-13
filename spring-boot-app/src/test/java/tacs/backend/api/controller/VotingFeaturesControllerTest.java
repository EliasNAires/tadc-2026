package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import tacs.backend.application.service.VotingService;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.BusinessTime;
import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.model.Voting;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.WeatherProvider;
import tacs.backend.infrastructure.scheduler.WeatherMonitorJob;
import tacs.backend.infrastructure.scheduler.VotingCloserJob;

@SpringBootTest
@AutoConfigureMockMvc
class VotingFeaturesControllerTest {

	private static final AtomicInteger USER_SEQ = new AtomicInteger((int) (System.nanoTime() % 100_000) + 200_000);

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private ActivityRepository activityRepository;

	@Autowired
	private VotingService votingService;

	@Autowired
	private WeatherMonitorJob weatherMonitorJob;

	@Autowired
	private VotingCloserJob votingCloserJob;

	@Autowired
	private tacs.backend.domain.port.WeatherObservationRepository weatherObservationRepository;

	@MockitoBean
	private WeatherProvider weatherProvider;

	@Test
	void monitorAbreVotacion_happy() throws Exception {
		String token = register();
		UUID activityId = createActivityNearWindow(token);
		Activity activity = activityRepository.findByExternalId(activityId).orElseThrow();

		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenReturn(new Forecast(
				activity.getScheduledAt(),
				new BigDecimal("90"),
				new BigDecimal("20"),
				new BigDecimal("10"),
				WeatherSource.OPEN_METEO
			));

		weatherMonitorJob.run();
		weatherMonitorJob.run();

		MvcResult result = mockMvc.perform(get("/api/votings/open")
				.param("activity", activityId.toString())
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("OPEN"))
			.andExpect(jsonPath("$.requiredQuorum").value(1))
			.andExpect(jsonPath("$.options").isArray())
			.andReturn();

		JsonNode options = objectMapper.readTree(result.getResponse().getContentAsString()).get("options");
		assertThat(options).hasSizeGreaterThanOrEqualTo(2);
		boolean hasKeep = false;
		boolean hasAutomatic = false;
		for (JsonNode option : options) {
			if ("KEEP".equals(option.get("source").asText())) {
				hasKeep = true;
			}
			if ("AUTOMATIC".equals(option.get("source").asText())) {
				hasAutomatic = true;
			}
		}
		assertThat(hasKeep).isTrue();
		assertThat(hasAutomatic).isTrue();
	}

	@Test
	void monitorFueraDeVentana_skip() throws Exception {
		String token = register();
		UUID activityId = createActivity(token, Instant.now().plus(10, ChronoUnit.DAYS));

		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenReturn(new Forecast(
				Instant.now().plus(10, ChronoUnit.DAYS),
				new BigDecimal("90"),
				new BigDecimal("20"),
				new BigDecimal("10"),
				WeatherSource.OPEN_METEO
			));

		weatherMonitorJob.run();

		mockMvc.perform(get("/api/votings/open")
				.param("activity", activityId.toString())
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("OPEN_VOTING_NOT_FOUND"));
	}

	@Test
	void monitorClimaFavorable_noAbre() throws Exception {
		String token = register();
		UUID activityId = createActivityNearWindow(token);
		Activity activity = activityRepository.findByExternalId(activityId).orElseThrow();

		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenReturn(new Forecast(
				activity.getScheduledAt(),
				new BigDecimal("10"),
				new BigDecimal("20"),
				new BigDecimal("10"),
				WeatherSource.OPEN_METEO
			));

		weatherMonitorJob.run();

		mockMvc.perform(get("/api/votings/open")
				.param("activity", activityId.toString())
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("OPEN_VOTING_NOT_FOUND"));
	}

	@Test
	void monitorProveedorCaido_noAbreNiRompe() throws Exception {
		String token = register();
		UUID activityId = createActivityNearWindow(token);

		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenThrow(new tacs.backend.infrastructure.weather.WeatherProviderException("all providers failed"));

		weatherMonitorJob.run();

		mockMvc.perform(get("/api/votings/open")
				.param("activity", activityId.toString())
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("OPEN_VOTING_NOT_FOUND"));
	}

	@Test
	void monitorPersisteObservaciones() throws Exception {
		String token = register();
		UUID activityId = createActivityNearWindow(token);
		Activity activity = activityRepository.findByExternalId(activityId).orElseThrow();

		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenReturn(new Forecast(
				activity.getScheduledAt(),
				new BigDecimal("10"),
				new BigDecimal("20"),
				new BigDecimal("10"),
				WeatherSource.OPEN_METEO
			));

		weatherMonitorJob.run();

		assertThat(weatherObservationRepository.findByActivityId(activity.getId())).isNotEmpty();
	}

	@Test
	void detalleYMonitor_incrementanMismoContador() throws Exception {
		String token = register();
		UUID activityId = createActivityNearWindow(token);
		Activity activity = activityRepository.findByExternalId(activityId).orElseThrow();

		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenReturn(new Forecast(
				activity.getScheduledAt(),
				new BigDecimal("10"),
				new BigDecimal("20"),
				new BigDecimal("10"),
				WeatherSource.OPEN_METEO
			));

		long contadorAntesDetalle = weatherObservationRepository.getUsageCounters().total();
		long documentosAntesDetalle = countObservationDocuments();
		mockMvc.perform(get("/api/activities/{id}/weather", activityId)
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk());
		assertThat(weatherObservationRepository.getUsageCounters().total()).isEqualTo(contadorAntesDetalle + 1);
		assertThat(countObservationDocuments()).isEqualTo(documentosAntesDetalle + 1);

		long contadorAntesMonitor = weatherObservationRepository.getUsageCounters().total();
		long documentosAntesMonitor = countObservationDocuments();
		weatherMonitorJob.run();
		long documentosNuevos = countObservationDocuments() - documentosAntesMonitor;
		assertThat(documentosNuevos).isGreaterThanOrEqualTo(1);
		assertThat(weatherObservationRepository.getUsageCounters().total() - contadorAntesMonitor)
			.isEqualTo(documentosNuevos);
	}

	@Test
	void agregarOpcionManual_happy() throws Exception {
		String token = register();
		Voting voting = openVoting(token);
		Activity activity = activityRepository.findById(voting.getActivityId()).orElseThrow();
		Instant proposedAt = LocalDateTime.of(
			activity.getScheduledAt().atZone(BusinessTime.ZONE).toLocalDate().plusDays(1),
			LocalTime.of(10, 0)
		).atZone(BusinessTime.ZONE).toInstant();

		mockMvc.perform(post("/api/activities/{id}/rescheduling-options", activity.getExternalId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"proposedAt\":\"" + proposedAt + "\"}"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.votingExternalId").value(voting.getExternalId().toString()))
			.andExpect(jsonPath("$.option.source").value("MANUAL"));
	}

	@Test
	void agregarOpcionManual_horaLocal() throws Exception {
		// Política de la actividad: 09:00–20:00 de Buenos Aires (ADR-047).
		String token = register();
		Voting voting = openVoting(token);
		Activity activity = activityRepository.findById(voting.getActivityId()).orElseThrow();
		var nextDay = activity.getScheduledAt().atZone(BusinessTime.ZONE).toLocalDate().plusDays(1);
		Instant nueveLocal = LocalDateTime.of(nextDay, LocalTime.of(9, 0)).atZone(BusinessTime.ZONE).toInstant();
		Instant sieteLocal = LocalDateTime.of(nextDay, LocalTime.of(7, 0)).atZone(BusinessTime.ZONE).toInstant();
		// 07:00 de Buenos Aires son las 10:00Z: con la interpretación UTC anterior se aceptaba.
		assertThat(sieteLocal.atZone(java.time.ZoneOffset.UTC).getHour()).isEqualTo(10);

		mockMvc.perform(post("/api/activities/{id}/rescheduling-options", activity.getExternalId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"proposedAt\":\"" + nueveLocal + "\"}"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.option.source").value("MANUAL"))
			.andExpect(jsonPath("$.option.proposedAt").value(nueveLocal.toString()));

		mockMvc.perform(post("/api/activities/{id}/rescheduling-options", activity.getExternalId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"proposedAt\":\"" + sieteLocal + "\"}"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("RESCHEDULING_OPTION_OUTSIDE_POLICY"));
	}

	@Test
	void agregarOpcionManual_noOrganizador() throws Exception {
		String organizerToken = register();
		Voting voting = openVoting(organizerToken);
		Activity activity = activityRepository.findById(voting.getActivityId()).orElseThrow();
		String otherToken = register();
		Instant proposedAt = LocalDateTime.of(
			activity.getScheduledAt().atZone(BusinessTime.ZONE).toLocalDate().plusDays(1),
			LocalTime.of(10, 0)
		).atZone(BusinessTime.ZONE).toInstant();

		mockMvc.perform(post("/api/activities/{id}/rescheduling-options", activity.getExternalId())
				.header("Authorization", "Bearer " + otherToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"proposedAt\":\"" + proposedAt + "\"}"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ORGANIZER_REQUIRED"));
	}

	@Test
	void agregarOpcionManual_despuesDeClosesAt() throws Exception {
		String token = register();
		Voting voting = openVoting(token);
		Activity activity = activityRepository.findById(voting.getActivityId()).orElseThrow();
		Instant proposedAt = LocalDateTime.of(
			activity.getScheduledAt().atZone(BusinessTime.ZONE).toLocalDate().plusDays(1),
			LocalTime.of(10, 0)
		).atZone(BusinessTime.ZONE).toInstant();
		forceClose(voting);

		mockMvc.perform(post("/api/activities/{id}/rescheduling-options", activity.getExternalId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"proposedAt\":\"" + proposedAt + "\"}"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("VOTING_NOT_OPEN"));
	}

	@Test
	void registrarVoto_despuesDeClosesAt() throws Exception {
		String token = register();
		Voting voting = openVoting(token);
		UUID optionId = voting.getOptions().getFirst().getExternalId();
		forceClose(voting);

		mockMvc.perform(post("/api/votings/{id}/votes", voting.getExternalId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"optionExternalId\":\"" + optionId + "\"}"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("VOTING_NOT_OPEN"));
	}

	@Test
	void registrarVoto_happy() throws Exception {
		String token = register();
		Voting voting = openVoting(token);
		UUID optionId = voting.getOptions().getFirst().getExternalId();

		mockMvc.perform(post("/api/votings/{id}/votes", voting.getExternalId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"optionExternalId\":\"" + optionId + "\"}"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.optionExternalId").value(optionId.toString()))
			.andExpect(jsonPath("$.votingExternalId").value(voting.getExternalId().toString()));
	}

	@Test
	void cambiarVoto_happy() throws Exception {
		String token = register();
		Voting voting = openVoting(token);
		UUID first = voting.getOptions().get(0).getExternalId();
		UUID second = voting.getOptions().get(1).getExternalId();

		mockMvc.perform(post("/api/votings/{id}/votes", voting.getExternalId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"optionExternalId\":\"" + first + "\"}"))
			.andExpect(status().isCreated());

		mockMvc.perform(post("/api/votings/{id}/votes", voting.getExternalId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"optionExternalId\":\"" + second + "\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.optionExternalId").value(second.toString()))
			.andExpect(jsonPath("$.updatedAt").exists());
	}

	@Test
	void cerrarVotacion_reprogramar() throws Exception {
		String token = register();
		Voting voting = openVoting(token);
		UUID automatic = voting.getOptions().stream()
			.filter(o -> o.getSource().name().equals("AUTOMATIC"))
			.findFirst()
			.orElseThrow()
			.getExternalId();

		mockMvc.perform(post("/api/votings/{id}/votes", voting.getExternalId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"optionExternalId\":\"" + automatic + "\"}"))
			.andExpect(status().isCreated());

		forceClose(voting);
		votingCloserJob.run();
		votingCloserJob.run();

		Activity activity = activityRepository.findById(voting.getActivityId()).orElseThrow();
		assertThat(activity.getStatus().name()).isEqualTo("REPROGRAMADA");

		mockMvc.perform(get("/api/votings/{id}/results", voting.getExternalId())
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("RESOLVED"))
			.andExpect(jsonPath("$.winnerOptionExternalId").value(automatic.toString()));
	}

	@Test
	void cerrarVotacion_empateConQuorum() throws Exception {
		String organizerToken = register();
		UUID activityExternalId = createActivityNearWindow(organizerToken);
		Activity activity = activityRepository.findByExternalId(activityExternalId).orElseThrow();

		String participantToken = register();
		mockMvc.perform(post("/api/activities/{id}/participants", activity.getExternalId())
				.header("Authorization", "Bearer " + participantToken))
			.andExpect(status().isCreated());

		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenReturn(new Forecast(
				activity.getScheduledAt(),
				new BigDecimal("95"),
				new BigDecimal("5"),
				new BigDecimal("50"),
				WeatherSource.OPEN_METEO
			));
		weatherMonitorJob.run();

		Voting voting = votingService.getOpenByActivityExternalId(activityExternalId);

		UUID keep = voting.getOptions().stream()
			.filter(o -> o.getSource().name().equals("KEEP"))
			.findFirst()
			.orElseThrow()
			.getExternalId();
		UUID automatic = voting.getOptions().stream()
			.filter(o -> o.getSource().name().equals("AUTOMATIC"))
			.findFirst()
			.orElseThrow()
			.getExternalId();

		mockMvc.perform(post("/api/votings/{id}/votes", voting.getExternalId())
				.header("Authorization", "Bearer " + organizerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"optionExternalId\":\"" + keep + "\"}"))
			.andExpect(status().isCreated());
		mockMvc.perform(post("/api/votings/{id}/votes", voting.getExternalId())
				.header("Authorization", "Bearer " + participantToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"optionExternalId\":\"" + automatic + "\"}"))
			.andExpect(status().isCreated());

		forceClose(voting);
		votingCloserJob.run();

		Activity updated = activityRepository.findById(voting.getActivityId()).orElseThrow();
		assertThat(updated.getStatus().name()).isEqualTo("CANCELADA");

		mockMvc.perform(get("/api/votings/{id}/results", voting.getExternalId())
				.header("Authorization", "Bearer " + organizerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.winnerOptionExternalId").isEmpty());
	}

	private Voting openVoting(String token) throws Exception {
		UUID activityId = createActivityNearWindow(token);
		Activity activity = activityRepository.findByExternalId(activityId).orElseThrow();
		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenReturn(new Forecast(
				activity.getScheduledAt(),
				new BigDecimal("95"),
				new BigDecimal("5"),
				new BigDecimal("50"),
				WeatherSource.OPEN_METEO
			));
		weatherMonitorJob.run();
		return votingService.getOpenByActivityExternalId(activityId);
	}

	private void forceClose(Voting voting) {
		Voting stored = votingRepository.findByExternalId(voting.getExternalId()).orElseThrow();
		stored.setClosesAt(Instant.now().minus(1, ChronoUnit.MINUTES));
		votingRepository.save(stored);
	}

	@Autowired
	private tacs.backend.domain.port.VotingRepository votingRepository;

	@Autowired
	private MongoTemplate mongoTemplate;

	private long countObservationDocuments() {
		return mongoTemplate.count(new Query(), "weatherObservations");
	}

	private UUID createActivityNearWindow(String token) throws Exception {
		// warningAnticipation PT48H, scheduled in 24h → inside window
		return createActivity(token, Instant.now().plus(24, ChronoUnit.HOURS), "PT48H");
	}

	private UUID createActivity(String token, Instant scheduledAt) throws Exception {
		return createActivity(token, scheduledAt, "PT24H");
	}

	private UUID createActivity(String token, Instant scheduledAt, String warningAnticipation) throws Exception {
		String body = """
			{
			  "title": "VoteAct",
			  "description": "desc",
			  "activityType": "AIRE_LIBRE",
			  "locationName": "Parque",
			  "latitude": -34.60,
			  "longitude": -58.38,
			  "scheduledAt": "%s",
			  "minParticipants": 1,
			  "maxParticipants": 10,
			  "warningAnticipation": "%s",
			  "joinClosesHoursBefore": 1,
			  "leaveClosesHoursBefore": 1,
			  "votingClosesHoursBefore": 1,
			  "requiredQuorum": 1,
			  "maxRainProbability": 40,
			  "minTemperature": 10,
			  "maxTemperature": 35,
			  "maxWindSpeed": 40,
			  "maxDaysAfter": 7,
			  "allowedFrom": "09:00:00",
			  "allowedTo": "20:00:00"
			}
			""".formatted(scheduledAt.toString(), warningAnticipation);

		MvcResult result = mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andExpect(status().isCreated())
			.andReturn();
		return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("externalId").asText());
	}

	private String register() throws Exception {
		int n = USER_SEQ.getAndIncrement();
		MvcResult result = mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "voter%d@example.com",
					  "password": "secret"
					}
					""".formatted(n)))
			.andExpect(status().isCreated())
			.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
	}
}
