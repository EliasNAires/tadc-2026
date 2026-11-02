package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.WeatherObservation;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.Voting;
import tacs.backend.domain.model.VotingStatus;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.VotingRepository;
import tacs.backend.domain.port.WeatherObservationRepository;
import tacs.backend.domain.port.WeatherProvider;
import tacs.backend.infrastructure.weather.LegacyWeatherHttpStub;
import tacs.backend.infrastructure.weather.WeatherProviderException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc
class ActivityFeaturesControllerTest {

	private static final AtomicInteger USER_SEQ = new AtomicInteger(1);
	private static final LegacyWeatherHttpStub LEGACY = LegacyWeatherHttpStub.start();
	private static final String LEGACY_OK = """
		{"id":"other-id","status":"OK","result":{"temperature_c":22,"precipitation_probability_pct":10,"wind_kph":8,"condition":"clear","feels_like_c":21,"humidity_pct":40,"precipitation_mm":0,"wind_direction":"N"}}
		""";

	@DynamicPropertySource
	static void legacyWeather(DynamicPropertyRegistry registry) {
		registry.add("plancast.weather.legacy.base-url", LEGACY::baseUrl);
		registry.add("plancast.weather.legacy.token", () -> "test-token");
	}

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private VotingRepository votingRepository;

	@Autowired
	private ActivityRepository activityRepository;

	@Autowired
	private WeatherObservationRepository weatherObservationRepository;

	@MockitoBean
	private WeatherProvider weatherProvider;

	@BeforeEach
	void resetLegacy() {
		LEGACY.reset();
	}

