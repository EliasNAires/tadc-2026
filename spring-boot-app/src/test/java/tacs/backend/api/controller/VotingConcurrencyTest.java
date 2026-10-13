package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.ObjectMapper;

import tacs.backend.application.service.VotingService;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.BusinessTime;
import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.Voting;
import tacs.backend.domain.model.VotingStatus;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.VotingRepository;
import tacs.backend.domain.port.WeatherProvider;
import tacs.backend.infrastructure.scheduler.WeatherMonitorJob;

@SpringBootTest
@AutoConfigureMockMvc
class VotingConcurrencyTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private MongoTemplate mongoTemplate;

	@Autowired
	private ActivityRepository activityRepository;

	@Autowired
	private VotingRepository votingRepository;

	@Autowired
	private VotingService votingService;

	@Autowired
	private WeatherMonitorJob weatherMonitorJob;

	@MockitoBean
	private WeatherProvider weatherProvider;

	@Test
	void votar_concurrenteMismoUsuario_unSoloVotoPersistido() throws Exception {
		UsuarioRegistrado organizador = registrarUsuario();
		Voting voting = abrirVotacion(organizador.token());
		UUID opcion = voting.getOptions().getFirst().getExternalId();

		int cantidadHilos = 10;
		List<Integer> codigosHttp = enParalelo(cantidadHilos, i -> mockMvc.perform(
				post("/api/votings/{id}/votes", voting.getExternalId())
					.header("Authorization", "Bearer " + organizador.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"optionExternalId\":\"" + opcion + "\"}"))
			.andReturn()
			.getResponse()
			.getStatus());

		// Uno crea el voto (201) y el resto lo actualiza (200); nunca 500 por la DuplicateKeyException del índice único
		assertThat(codigosHttp.stream().filter(s -> s == 201).count()).isEqualTo(1);
		assertThat(codigosHttp.stream().filter(s -> s == 200).count()).isEqualTo(cantidadHilos - 1);

		long votosDelUsuario = mongoTemplate.count(
			Query.query(Criteria.where("votingId").is(voting.getId()).and("userId").is(organizador.id())),
			"votes");
		assertThat(votosDelUsuario).isEqualTo(1);
	}

	@Test
	void agregarAlternativas_concurrente_sinAlternativasPerdidas() throws Exception {
		UsuarioRegistrado organizador = registrarUsuario();
		Voting voting = abrirVotacion(organizador.token());
		Activity activity = activityRepository.findById(voting.getActivityId()).orElseThrow();
		int opcionesIniciales = voting.getOptions().size();

		int cantidadHilos = 8;
		List<Instant> propuestas = new ArrayList<>();
		for (int i = 0; i < cantidadHilos; i++) {
			propuestas.add(LocalDateTime.of(
				activity.getScheduledAt().atZone(BusinessTime.ZONE).toLocalDate().plusDays(1),
				LocalTime.of(10 + i, 0)
			).atZone(BusinessTime.ZONE).toInstant());
		}

		List<Integer> codigosHttp = enParalelo(cantidadHilos, i -> mockMvc.perform(
				post("/api/activities/{id}/rescheduling-options", activity.getExternalId())
					.header("Authorization", "Bearer " + organizador.token())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"proposedAt\":\"" + propuestas.get(i) + "\"}"))
			.andReturn()
			.getResponse()
			.getStatus());

		// Cada alta es 201 o 409 CONCURRENT_MODIFICATION; ninguna respuesta 201 puede perderse por una escritura pisada
		assertThat(codigosHttp).allMatch(s -> s == 201 || s == 409);
		long altasExitosas = codigosHttp.stream().filter(s -> s == 201).count();
		assertThat(altasExitosas).isPositive();

		Voting enDb = votingRepository.findByExternalId(voting.getExternalId()).orElseThrow();
		assertThat(enDb.getOptions()).hasSize(opcionesIniciales + (int) altasExitosas);
		for (int i = 0; i < cantidadHilos; i++) {
			if (codigosHttp.get(i) == 201) {
				Instant propuesta = propuestas.get(i);
				assertThat(enDb.getOptions()).anyMatch(o -> propuesta.equals(o.getProposedAt()));
			}
		}
	}

	@Test
	void guardarVotacionDesactualizada_rechazaLaEscrituraPisada() throws Exception {
		UsuarioRegistrado organizador = registrarUsuario();
		Voting voting = abrirVotacion(organizador.token());

		// Dos lecturas de la misma versión: el alta manual y el cierre del job
		Voting paraAgregarOpcion = votingRepository.findByExternalId(voting.getExternalId()).orElseThrow();
		Voting paraCerrar = votingRepository.findByExternalId(voting.getExternalId()).orElseThrow();

		paraAgregarOpcion.setOptions(new ArrayList<>(paraAgregarOpcion.getOptions()));
		votingRepository.save(paraAgregarOpcion);

		paraCerrar.setStatus(VotingStatus.RESOLVED);
		assertThatThrownBy(() -> votingRepository.save(paraCerrar))
			.isInstanceOf(OptimisticLockingFailureException.class);

		assertThat(votingRepository.findByExternalId(voting.getExternalId()).orElseThrow().getStatus())
			.isEqualTo(VotingStatus.OPEN);
	}

	@FunctionalInterface
	private interface Peticion {
		int ejecutar(int indice) throws Exception;
	}

	private List<Integer> enParalelo(int cantidadHilos, Peticion peticion) throws Exception {
		CountDownLatch listosLatch = new CountDownLatch(cantidadHilos);
		CountDownLatch largadaLatch = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(cantidadHilos);
		List<Future<Integer>> resultados = new ArrayList<>();

		for (int i = 0; i < cantidadHilos; i++) {
			int indice = i;
			resultados.add(executor.submit(() -> {
				listosLatch.countDown();
				largadaLatch.await(5, TimeUnit.SECONDS);
				return peticion.ejecutar(indice);
			}));
		}

		listosLatch.await(5, TimeUnit.SECONDS);
		largadaLatch.countDown();

		List<Integer> codigosHttp = new ArrayList<>();
		for (Future<Integer> resultado : resultados) {
			codigosHttp.add(resultado.get(30, TimeUnit.SECONDS));
		}
		executor.shutdown();
		return codigosHttp;
	}

	private Voting abrirVotacion(String token) throws Exception {
		UUID activityId = crearActividad(token);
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

	private record UsuarioRegistrado(UUID id, String token) {}

	private UsuarioRegistrado registrarUsuario() throws Exception {
		String email = "votacion_" + UUID.randomUUID() + "@example.com";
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
		return new UsuarioRegistrado(
			UUID.fromString(json.get("user").get("id").asText()),
			json.get("token").asText()
		);
	}

	private UUID crearActividad(String token) throws Exception {
		// warningAnticipation PT48H y actividad en 24 h: queda dentro de la ventana del monitor
		Instant fechaProgramada = Instant.now().plus(24, ChronoUnit.HOURS);
		String body = """
			{
			  "title": "Votacion concurrente %s",
			  "description": "descripción",
			  "activityType": "AIRE_LIBRE",
			  "locationName": "Parque",
			  "latitude": -34.60,
			  "longitude": -58.38,
			  "scheduledAt": "%s",
			  "minParticipants": 1,
			  "maxParticipants": 10,
			  "warningAnticipation": "PT48H",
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
			""".formatted(UUID.randomUUID(), fechaProgramada);

		MvcResult result = mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andExpect(status().isCreated())
			.andReturn();
		return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("externalId").asText());
	}
}
