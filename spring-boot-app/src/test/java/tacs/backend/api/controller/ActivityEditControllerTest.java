package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.ObjectMapper;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.model.NotificationType;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.model.Voting;
import tacs.backend.domain.model.VotingStatus;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.NotificationRepository;
import tacs.backend.domain.port.PasswordHasher;
import tacs.backend.domain.port.UserRepository;
import tacs.backend.domain.port.VotingRepository;
import tacs.backend.support.TestJwtFactory;

@SpringBootTest
@AutoConfigureMockMvc
class ActivityEditControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private ActivityRepository activityRepository;

	@Autowired
	private VotingRepository votingRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordHasher passwordHasher;

	@Autowired
	private NotificationRepository notificationRepository;

	@Autowired
	private TestJwtFactory jwt;

	@Test
	void editarActividad_organizador() throws Exception {
		User organizer = persistUser(Role.USER);
		String organizerToken = tokenFor(organizer, Role.USER);
		Instant scheduledAt = futureSlot();
		UUID externalId = createActivity(organizerToken, "Original", scheduledAt, 1, 10);
		Activity before = activityRepository.findByExternalId(externalId).orElseThrow();
		assertThat(before.getStatus()).isEqualTo(ActivityStatus.CONFIRMADA);

		mockMvc.perform(put("/api/activities/{id}", externalId)
				.header("Authorization", "Bearer " + organizerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("Editado", scheduledAt, 1, 10, 1)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.externalId").value(externalId.toString()))
			.andExpect(jsonPath("$.title").value("Editado"))
			.andExpect(jsonPath("$.organizerId").value(organizer.getId().toString()))
			.andExpect(jsonPath("$.status").value("CONFIRMADA"))
			.andExpect(jsonPath("$.participantsCount").value(1));

		Activity after = activityRepository.findByExternalId(externalId).orElseThrow();
		assertThat(after.getTitle()).isEqualTo("Editado");
		assertThat(after.getOrganizerId()).isEqualTo(before.getOrganizerId());
		assertThat(after.getStatus()).isEqualTo(before.getStatus());
		assertThat(after.participantsCount()).isEqualTo(before.participantsCount());
		assertThat(after.getUpdatedAt()).isAfter(before.getUpdatedAt());
	}

	@Test
	void editarActividad_adminAjena() throws Exception {
		User organizer = persistUser(Role.USER);
		String organizerToken = tokenFor(organizer, Role.USER);
		User admin = persistUser(Role.ADMIN);
		Instant scheduledAt = futureSlot();
		UUID externalId = createActivity(organizerToken, "DeOtro", scheduledAt, 2, 10);
		assertThat(activityRepository.findByExternalId(externalId).orElseThrow().getStatus())
			.isEqualTo(ActivityStatus.PROPUESTA);

		mockMvc.perform(put("/api/activities/{id}", externalId)
				.header("Authorization", "Bearer " + tokenFor(admin, Role.ADMIN))
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("EditadoPorAdmin", scheduledAt, 2, 8, 3)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.title").value("EditadoPorAdmin"))
			.andExpect(jsonPath("$.maxParticipants").value(8))
			.andExpect(jsonPath("$.requiredQuorum").value(3))
			.andExpect(jsonPath("$.organizerId").value(organizer.getId().toString()));

		Activity after = activityRepository.findByExternalId(externalId).orElseThrow();
		assertThat(after.getTitle()).isEqualTo("EditadoPorAdmin");
		assertThat(after.getMaxParticipants()).isEqualTo(8);
		assertThat(after.getOrganizerId()).isEqualTo(organizer.getId());
	}

	@Test
	void editarActividad_notificaParticipantes() throws Exception {
		User organizer = persistUser(Role.USER);
		String organizerToken = tokenFor(organizer, Role.USER);
		User participant = persistUser(Role.USER);
		User admin = persistUser(Role.ADMIN);
		Instant scheduledAt = futureSlot();
		UUID externalId = createActivity(organizerToken, "ConAviso", scheduledAt, 2, 10);
		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + tokenFor(participant, Role.USER)))
			.andExpect(status().isCreated());

		mockMvc.perform(put("/api/activities/{id}", externalId)
				.header("Authorization", "Bearer " + organizerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("PrimerCambio", scheduledAt, 2, 10, 2)))
			.andExpect(status().isOk());
		mockMvc.perform(put("/api/activities/{id}", externalId)
				.header("Authorization", "Bearer " + tokenFor(admin, Role.ADMIN))
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("SegundoCambio", scheduledAt, 2, 10, 2)))
			.andExpect(status().isOk());

		assertThat(updatedNotifications(participant)).isEqualTo(2);
		assertThat(updatedNotifications(organizer)).isEqualTo(1);
		assertThat(updatedNotifications(admin)).isZero();
	}

	@Test
	void editarActividad_tokenAdminForged() throws Exception {
		User organizer = persistUser(Role.USER);
		User impostor = persistUser(Role.USER);
		Instant scheduledAt = futureSlot();
		UUID externalId = createActivity(tokenFor(organizer, Role.USER), "Forged", scheduledAt, 1, 10);

		mockMvc.perform(put("/api/activities/{id}", externalId)
				.header("Authorization", "Bearer " + tokenFor(impostor, Role.ADMIN))
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("Hackeado", scheduledAt, 1, 10, 1)))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ORGANIZER_REQUIRED"));

		assertThat(activityRepository.findByExternalId(externalId).orElseThrow().getTitle()).isEqualTo("Forged");
	}

	@Test
	void editarActividad_noAutorizado() throws Exception {
		User organizer = persistUser(Role.USER);
		User participant = persistUser(Role.USER);
		String participantToken = tokenFor(participant, Role.USER);
		Instant scheduledAt = futureSlot();
		UUID externalId = createActivity(tokenFor(organizer, Role.USER), "Ajena", scheduledAt, 2, 10);
		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + participantToken))
			.andExpect(status().isCreated());

		mockMvc.perform(put("/api/activities/{id}", externalId)
				.header("Authorization", "Bearer " + participantToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("NoDeberia", scheduledAt, 2, 10, 2)))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ORGANIZER_REQUIRED"))
			.andExpect(jsonPath("$.message").value("La operación solo puede realizarla el organizador de la actividad."));
	}

	@Test
	void editarActividad_sinJwt() throws Exception {
		mockMvc.perform(put("/api/activities/{id}", UUID.randomUUID())
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("SinJwt", futureSlot(), 1, 10, 1)))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	@Test
	void editarActividad_inexistente() throws Exception {
		User admin = persistUser(Role.ADMIN);

		mockMvc.perform(put("/api/activities/{id}", UUID.randomUUID())
				.header("Authorization", "Bearer " + tokenFor(admin, Role.ADMIN))
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("NoExiste", futureSlot(), 1, 10, 1)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("ACTIVITY_NOT_FOUND"));
	}

	@Test
	void editarActividad_cerrada() throws Exception {
		User organizer = persistUser(Role.USER);
		String organizerToken = tokenFor(organizer, Role.USER);
		Instant scheduledAt = futureSlot();
		UUID cancelledId = createActivity(organizerToken, "Cancelada", scheduledAt, 1, 10);
		mockMvc.perform(post("/api/activities/{id}/cancel", cancelledId)
				.header("Authorization", "Bearer " + organizerToken))
			.andExpect(status().isOk());

		mockMvc.perform(put("/api/activities/{id}", cancelledId)
				.header("Authorization", "Bearer " + organizerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("Reabierta", scheduledAt, 1, 10, 1)))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ACTIVITY_NOT_EDITABLE"))
			.andExpect(jsonPath("$.message").value("La actividad ya no se puede editar."));

		Instant otherSlot = scheduledAt.plus(1, ChronoUnit.DAYS);
		UUID finishedId = createActivity(organizerToken, "Finalizada", otherSlot, 1, 10);
		Activity finished = activityRepository.findByExternalId(finishedId).orElseThrow();
		finished.setStatus(ActivityStatus.FINALIZADA);
		activityRepository.save(finished);

		mockMvc.perform(put("/api/activities/{id}", finishedId)
				.header("Authorization", "Bearer " + organizerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("Reabierta", otherSlot, 1, 10, 1)))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ACTIVITY_NOT_EDITABLE"));
	}

	@Test
	void editarActividad_validacion() throws Exception {
		User organizer = persistUser(Role.USER);
		String organizerToken = tokenFor(organizer, Role.USER);
		Instant scheduledAt = futureSlot();
		UUID externalId = createActivity(organizerToken, "Validar", scheduledAt, 2, 10);
		String joinerToken = tokenFor(persistUser(Role.USER), Role.USER);
		String joinerToken2 = tokenFor(persistUser(Role.USER), Role.USER);
		mockMvc.perform(post("/api/activities/{id}/participants", externalId).header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isCreated());
		mockMvc.perform(post("/api/activities/{id}/participants", externalId).header("Authorization", "Bearer " + joinerToken2))
			.andExpect(status().isCreated());

		String[] invalidBodies = {
			body("MaxMenorMin", scheduledAt, 5, 4, 4),
			body("TipoInvalido", scheduledAt, 2, 10, 2).replace("\"AIRE_LIBRE\"", "\"NO_EXISTE\""),
			body("QuorumFuera", scheduledAt, 2, 10, 11),
			body("Pasado", Instant.now().minus(1, ChronoUnit.DAYS), 2, 10, 2),
			body("SinLat", scheduledAt, 2, 10, 2).replace("\"latitude\": -34.60,", ""),
			body("MaxBajoInscriptos", scheduledAt, 1, 2, 2)
		};

		for (String invalid : invalidBodies) {
			mockMvc.perform(put("/api/activities/{id}", externalId)
					.header("Authorization", "Bearer " + organizerToken)
					.contentType(MediaType.APPLICATION_JSON)
					.content(invalid))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		}

		assertThat(activityRepository.findByExternalId(externalId).orElseThrow().getTitle()).isEqualTo("Validar");
	}

	@Test
	void editarActividad_conflictoHorario() throws Exception {
		User organizer = persistUser(Role.USER);
		String organizerToken = tokenFor(organizer, Role.USER);

		Instant originalSlot = futureSlot();
		Instant busySlot = originalSlot.plus(2, ChronoUnit.DAYS);
		UUID externalId = createActivity(organizerToken, "AMover", originalSlot, 1, 10);
		createActivity(organizerToken, "Ocupada", busySlot, 1, 10);

		mockMvc.perform(put("/api/activities/{id}", externalId)
				.header("Authorization", "Bearer " + organizerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("Movida", busySlot, 1, 10, 1)))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("SCHEDULE_CONFLICT"));

		Activity unchanged = activityRepository.findByExternalId(externalId).orElseThrow();
		assertThat(unchanged.getTitle()).isEqualTo("AMover");
		assertThat(unchanged.getScheduledAt()).isEqualTo(originalSlot);
	}

	@Test
	void editarActividad_conflictoDeParticipanteNoBloquea() throws Exception {
		User organizer = persistUser(Role.USER);
		String organizerToken = tokenFor(organizer, Role.USER);
		User otherOrganizer = persistUser(Role.USER);
		String participantToken = tokenFor(persistUser(Role.USER), Role.USER);

		Instant originalSlot = futureSlot();
		Instant busySlot = originalSlot.plus(2, ChronoUnit.DAYS);
		UUID externalId = createActivity(organizerToken, "AMover", originalSlot, 2, 10);
		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + participantToken))
			.andExpect(status().isCreated());

		UUID otherId = createActivity(tokenFor(otherOrganizer, Role.USER), "Ocupada", busySlot, 2, 10);
		mockMvc.perform(post("/api/activities/{id}/participants", otherId)
				.header("Authorization", "Bearer " + participantToken))
			.andExpect(status().isCreated());

		mockMvc.perform(put("/api/activities/{id}", externalId)
				.header("Authorization", "Bearer " + organizerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("Movida", busySlot, 2, 10, 2)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.scheduledAt").value(busySlot.toString()));
	}

	@Test
	void editarActividad_votacionAbierta() throws Exception {
		User organizer = persistUser(Role.USER);
		String organizerToken = tokenFor(organizer, Role.USER);
		Instant scheduledAt = futureSlot();
		UUID externalId = createActivity(organizerToken, "EnVotacion", scheduledAt, 1, 10);

		Activity activity = activityRepository.findByExternalId(externalId).orElseThrow();
		Voting voting = new Voting();
		voting.setActivityId(activity.getId());
		voting.setStatus(VotingStatus.OPEN);
		voting.setOpenedAt(Instant.now());
		voting.setClosesAt(scheduledAt.minus(12, ChronoUnit.HOURS));
		voting.setRequiredQuorum(1);
		votingRepository.save(voting);

		mockMvc.perform(put("/api/activities/{id}", externalId)
				.header("Authorization", "Bearer " + organizerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("SoloTitulo", scheduledAt, 1, 10, 1)))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("VOTING_IN_PROGRESS"))
			.andExpect(jsonPath("$.message").value("No se permiten cambios en la actividad mientras hay una votación en curso."));

		Activity unchanged = activityRepository.findByExternalId(externalId).orElseThrow();
		assertThat(unchanged.getTitle()).isEqualTo("EnVotacion");
		assertThat(unchanged.getUpdatedAt()).isEqualTo(activity.getUpdatedAt());
	}

	private Instant futureSlot() {
		long offsetMinutes = Math.floorMod(UUID.randomUUID().getMostSignificantBits(), 60L * 24 * 30);
		return Instant.now()
			.plus(10, ChronoUnit.DAYS)
			.plus(offsetMinutes, ChronoUnit.MINUTES)
			.truncatedTo(ChronoUnit.SECONDS);
	}

	private UUID createActivity(String token, String title, Instant scheduledAt, int min, int max) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body(title, scheduledAt, min, max, min)))
			.andExpect(status().isCreated())
			.andReturn();
		return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("externalId").asText());
	}

	private String body(String title, Instant scheduledAt, int min, int max, int quorum) {
		return """
			{
			  "title": "%s",
			  "description": "desc",
			  "activityType": "AIRE_LIBRE",
			  "locationName": "Parque",
			  "latitude": -34.60,
			  "longitude": -58.38,
			  "scheduledAt": "%s",
			  "minParticipants": %d,
			  "maxParticipants": %d,
			  "warningAnticipation": "PT24H",
			  "joinClosesHoursBefore": 12,
			  "leaveClosesHoursBefore": 6,
			  "votingClosesHoursBefore": 6,
			  "requiredQuorum": %d,
			  "maxRainProbability": 40,
			  "minTemperature": 10,
			  "maxTemperature": 35,
			  "maxWindSpeed": 40,
			  "maxDaysAfter": 7,
			  "allowedFrom": "00:00:00",
			  "allowedTo": "00:00:01"
			}
			""".formatted(title, scheduledAt.toString(), min, max, quorum);
	}

	private User persistUser(Role role) {
		String email = "edit-" + UUID.randomUUID() + "@example.com";
		User user = new User(email, email.substring(0, email.indexOf('@')), passwordHasher.hash("secret"));
		user.setRole(role);
		user.setCreatedAt(Instant.now());
		return userRepository.save(user);
	}

	private long updatedNotifications(User user) {
		return notificationRepository.findByUserIdAndRead(user.getId(), false).stream()
			.filter(notification -> notification.getType() == NotificationType.UPDATED)
			.count();
	}

	private String tokenFor(User user, Role claimedRole) {
		return jwt.tokenFor(user.getId(), claimedRole);
	}
}
