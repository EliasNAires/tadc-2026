package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.model.Notification;
import tacs.backend.domain.model.NotificationDeliveryStatus;
import tacs.backend.domain.model.NotificationType;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.model.WeatherEvaluationResult;
import tacs.backend.domain.model.WeatherObservation;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.NotificationRepository;
import tacs.backend.domain.port.PasswordHasher;
import tacs.backend.domain.port.UserRepository;
import tacs.backend.domain.port.WeatherObservationRepository;
import tacs.backend.support.TestJwtFactory;

@SpringBootTest
@AutoConfigureMockMvc
class AdminStatisticsControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private ActivityRepository activityRepository;

	@Autowired
	private NotificationRepository notificationRepository;

	@Autowired
	private WeatherObservationRepository weatherObservationRepository;

	@Autowired
	private PasswordHasher passwordHasher;

	@Autowired
	private MongoTemplate mongoTemplate;

	@Autowired
	private TestJwtFactory jwt;

	@Test
	void obtenerEstadisticas_sinJwt() throws Exception {
		mockMvc.perform(get("/api/admin/statistics"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	@Test
	void obtenerEstadisticas_noAdmin() throws Exception {
		String token = signup("stats-user-" + UUID.randomUUID() + "@example.com");
		mockMvc.perform(get("/api/admin/statistics").header("Authorization", "Bearer " + token))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"))
			.andExpect(jsonPath("$.message").value("Se requiere acceso de administrador."));
	}

	@Test
	void obtenerEstadisticas_admin() throws Exception {
		Instant now = Instant.now();
		persistActivity(ActivityStatus.PROPUESTA, now.plus(2, ChronoUnit.DAYS), now);
		persistActivity(ActivityStatus.CONFIRMADA, now, now);
		persistActivity(ActivityStatus.REPROGRAMADA, now.plus(3, ChronoUnit.DAYS), now.minus(1, ChronoUnit.DAYS));
		persistActivity(ActivityStatus.CANCELADA, now, now);
		persistActivity(ActivityStatus.FINALIZADA, now.minus(1, ChronoUnit.DAYS), now);
		persistNotification();
		persistObservation();

		MvcResult result = mockMvc.perform(get("/api/admin/statistics")
				.header("Authorization", "Bearer " + adminToken()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.activitiesTotal").isNumber())
			.andExpect(jsonPath("$.activitiesActiveToday").isNumber())
			.andExpect(jsonPath("$.usersTotal").isNumber())
			.andExpect(jsonPath("$.rescheduledLast7d").isNumber())
			.andExpect(jsonPath("$.weatherObservationsTotal").isNumber())
			.andExpect(jsonPath("$.weatherObservationsCached").isNumber())
			.andExpect(jsonPath("$.weatherByProvider.OPEN_METEO").isNumber())
			.andExpect(jsonPath("$.weatherByProvider.OPENWEATHERMAP").isNumber())
			.andExpect(jsonPath("$.weatherByProvider.VISUALCROSSING").isNumber())
			.andExpect(jsonPath("$.weatherByProvider.LEGACY").isNumber())
			.andExpect(jsonPath("$.notificationsTotal").isNumber())
			.andExpect(jsonPath("$.httpClients.length()").value(5))
			.andExpect(jsonPath("$.httpClients[0].name").value("open-meteo"))
			.andExpect(jsonPath("$.httpClients[0].circuitBreaker").value("CLOSED"))
			.andExpect(jsonPath("$.httpClients[0].status").value("OK"))
			.andExpect(jsonPath("$.httpClients[3].name").value("legacy-weather"))
			.andExpect(jsonPath("$.httpClients[4].name").value("telegram"))
			.andExpect(jsonPath("$.weatherCaches.current.cacheHitRatio").isNumber())
			.andExpect(jsonPath("$.weatherCaches.legacy.cacheHitRatio").isNumber())
			.andExpect(jsonPath("$.byStatus.PROPUESTA").isNumber())
			.andExpect(jsonPath("$.byStatus.CONFIRMADA").isNumber())
			.andExpect(jsonPath("$.byStatus.REPROGRAMADA").isNumber())
			.andExpect(jsonPath("$.byStatus.CANCELADA").isNumber())
			.andExpect(jsonPath("$.byStatus.FINALIZADA").isNumber())
			.andExpect(jsonPath("$.status").doesNotExist())
			.andReturn();

		JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
		long activitiesTotal = body.get("activitiesTotal").asLong();
		long statusSum = body.get("byStatus").get("PROPUESTA").asLong()
			+ body.get("byStatus").get("CONFIRMADA").asLong()
			+ body.get("byStatus").get("REPROGRAMADA").asLong()
			+ body.get("byStatus").get("CANCELADA").asLong()
			+ body.get("byStatus").get("FINALIZADA").asLong();
		assertThat(statusSum).isEqualTo(activitiesTotal);
		assertThat(body.get("activitiesTotal").asLong()).isGreaterThanOrEqualTo(0);
		assertThat(body.get("activitiesActiveToday").asLong()).isGreaterThanOrEqualTo(0);
		assertThat(body.get("usersTotal").asLong()).isGreaterThanOrEqualTo(0);
		assertThat(body.get("rescheduledLast7d").asLong()).isGreaterThanOrEqualTo(0);
		long weatherTotal = body.get("weatherObservationsTotal").asLong();
		long weatherCached = body.get("weatherObservationsCached").asLong();
		long weatherFromProviders = body.get("weatherByProvider").get("OPEN_METEO").asLong()
			+ body.get("weatherByProvider").get("OPENWEATHERMAP").asLong()
			+ body.get("weatherByProvider").get("VISUALCROSSING").asLong()
			+ body.get("weatherByProvider").get("LEGACY").asLong();
		assertThat(weatherTotal).isGreaterThanOrEqualTo(0);
		assertThat(weatherCached).isGreaterThanOrEqualTo(0);
		assertThat(weatherCached + weatherFromProviders).isEqualTo(weatherTotal);
		assertThat(body.get("notificationsTotal").asLong()).isGreaterThanOrEqualTo(0);
		assertThat(body.get("byStatus").get("PROPUESTA").asLong()).isGreaterThanOrEqualTo(1);
		assertThat(body.get("activitiesActiveToday").asLong()).isGreaterThanOrEqualTo(1);
		assertThat(body.get("rescheduledLast7d").asLong()).isGreaterThanOrEqualTo(1);
	}

	@Test
	void obtenerEstadisticas_coherenciaSeed() throws Exception {
		for (int i = 0; i < 4; i++) {
			persistUser("seed-user-" + UUID.randomUUID() + "@example.com", Role.USER);
		}
		Instant now = Instant.now();
		for (int i = 0; i < 8; i++) {
			persistActivity(ActivityStatus.PROPUESTA, now.plus(i + 1, ChronoUnit.DAYS), now);
		}

		MvcResult result = mockMvc.perform(get("/api/admin/statistics")
				.header("Authorization", "Bearer " + adminToken()))
			.andExpect(status().isOk())
			.andReturn();

		JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
		long activitiesTotal = body.get("activitiesTotal").asLong();
		long statusSum = body.get("byStatus").get("PROPUESTA").asLong()
			+ body.get("byStatus").get("CONFIRMADA").asLong()
			+ body.get("byStatus").get("REPROGRAMADA").asLong()
			+ body.get("byStatus").get("CANCELADA").asLong()
			+ body.get("byStatus").get("FINALIZADA").asLong();
		assertThat(body.get("usersTotal").asLong()).isGreaterThanOrEqualTo(4);
		assertThat(activitiesTotal).isGreaterThanOrEqualTo(8);
		assertThat(statusSum).isEqualTo(activitiesTotal);
		assertThat(body.get("weatherObservationsTotal").asLong()).isGreaterThanOrEqualTo(0);
		assertThat(body.get("weatherObservationsCached").asLong()).isGreaterThanOrEqualTo(0);
		assertThat(body.get("weatherByProvider").get("OPEN_METEO").asLong()).isGreaterThanOrEqualTo(0);
		assertThat(body.get("notificationsTotal").asLong()).isGreaterThanOrEqualTo(0);
	}

	@Test
	void podaObservacion_noBajaEstadistica() throws Exception {
		String activityId = "pruned-obs-" + UUID.randomUUID();
		persistObservation(activityId);
		String token = adminToken();
		long totalAntesDePoda = weatherTotal(token);

		mongoTemplate.remove(Query.query(Criteria.where("activityId").is(activityId)), "weatherObservations");

		assertThat(weatherObservationRepository.findByActivityId(activityId)).isEmpty();
		long totalDespuesDePoda = weatherTotal(token);
		assertThat(totalDespuesDePoda).isEqualTo(totalAntesDePoda);
		assertThat(totalDespuesDePoda).isGreaterThan(mongoTemplate.count(new Query(), "weatherObservations"));
	}

	@Test
	void obtenerEstadisticas_tokenAdminForged() throws Exception {
		User user = persistUser("forged-stats-" + UUID.randomUUID() + "@example.com", Role.USER);
		String forgedToken = jwt.tokenFor(user.getId(), Role.ADMIN);

		mockMvc.perform(get("/api/admin/statistics").header("Authorization", "Bearer " + forgedToken))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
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

	private User persistUser(String email, Role role) {
		User user = new User(email, email.substring(0, email.indexOf('@')), passwordHasher.hash("secret"));
		user.setRole(role);
		user.setCreatedAt(Instant.now());
		return userRepository.save(user);
	}

	private void persistActivity(ActivityStatus status, Instant scheduledAt, Instant updatedAt) {
		Activity activity = new Activity();
		activity.setTitle("Stats " + UUID.randomUUID());
		activity.setOrganizerId(UUID.randomUUID());
		activity.setStatus(status);
		activity.setScheduledAt(scheduledAt);
		activity.setUpdatedAt(updatedAt);
		activity.setCreatedAt(Instant.now());
		activityRepository.save(activity);
	}

	private void persistNotification() {
		Notification notification = new Notification();
		notification.setUserId(UUID.randomUUID());
		notification.setType(NotificationType.UNFAVORABLE_WEATHER);
		notification.setStatus(NotificationDeliveryStatus.SENT);
		notification.setCreatedAt(Instant.now());
		notificationRepository.save(notification);
	}

	private long weatherTotal(String token) throws Exception {
		MvcResult result = mockMvc.perform(get("/api/admin/statistics").header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString()).get("weatherObservationsTotal").asLong();
	}

	private void persistObservation() {
		persistObservation("stats-obs");
	}

	private void persistObservation(String activityId) {
		WeatherObservation observation = new WeatherObservation();
		observation.setActivityId(activityId);
		observation.setForecastFor(Instant.now());
		observation.setFetchedAt(Instant.now());
		observation.setRainProbability(BigDecimal.ONE);
		observation.setTemperature(BigDecimal.TEN);
		observation.setWindSpeed(BigDecimal.ONE);
		observation.setEvaluationResult(WeatherEvaluationResult.ACCEPTABLE);
		observation.setSource(WeatherSource.OPEN_METEO);
		weatherObservationRepository.save(observation);
	}
}
