package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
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

import tacs.backend.application.service.NotificationService;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.Notification;
import tacs.backend.domain.model.NotificationDeliveryStatus;
import tacs.backend.domain.model.NotificationType;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.NotificationRepository;
import tacs.backend.infrastructure.security.JwtTokenProvider;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationControllerTest {

	private static final AtomicInteger USER_SEQ = new AtomicInteger(1);

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private NotificationRepository notificationRepository;

	@Autowired
	private ActivityRepository activityRepository;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	@Test
	void listarNoLeidas() throws Exception {
		String token = register();
		UUID activityExternalId = createActivity(token, "NotifList", Instant.now().plus(5, ChronoUnit.DAYS));
		Activity activity = activityRepository.findByExternalId(activityExternalId).orElseThrow();
		UUID userId = userIdFromToken(token);

		Notification unread = saveNotification(userId, activity.getId(), NotificationType.STARTING_SOON, false);
		saveNotification(userId, activity.getId(), NotificationType.MAINTAINED, true);

		MvcResult result = mockMvc.perform(get("/api/users/me/notifications")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items").isArray())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.items[0].externalId").value(unread.getExternalId().toString()))
			.andExpect(jsonPath("$.items[0].type").value("STARTING_SOON"))
			.andExpect(jsonPath("$.items[0].read").value(false))
			.andExpect(jsonPath("$.items[0].title").value("Actividad por empezar"))
			.andExpect(jsonPath("$.items[0].activityTitle").value("NotifList"))
			.andExpect(jsonPath("$.items[0].cta").value("VIEW_ACTIVITY"))
			.andExpect(jsonPath("$.items[0].activityExternalId").value(activityExternalId.toString()))
			.andReturn();

		JsonNode item = objectMapper.readTree(result.getResponse().getContentAsString()).get("items").get(0);
		assertThat(item.get("createdAt").asText()).isNotBlank();
		assertThat(item.has("votingExternalId")).isTrue();
	}

	@Test
	void contarNoLeidas() throws Exception {
		String token = register();
		UUID activityExternalId = createActivity(token, "NotifCount", Instant.now().plus(5, ChronoUnit.DAYS));
		Activity activity = activityRepository.findByExternalId(activityExternalId).orElseThrow();
		UUID userId = userIdFromToken(token);

		Notification unread1 = saveNotification(userId, activity.getId(), NotificationType.STARTING_SOON, false);
		saveNotification(userId, activity.getId(), NotificationType.RESCHEDULED, false);
		saveNotification(userId, activity.getId(), NotificationType.MAINTAINED, true);

		mockMvc.perform(get("/api/users/me/notifications/unread-count")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.unreadCount").value(2));

		mockMvc.perform(patch("/api/users/me/notifications/{externalId}/read", unread1.getExternalId())
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/users/me/notifications/unread-count")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.unreadCount").value(1));

		mockMvc.perform(get("/api/users/me/notifications/unread-count"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void marcarLeida() throws Exception {
		String token = register();
		UUID activityExternalId = createActivity(token, "NotifRead", Instant.now().plus(5, ChronoUnit.DAYS));
		Activity activity = activityRepository.findByExternalId(activityExternalId).orElseThrow();
		UUID userId = userIdFromToken(token);
		Notification notification = saveNotification(userId, activity.getId(), NotificationType.RESCHEDULED, false);

		mockMvc.perform(patch("/api/users/me/notifications/{externalId}/read", notification.getExternalId())
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.externalId").value(notification.getExternalId().toString()))
			.andExpect(jsonPath("$.read").value(true));

		assertThat(notificationRepository.findByExternalId(notification.getExternalId()).orElseThrow().isRead())
			.isTrue();
	}

	@Test
	void listarLeidas() throws Exception {
		String token = register();
		UUID activityExternalId = createActivity(token, "NotifListRead", Instant.now().plus(5, ChronoUnit.DAYS));
		Activity activity = activityRepository.findByExternalId(activityExternalId).orElseThrow();
		UUID userId = userIdFromToken(token);

		saveNotification(userId, activity.getId(), NotificationType.STARTING_SOON, false);
		Notification readNotif = saveNotification(userId, activity.getId(), NotificationType.MAINTAINED, true);

		mockMvc.perform(get("/api/users/me/notifications?read=true")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items").isArray())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.items[0].externalId").value(readNotif.getExternalId().toString()))
			.andExpect(jsonPath("$.items[0].read").value(true));
	}

	@Test
	void marcarLeidasBulk() throws Exception {
		String token = register();
		UUID activityExternalId = createActivity(token, "NotifBulk", Instant.now().plus(5, ChronoUnit.DAYS));
		Activity activity = activityRepository.findByExternalId(activityExternalId).orElseThrow();
		UUID userId = userIdFromToken(token);

		Notification n1 = saveNotification(userId, activity.getId(), NotificationType.STARTING_SOON, false);
		Notification n2 = saveNotification(userId, activity.getId(), NotificationType.RESCHEDULED, false);

		mockMvc.perform(post("/api/users/me/notifications/read")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "externalIds": ["%s", "%s"]
					}
					""".formatted(n1.getExternalId(), n2.getExternalId())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.updated").value(2));

		assertThat(notificationRepository.findByExternalId(n1.getExternalId()).orElseThrow().isRead()).isTrue();
		assertThat(notificationRepository.findByExternalId(n2.getExternalId()).orElseThrow().isRead()).isTrue();
	}

	@Test
	void cancelActivity_emiteCanceladas() throws Exception {
		String token = register();
		UUID activityExternalId = createActivity(token, "NotifCancel", Instant.now().plus(5, ChronoUnit.DAYS));
		Activity activity = activityRepository.findByExternalId(activityExternalId).orElseThrow();
		UUID userId = userIdFromToken(token);

		mockMvc.perform(post("/api/activities/{id}/cancel", activityExternalId)
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk());

		List<Notification> notifications = notificationRepository.findByUserId(userId);
		assertThat(notifications).isNotEmpty();
		assertThat(notifications).anySatisfy(n -> {
			assertThat(n.getType()).isEqualTo(NotificationType.CANCELLED);
			assertThat(n.getActivityId()).isEqualTo(activity.getId());
			assertThat(n.getStatus()).isEqualTo(NotificationDeliveryStatus.SENT);
		});

		mockMvc.perform(get("/api/users/me/notifications")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[0].type").value("CANCELLED"))
			.andExpect(jsonPath("$.items[0].cta").value((Object) null))
			.andExpect(jsonPath("$.items[0].title").value("Actividad cancelada"));
	}

	@Test
	void emitToParticipants_esIdempotente() throws Exception {
		String token = register();
		UUID activityExternalId = createActivity(token, "NotifIdem", Instant.now().plus(5, ChronoUnit.DAYS));
		Activity activity = activityRepository.findByExternalId(activityExternalId).orElseThrow();

		notificationService.emitToParticipants(activity, NotificationType.UNFAVORABLE_WEATHER, null);
		notificationService.emitToParticipants(activity, NotificationType.UNFAVORABLE_WEATHER, null);

		UUID userId = userIdFromToken(token);
		long count = notificationRepository.findByUserId(userId).stream()
			.filter(n -> n.getType() == NotificationType.UNFAVORABLE_WEATHER)
			.count();
		assertThat(count).isEqualTo(1);
	}

	private Notification saveNotification(
		UUID userId,
		String activityId,
		NotificationType type,
		boolean read
	) {
		Notification notification = new Notification();
		notification.setUserId(userId);
		notification.setActivityId(activityId);
		notification.setType(type);
		notification.setStatus(NotificationDeliveryStatus.SENT);
		notification.setRead(read);
		notification.setCreatedAt(Instant.now());
		notification.setSentAt(Instant.now());
		return notificationRepository.save(notification);
	}

	private UUID userIdFromToken(String token) {
		return jwtTokenProvider.parse(token).userId();
	}

	private String register() throws Exception {
		String uniqueId = UUID.randomUUID().toString().substring(0, 8);
		MvcResult result = mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "notif_%s@example.com",
					  "password": "secret"
					}
					""".formatted(uniqueId)))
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