	@Test
	void buscarActividades_happy() throws Exception {
		String token = register();
		createActivity(token, "Picnic", "AIRE_LIBRE", "Parque Centenario", Instant.now().plus(5, ChronoUnit.DAYS));
		UUID cancelledId = createActivity(token, "Cancelada", "AIRE_LIBRE", "Otro Lugar", Instant.now().plus(6, ChronoUnit.DAYS));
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
		// TECHADA/MIXTA reservados para este test: el resto del suite usa AIRE_LIBRE por default,
		// así que no hace falta un tipo "único" (imposible ahora que activityType es catálogo cerrado, ADR-036).
		createActivity(token, "Futbol_" + USER_SEQ.get(), "TECHADA", "Cancha", Instant.now().plus(4, ChronoUnit.DAYS));
		createActivity(token, "Asado_" + USER_SEQ.get(), "MIXTA", "Quincho", Instant.now().plus(5, ChronoUnit.DAYS));

		MvcResult result = mockMvc.perform(get("/api/activities")
				.param("type", "TECHADA")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andReturn();

		JsonNode items = objectMapper.readTree(result.getResponse().getContentAsString()).get("items");
		assertThat(items).allSatisfy(item -> assertThat(item.get("title").asText()).doesNotContain("Asado_"));
	}

	@Test
	void buscarActividades_vacio() throws Exception {
		String token = register();
		mockMvc.perform(get("/api/activities")
				.param("type", "NO_EXISTE")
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
	void buscarActividades_filtroLocation() throws Exception {
		String token = register();
		String uniqueLocation = "ParqueUnico_" + USER_SEQ.get();
		createActivity(token, "ConLugar", "AIRE_LIBRE", uniqueLocation.toUpperCase(), Instant.now().plus(4, ChronoUnit.DAYS));
		createActivity(token, "SinLugar", "AIRE_LIBRE", "OtroSitio_" + USER_SEQ.get(), Instant.now().plus(5, ChronoUnit.DAYS));

		// coincidencia parcial y case-insensitive: se busca en minúsculas, la actividad se creó en mayúsculas
		mockMvc.perform(get("/api/activities")
				.param("location", uniqueLocation.toLowerCase())
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.items[0].title").value("ConLugar"));
	}

	@Test
	void buscarActividades_filtroDate() throws Exception {
		String token = register();
		// Fecha bien futura y específica del test: alcanza para aislar sin necesitar un type único
		// (imposible ahora que activityType es catálogo cerrado, ADR-036).
		Instant targetDay = Instant.parse("2027-03-10T15:00:00Z");
		Instant otherDay = Instant.parse("2027-03-11T15:00:00Z");
		createActivity(token, "DiaBuscado", "AIRE_LIBRE", "Lugar", targetDay);
		createActivity(token, "OtroDia", "AIRE_LIBRE", "Lugar", otherDay);

		mockMvc.perform(get("/api/activities")
				.param("date", "2027-03-10")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.items[0].title").value("DiaBuscado"));
	}

	@Test
	void buscarActividades_fechaLocal() throws Exception {
		String token = register();
		String uniqueLocation = "FechaLocal_" + USER_SEQ.get();
		// 22:00 del 14/11/2027 en Buenos Aires = 01:00Z del 15/11 (ADR-047)
		createActivity(token, "Nocturna", "AIRE_LIBRE", uniqueLocation, Instant.parse("2027-11-15T01:00:00Z"));
		// 23:00 del 13/11 en Buenos Aires = 02:00Z del 14/11
		createActivity(token, "DiaAnterior", "AIRE_LIBRE", uniqueLocation, Instant.parse("2027-11-14T02:00:00Z"));

		mockMvc.perform(get("/api/activities")
				.param("date", "2027-11-14")
				.param("location", uniqueLocation)
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.items[0].title").value("Nocturna"))
			.andExpect(jsonPath("$.items[0].scheduledAt").value("2027-11-15T01:00:00Z"));
	}

	@Test
	void buscarActividades_paginacion() throws Exception {
		String token = register();
		// Aislar por location único: type ya no puede ser único (catálogo cerrado, ADR-036).
		String uniqueLocation = "PagLugar_" + USER_SEQ.get();
		for (int i = 0; i < 5; i++) {
			createActivity(token, "Pag" + i, "AIRE_LIBRE", uniqueLocation, Instant.now().plus(10 + i, ChronoUnit.DAYS));
		}

		mockMvc.perform(get("/api/activities")
				.param("location", uniqueLocation)
				.param("page", "0")
				.param("size", "2")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(2))
			.andExpect(jsonPath("$.page").value(0))
			.andExpect(jsonPath("$.size").value(2))
			.andExpect(jsonPath("$.total").value(5))
			.andExpect(jsonPath("$.items[0].title").value("Pag0"))
			.andExpect(jsonPath("$.items[1].title").value("Pag1"));

		mockMvc.perform(get("/api/activities")
				.param("location", uniqueLocation)
				.param("page", "2")
				.param("size", "2")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.page").value(2))
			.andExpect(jsonPath("$.total").value(5))
			.andExpect(jsonPath("$.items[0].title").value("Pag4"));
	}

	@Test
	void buscarActividades_queryInvalida() throws Exception {
		String token = register();

		mockMvc.perform(get("/api/activities")
				.param("page", "-1")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));

		mockMvc.perform(get("/api/activities")
				.param("size", "0")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));
	}

	@Test
	void crearActividad_tipoInvalido() throws Exception {
		String token = register();
		String body = """
			{
			  "title": "Invalido",
			  "description": "desc",
			  "activityType": "NO_EXISTE",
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
			""".formatted(Instant.now().plus(7, ChronoUnit.DAYS).toString());

		mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void crearActividad_quorumFueraDeRango() throws Exception {
		String token = register();
		String body = """
			{
			  "title": "QuorumInvalido",
			  "description": "desc",
			  "activityType": "AIRE_LIBRE",
			  "locationName": "Parque",
			  "latitude": -34.60,
			  "longitude": -58.38,
			  "scheduledAt": "%s",
			  "minParticipants": 3,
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
			""".formatted(Instant.now().plus(7, ChronoUnit.DAYS).toString());

		mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void previewJoin_publico() throws Exception {
		String token = register();
		UUID externalId = createActivity(token, "JoinPreview", "AIRE_LIBRE", "Plaza", Instant.now().plus(3, ChronoUnit.DAYS));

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
		UUID externalId = createActivity(organizerToken, "JoinHappy", "AIRE_LIBRE", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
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
		UUID externalId = createActivity(organizerToken, "MinQuorum", "AIRE_LIBRE", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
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
		UUID externalId = createActivity(organizerToken, "Full", "AIRE_LIBRE", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 1, 1);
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
		UUID externalId = createActivity(organizerToken, "Dup", "AIRE_LIBRE", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);

		mockMvc.perform(post("/api/activities/{id}/participants", externalId)
				.header("Authorization", "Bearer " + organizerToken))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ALREADY_PARTICIPATING"));
	}

	@Test
	void bajarseDeActividad_happy() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivity(organizerToken, "LeaveHappy", "AIRE_LIBRE", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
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
		UUID externalId = createActivity(organizerToken, "UnderMin", "AIRE_LIBRE", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 3, 10);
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
		UUID externalId = createActivity(token, "WeatherOk", "AIRE_LIBRE", "Parque", Instant.now().plus(2, ChronoUnit.DAYS));
		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenReturn(new Forecast(
				Instant.now().plus(2, ChronoUnit.DAYS),
				BigDecimal.valueOf(10),
				BigDecimal.valueOf(22),
				BigDecimal.valueOf(5),
				WeatherSource.OPEN_METEO
			));

		mockMvc.perform(get("/api/activities/{id}/weather", externalId)
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.activityExternalId").value(externalId.toString()))
			.andExpect(jsonPath("$.evaluation").value("ACCEPTABLE"))
			.andExpect(jsonPath("$.rainProbability").value(10))
			.andExpect(jsonPath("$.provider").doesNotExist());
		assertThat(LEGACY.calls()).isZero();
	}

	@Test
	void consultarPronostico_legacy() throws Exception {
		String token = register();
		UUID externalId = createActivity(token, "WeatherLegacy", "AIRE_LIBRE", "Parque", Instant.now().plus(2, ChronoUnit.DAYS));
		chooseLegacy(token);
		LEGACY.respond(200, LEGACY_OK);

		mockMvc.perform(get("/api/activities/{id}/weather", externalId)
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.evaluation").value("ACCEPTABLE"))
			.andExpect(jsonPath("$.rainProbability").value(10))
			.andExpect(jsonPath("$.temperature").value(22))
			.andExpect(jsonPath("$.windSpeed").value(8))
			.andExpect(jsonPath("$.condition").doesNotExist())
			.andExpect(jsonPath("$.feels_like_c").doesNotExist())
			.andExpect(jsonPath("$.humidity_pct").doesNotExist())
			.andExpect(jsonPath("$.precipitation_mm").doesNotExist())
			.andExpect(jsonPath("$.wind_direction").doesNotExist())
			.andExpect(jsonPath("$.provider").doesNotExist());

		verify(weatherProvider, never()).getForecast(any(Location.class), any(Instant.class));
		assertThat(LEGACY.calls()).isEqualTo(1);
		Activity activity = activityRepository.findByExternalId(externalId).orElseThrow();
		assertThat(weatherObservationRepository.findByActivityId(activity.getId()))
			.singleElement()
			.extracting(WeatherObservation::getSource)
			.isEqualTo(WeatherSource.LEGACY);
	}

	@Test
	void consultarPronostico_legacyCaido_usaLaCadenaActual() throws Exception {
		String token = register();
		UUID externalId = createActivity(token, "WeatherLegacyDown", "AIRE_LIBRE", "Parque", Instant.now().plus(3, ChronoUnit.DAYS));
		chooseLegacy(token);
		LEGACY.respond(500, "nope");
		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenReturn(new Forecast(
				Instant.now().plus(2, ChronoUnit.DAYS),
				BigDecimal.valueOf(10),
				BigDecimal.valueOf(22),
				BigDecimal.valueOf(5),
				WeatherSource.OPEN_METEO
			));

		mockMvc.perform(get("/api/activities/{id}/weather", externalId)
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.evaluation").value("ACCEPTABLE"))
			.andExpect(jsonPath("$.rainProbability").value(10));

		assertThat(LEGACY.calls()).isEqualTo(1);
		Activity activity = activityRepository.findByExternalId(externalId).orElseThrow();
		assertThat(weatherObservationRepository.findByActivityId(activity.getId()))
			.singleElement()
			.extracting(WeatherObservation::getSource)
			.isEqualTo(WeatherSource.OPEN_METEO);
	}

	@Test
	void consultarPronostico_legacyStatusNoOk_sinCadenaActual() throws Exception {
		String token = register();
		UUID externalId = createActivity(token, "WeatherLegacyError", "AIRE_LIBRE", "Parque", Instant.now().plus(4, ChronoUnit.DAYS));
		chooseLegacy(token);
		LEGACY.respond(200, """
			{"id":"req-1","status":"ERROR","error":{"code":"INVALID_PARAMS","message":"params.timestamp must be RFC 3339, like 2026-09-29T15:00:00Z"}}
			""");
		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenThrow(new WeatherProviderException("current down"));

		mockMvc.perform(get("/api/activities/{id}/weather", externalId)
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.evaluation").value("UNAVAILABLE"));

		Activity activity = activityRepository.findByExternalId(externalId).orElseThrow();
		assertThat(weatherObservationRepository.findByActivityId(activity.getId())).isEmpty();
	}

	@Test
	void consultarPronostico_unavailable() throws Exception {
		String token = register();
		UUID externalId = createActivity(token, "WeatherDown", "AIRE_LIBRE", "Parque", Instant.now().plus(2, ChronoUnit.DAYS));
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
		UUID externalId = createActivity(token, "FarFuture", "AIRE_LIBRE", "Parque", Instant.now().plus(20, ChronoUnit.DAYS));

		mockMvc.perform(get("/api/activities/{id}/weather", externalId)
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.evaluation").value("UNAVAILABLE"));
	}

	@Test
	void crearActividad_conflictoHorarioMismoDia() throws Exception {
		String token = register();
		Instant baseDate = Instant.now().plus(5, ChronoUnit.DAYS);
		
		// Crear primera actividad de 10:00 a 14:00
		String body1 = """
			{
			  "title": "Actividad Mañana",
			  "description": "Primera actividad",
			  "activityType": "AIRE_LIBRE",
			  "locationName": "Parque A",
			  "latitude": -34.60,
			  "longitude": -58.38,
			  "scheduledAt": "%s",
			  "minParticipants": 5,
			  "maxParticipants": 10,
			  "warningAnticipation": "PT24H",
			  "joinClosesHoursBefore": 12,
			  "leaveClosesHoursBefore": 6,
			  "votingClosesHoursBefore": 6,
			  "requiredQuorum": 5,
			  "maxRainProbability": 40,
			  "minTemperature": 10,
			  "maxTemperature": 35,
			  "maxWindSpeed": 40,
			  "maxDaysAfter": 7,
			  "allowedFrom": "10:00:00",
			  "allowedTo": "14:00:00"
			}
			""".formatted(baseDate.toString());

		mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body1))
			.andExpect(status().isCreated());

		// Intentar crear segunda actividad de 12:00 a 16:00 (solapa con la primera)
		String body2 = """
			{
			  "title": "Actividad Tarde",
			  "description": "Segunda actividad que solapa",
			  "activityType": "TECHADA",
			  "locationName": "Parque B (diferente lugar)",
			  "latitude": -34.55,
			  "longitude": -58.40,
			  "scheduledAt": "%s",
			  "minParticipants": 3,
			  "maxParticipants": 8,
			  "warningAnticipation": "PT12H",
			  "joinClosesHoursBefore": 6,
			  "leaveClosesHoursBefore": 3,
			  "votingClosesHoursBefore": 3,
			  "requiredQuorum": 3,
			  "maxRainProbability": 30,
			  "minTemperature": 15,
			  "maxTemperature": 30,
			  "maxWindSpeed": 25,
			  "maxDaysAfter": 5,
			  "allowedFrom": "12:00:00",
			  "allowedTo": "16:00:00"
			}
			""".formatted(baseDate.toString());

		mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body2))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("SCHEDULE_CONFLICT"))
			.andExpect(jsonPath("$.message").value("Ya tiene una actividad programada en ese horario."));
	}

	@Test
	void crearActividad_conflictoHorarioMismoDiaLocal() throws Exception {
		String token = register();
		// 12:00 del 20/11/2027 en Buenos Aires (15:00Z) y 22:00 del mismo día (01:00Z del 21/11):
		// en UTC caen en días distintos, en Buenos Aires son el mismo día (ADR-047).
		createActivity(token, "Mediodia", "AIRE_LIBRE", "Parque A", Instant.parse("2027-11-20T15:00:00Z"));

		String body = """
			{
			  "title": "Noche",
			  "description": "desc",
			  "activityType": "TECHADA",
			  "locationName": "Parque B",
			  "latitude": -34.55,
			  "longitude": -58.40,
			  "scheduledAt": "2027-11-21T01:00:00Z",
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
			""";

		mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("SCHEDULE_CONFLICT"));
	}

	@Test
	void crearActividad_sinConflictoHorarioDiferenteDia() throws Exception {
		String token = register();
		
		// Crear primera actividad
		createActivity(token, "Actividad Día 1", "AIRE_LIBRE", "Parque A", Instant.now().plus(5, ChronoUnit.DAYS));
		
		// Crear segunda actividad en otro día (debe funcionar)
		String body = """
			{
			  "title": "Actividad Día 2",
			  "description": "En otro día",
			  "activityType": "AIRE_LIBRE",
			  "locationName": "Parque B",
			  "latitude": -34.60,
			  "longitude": -58.38,
			  "scheduledAt": "%s",
			  "minParticipants": 5,
			  "maxParticipants": 10,
			  "warningAnticipation": "PT24H",
			  "joinClosesHoursBefore": 12,
			  "leaveClosesHoursBefore": 6,
			  "votingClosesHoursBefore": 6,
			  "requiredQuorum": 5,
			  "maxRainProbability": 40,
			  "minTemperature": 10,
			  "maxTemperature": 35,
			  "maxWindSpeed": 40,
			  "maxDaysAfter": 7,
			  "allowedFrom": "10:00:00",
			  "allowedTo": "14:00:00"
			}
			""".formatted(Instant.now().plus(6, ChronoUnit.DAYS).toString());

		mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.externalId").exists());
	}

	@Test
	void consultarActividad_incluyeOrganizerUsername() throws Exception {
		String token = register();
		UUID externalId = createActivity(token, "ConOrganizador", "AIRE_LIBRE", "Parque", Instant.now().plus(5, ChronoUnit.DAYS));

		mockMvc.perform(get("/api/activities/{id}", externalId).header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.organizerId").exists())
			.andExpect(jsonPath("$.organizerUsername").isNotEmpty())
			.andExpect(jsonPath("$.organizerUsername").value(startsWith("user")));
	}

	private void chooseLegacy(String token) throws Exception {
		mockMvc.perform(put("/api/users/me/weather-provider")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "provider": "LEGACY" }
					"""))
			.andExpect(status().isOk());
	}

	private String register() throws Exception {
		int n = USER_SEQ.getAndIncrement();
		MvcResult result = mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "email": "user%d@example.com",
					  "password": "secret"
					}
					""".formatted(n)))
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
			"AIRE_LIBRE",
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
			  "requiredQuorum": %d,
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
			leaveClosesHoursBefore,
			minParticipants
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
		UUID externalId = createActivity(organizerToken, "CancelJoin", "AIRE_LIBRE", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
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
		UUID externalId = createActivity(organizerToken, "VoteInProgressJoin", "AIRE_LIBRE", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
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
		UUID externalId = createActivity(organizerToken, "OrgLeave", "AIRE_LIBRE", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);

		// El organizador intenta bajarse
		mockMvc.perform(delete("/api/activities/{id}/participants/me", externalId)
				.header("Authorization", "Bearer " + organizerToken))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ORGANIZER_CANNOT_LEAVE"));
	}

	@Test
	void bajarseDeActividad_actividadCancelada() throws Exception {
		String organizerToken = register();
		UUID externalId = createActivity(organizerToken, "CancelLeave", "AIRE_LIBRE", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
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
		UUID externalId = createActivity(organizerToken, "VoteInProgressLeave", "AIRE_LIBRE", "Parque", Instant.now().plus(7, ChronoUnit.DAYS), 2, 10);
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

	@Test
	void sumarseAActividad_conflictoHorario() throws Exception {
		String org1Token = register();
		String org2Token = register();
		String joinerToken = register();

		Instant baseDate = Instant.now().plus(5, ChronoUnit.DAYS).truncatedTo(ChronoUnit.DAYS).plus(10, ChronoUnit.HOURS);

		// Actividad 1: 10:00 a 14:00
		String body1 = """
			{
			  "title": "Actividad Mañana",
			  "description": "Primera actividad",
			  "activityType": "AIRE_LIBRE",
			  "locationName": "Parque A",
			  "latitude": -34.60,
			  "longitude": -58.38,
			  "scheduledAt": "%s",
			  "minParticipants": 2,
			  "maxParticipants": 10,
			  "warningAnticipation": "PT24H",
			  "joinClosesHoursBefore": 1,
			  "leaveClosesHoursBefore": 1,
			  "votingClosesHoursBefore": 1,
			  "requiredQuorum": 2,
			  "maxRainProbability": 40,
			  "minTemperature": 10,
			  "maxTemperature": 35,
			  "maxWindSpeed": 40,
			  "maxDaysAfter": 7,
			  "allowedFrom": "10:00:00",
			  "allowedTo": "14:00:00"
			}
			""".formatted(baseDate.toString());

		MvcResult res1 = mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + org1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body1))
			.andExpect(status().isCreated())
			.andReturn();
		UUID act1Id = UUID.fromString(objectMapper.readTree(res1.getResponse().getContentAsString()).get("externalId").asText());

		// Actividad 2: 12:00 a 16:00 (solapada con la primera)
		String body2 = """
			{
			  "title": "Actividad Tarde",
			  "description": "Segunda actividad",
			  "activityType": "AIRE_LIBRE",
			  "locationName": "Parque B",
			  "latitude": -34.60,
			  "longitude": -58.38,
			  "scheduledAt": "%s",
			  "minParticipants": 2,
			  "maxParticipants": 10,
			  "warningAnticipation": "PT24H",
			  "joinClosesHoursBefore": 1,
			  "leaveClosesHoursBefore": 1,
			  "votingClosesHoursBefore": 1,
			  "requiredQuorum": 2,
			  "maxRainProbability": 40,
			  "minTemperature": 10,
			  "maxTemperature": 35,
			  "maxWindSpeed": 40,
			  "maxDaysAfter": 7,
			  "allowedFrom": "12:00:00",
			  "allowedTo": "16:00:00"
			}
			""".formatted(baseDate.toString());

		MvcResult res2 = mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + org2Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body2))
			.andExpect(status().isCreated())
			.andReturn();
		UUID act2Id = UUID.fromString(objectMapper.readTree(res2.getResponse().getContentAsString()).get("externalId").asText());

		// El joiner se suma a la primera actividad exitosamente
		mockMvc.perform(post("/api/activities/{id}/participants", act1Id)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isCreated());

		// El joiner intenta sumarse a la segunda actividad (solapada en el mismo día) -> 409 SCHEDULE_CONFLICT
		mockMvc.perform(post("/api/activities/{id}/participants", act2Id)
				.header("Authorization", "Bearer " + joinerToken))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("SCHEDULE_CONFLICT"));
	}
}
