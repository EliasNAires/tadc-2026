package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.ObjectMapper;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityParticipant;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.WeatherProvider;

@SpringBootTest
@AutoConfigureMockMvc
class ActivityConcurrencyTest {

	private static final AtomicInteger USER_SEQ = new AtomicInteger(10000);

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private ActivityRepository activityRepository;

	@MockitoBean
	private WeatherProvider weatherProvider;

	@Test
	void sumarseActividad_concurrencia_respetaCupoMaximo() throws Exception {
		// Actividad con maxParticipants = 2 (el organizador ocupa 1 lugar -> queda 1 solo cupo disponible)
		String tokenOrganizador = registrarUsuario().token();
		UUID activityId = crearActividad(tokenOrganizador, "Concurrencia Cupo Máximo", 1, 2);

		int cantidadHilos = 10;
		String[] tokensUsuarios = new String[cantidadHilos];
		for (int i = 0; i < cantidadHilos; i++) {
			tokensUsuarios[i] = registrarUsuario().token();
		}

		CountDownLatch listosLatch = new CountDownLatch(cantidadHilos);
		CountDownLatch largadaLatch = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(cantidadHilos);
		List<Future<Integer>> resultados = new ArrayList<>();

		for (int i = 0; i < cantidadHilos; i++) {
			String token = tokensUsuarios[i];
			resultados.add(executor.submit(() -> {
				listosLatch.countDown();
				largadaLatch.await(5, TimeUnit.SECONDS);
				MvcResult respuesta = mockMvc.perform(
					post("/api/activities/{id}/participants", activityId)
						.header("Authorization", "Bearer " + token)
				).andReturn();
				return respuesta.getResponse().getStatus();
			}));
		}

		listosLatch.await(5, TimeUnit.SECONDS);
		largadaLatch.countDown();

		List<Integer> codigosHttp = new ArrayList<>();
		for (Future<Integer> resultado : resultados) {
			codigosHttp.add(resultado.get(10, TimeUnit.SECONDS));
		}
		executor.shutdown();

		long peticionesExitosas = codigosHttp.stream().filter(s -> s == 201).count();
		long peticionesRechazadas = codigosHttp.stream().filter(s -> s == 409).count();

		// Exactamente 1 petición debe haber tenido éxito (el único cupo restante)
		assertThat(peticionesExitosas).isEqualTo(1);
		assertThat(peticionesRechazadas).isEqualTo(cantidadHilos - 1);

		// En la base de datos debe haber exactamente 2 participantes (organizador + 1)
		Activity actividadEnDb = activityRepository.findByExternalId(activityId).orElseThrow();
		assertThat(actividadEnDb.participantsCount()).isEqualTo(2);
	}

	@Test
	void sumarseYBajarse_concurrencia_sinActualizacionesPerdidas() throws Exception {
		// Actividad con cupo amplio
		String tokenOrganizador = registrarUsuario().token();
		UUID activityId = crearActividad(tokenOrganizador, "Join y Leave Concurrente", 1, 10);

		// Usuario 1 se une previamente
		UsuarioRegistrado usuario1 = registrarUsuario();
		mockMvc.perform(
			post("/api/activities/{id}/participants", activityId)
				.header("Authorization", "Bearer " + usuario1.token())
		).andExpect(status().isCreated());

		// Usuario 2 preparado para sumarse concurrentemente
		UsuarioRegistrado usuario2 = registrarUsuario();

		CountDownLatch listosLatch = new CountDownLatch(2);
		CountDownLatch largadaLatch = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(2);

		// Hilo 1: Usuario 1 se da de baja (leave)
		Future<Integer> futuroLeave = executor.submit(() -> {
			listosLatch.countDown();
			largadaLatch.await(5, TimeUnit.SECONDS);
			MvcResult res = mockMvc.perform(
				delete("/api/activities/{id}/participants/me", activityId)
					.header("Authorization", "Bearer " + usuario1.token())
			).andReturn();
			return res.getResponse().getStatus();
		});

		// Hilo 2: Usuario 2 se suma (join)
		Future<Integer> futuroJoin = executor.submit(() -> {
			listosLatch.countDown();
			largadaLatch.await(5, TimeUnit.SECONDS);
			MvcResult res = mockMvc.perform(
				post("/api/activities/{id}/participants", activityId)
					.header("Authorization", "Bearer " + usuario2.token())
			).andReturn();
			return res.getResponse().getStatus();
		});

		listosLatch.await(5, TimeUnit.SECONDS);
		largadaLatch.countDown();

		int codigoLeave = futuroLeave.get(10, TimeUnit.SECONDS);
		int codigoJoin = futuroJoin.get(10, TimeUnit.SECONDS);
		executor.shutdown();

		// Leave retorna 204 No Content o 200 OK, Join retorna 201 Created
		assertThat(codigoLeave).isIn(200, 204);
		assertThat(codigoJoin).isEqualTo(201);

		// Verificar consistencia final en base de datos:
		// Organizador presente, Usuario 2 presente, Usuario 1 ausente
		Activity actividadEnDb = activityRepository.findByExternalId(activityId).orElseThrow();
		assertThat(actividadEnDb.participantsCount()).isEqualTo(2);

		List<UUID> idsParticipantes = actividadEnDb.getParticipants().stream()
			.map(ActivityParticipant::getUserId)
			.toList();

		assertThat(idsParticipantes).contains(actividadEnDb.getOrganizerId());
		assertThat(idsParticipantes).contains(usuario2.id());
		assertThat(idsParticipantes).doesNotContain(usuario1.id());
	}

	private record UsuarioRegistrado(UUID id, String token) {}

	private UsuarioRegistrado registrarUsuario() throws Exception {
		String email = "concurrencia_" + UUID.randomUUID() + "@example.com";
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
		var json = objectMapper.readTree(result.getResponse().getContentAsString());
		String token = json.get("token").asText();
		UUID id = UUID.fromString(json.get("user").get("id").asText());
		return new UsuarioRegistrado(id, token);
	}

	private UUID crearActividad(String token, String titulo, int minParticipantes, int maxParticipantes) throws Exception {
		Instant fechaProgramada = Instant.now().plus(5, ChronoUnit.DAYS);
		String body = """
			{
			  "title": "%s",
			  "description": "descripción",
			  "activityType": "AIRE_LIBRE",
			  "locationName": "Parque Centenario",
			  "latitude": -34.60,
			  "longitude": -58.38,
			  "scheduledAt": "%s",
			  "minParticipants": %d,
			  "maxParticipants": %d,
			  "warningAnticipation": "PT24H",
			  "joinClosesHoursBefore": 1,
			  "leaveClosesHoursBefore": 1,
			  "votingClosesHoursBefore": 1,
			  "requiredQuorum": %d,
			  "maxRainProbability": 40,
			  "minTemperature": 10,
			  "maxTemperature": 35,
			  "maxWindSpeed": 40,
			  "maxDaysAfter": 7,
			  "allowedFrom": "10:00:00",
			  "allowedTo": "18:00:00"
			}
			""".formatted(
				titulo,
				fechaProgramada.toString(),
				minParticipantes,
				maxParticipantes,
				minParticipantes
			);

		MvcResult result = mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andExpect(status().isCreated())
			.andReturn();

		return UUID.fromString(
			objectMapper.readTree(result.getResponse().getContentAsString()).get("externalId").asText()
		);
	}
}
