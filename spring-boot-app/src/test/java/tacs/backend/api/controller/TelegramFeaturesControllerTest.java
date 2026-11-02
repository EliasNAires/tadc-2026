package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.ObjectMapper;

import tacs.backend.application.service.NotificationService;
import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.NotificationType;
import tacs.backend.domain.model.User;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.UserRepository;
import tacs.backend.domain.port.WeatherProvider;
import tacs.backend.infrastructure.weather.LegacyWeatherHttpStub;

@SpringBootTest(properties = {
	"plancast.telegram.bot-token=test-token",
	"plancast.telegram.webhook-secret=test-secret",
	"plancast.telegram.webhook-url=https://example.test/api/telegram/webhook",
	"plancast.public.spa-base-url=http://localhost:5173"
})
@AutoConfigureMockMvc
class TelegramFeaturesControllerTest {

	private static final AtomicInteger SEQ = new AtomicInteger(1);
	private static final String SECRET = "test-secret";
	private static final LegacyWeatherHttpStub LEGACY = LegacyWeatherHttpStub.start();
	private static final String LEGACY_OK = """
		{"id":"other-id","status":"OK","result":{"temperature_c":22,"precipitation_probability_pct":10,"wind_kph":8,"condition":"clear"}}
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
	private UserRepository userRepository;

	@Autowired
	private ActivityRepository activityRepository;

	@Autowired
	private NotificationService notificationService;

	@MockitoBean
	private TelegramBotGateway telegramBotGateway;

	@MockitoBean
	private WeatherProvider weatherProvider;

	@BeforeEach
	void stubWeather() {
		LEGACY.reset();
		when(weatherProvider.getForecast(any(Location.class), any(Instant.class)))
			.thenReturn(new Forecast(
				Instant.now().plus(2, ChronoUnit.DAYS),
				new BigDecimal("10"),
				new BigDecimal("22"),
				new BigDecimal("8"),
				WeatherSource.OPEN_METEO
			));
	}

	@Test
	void telegramWebhook_happy() throws Exception {
		clearInvocations(telegramBotGateway);
		postUpdate(1001, 111L, "private", "/start")
			.andExpect(status().isOk())
			.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().json("{}"));
		verify(telegramBotGateway).sendMessage(eq(111L), contains("Hola, soy el bot de PlanCast"), anyList());
	}

	@Test
	void telegramWebhook_secretoAusente() throws Exception {
		clearInvocations(telegramBotGateway);
		mockMvc.perform(post("/api/telegram/webhook")
				.contentType(MediaType.APPLICATION_JSON)
				.content(messageUpdate(1002, 111L, "private", "/start")))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("INVALID_TELEGRAM_SECRET"));
		verify(telegramBotGateway, never()).sendMessage(anyLong(), any(), anyList());
	}

	@Test
	void telegramWebhook_secretoInvalido() throws Exception {
		mockMvc.perform(post("/api/telegram/webhook")
				.header(TelegramWebhookController.SECRET_HEADER, "wrong")
				.contentType(MediaType.APPLICATION_JSON)
				.content(messageUpdate(1003, 111L, "private", "/start")))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("INVALID_TELEGRAM_SECRET"));
	}

	@Test
	void telegramWebhook_jsonInvalido() throws Exception {
		mockMvc.perform(post("/api/telegram/webhook")
				.header(TelegramWebhookController.SECRET_HEADER, SECRET)
				.contentType(MediaType.APPLICATION_JSON)
				.content("not-json"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void vincularSesionTelegram_happy() throws Exception {
		String email = nextEmail();
		signup(email, "secret123");
		long chatId = 2000L + SEQ.get();
		postUpdate(2001, chatId, "private", "/login").andExpect(status().isOk());
		postUpdate(2002, chatId, "private", email).andExpect(status().isOk());
		postUpdate(2003, chatId, "private", "secret123").andExpect(status().isOk());

		User user = userRepository.findByEmail(email).orElseThrow();
		assertThat(user.getTelegramChatId()).isEqualTo(chatId);
		assertThat(user.getPasswordHash()).doesNotContain("secret123");
		verify(telegramBotGateway, atLeastOnce()).sendMessage(eq(chatId), contains("Listo,"), anyList());
	}

	@Test
	void vincularSesionTelegram_credencialesInvalidas() throws Exception {
		String email = nextEmail();
		signup(email, "secret123");
		long chatId = 3000L + SEQ.get();
		postUpdate(3001, chatId, "private", "/login").andExpect(status().isOk());
		postUpdate(3002, chatId, "private", email).andExpect(status().isOk());
		postUpdate(3003, chatId, "private", "wrong-password").andExpect(status().isOk());

		assertThat(userRepository.findByEmail(email).orElseThrow().getTelegramChatId()).isNull();
		verify(telegramBotGateway, atLeastOnce()).sendMessage(eq(chatId), contains("No pude iniciar sesión"), anyList());
	}

	@Test
	void buscarActividades_sinVinculo() throws Exception {
		clearInvocations(telegramBotGateway);
		long chatId = 4000L + SEQ.get();
		postUpdate(4001, chatId, "private", "/buscar").andExpect(status().isOk());
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Este chat no está vinculado"), anyList());
	}

	@Test
	void buscarActividades_telegram() throws Exception {
		String email = nextEmail();
		String token = signup(email, "secret123");
		link(5001, 5000L, email, "secret123");
		createActivity(token, "Picnic Telegram", Instant.now().plus(5, ChronoUnit.DAYS), 2, 10);

		clearInvocations(telegramBotGateway);
		postUpdate(5010, 5000L, "private", "/buscar").andExpect(status().isOk());
		ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<List<tacs.backend.application.telegram.TelegramInlineButton>>> keyboard =
			ArgumentCaptor.forClass(List.class);
		verify(telegramBotGateway).sendMessage(eq(5000L), text.capture(), keyboard.capture());
		assertThat(text.getValue()).contains("Picnic Telegram");
		assertThat(keyboard.getValue()).isNotEmpty();
		assertThat(keyboard.getValue().get(0).get(0).text()).isEqualTo("Sumarme a Picnic Telegram");
		assertThat(keyboard.getValue().get(0).get(1).text()).isEqualTo("Clima de Picnic Telegram");
	}

	@Test
	void sumarseAActividad_telegram() throws Exception {
		String organizerToken = signup(nextEmail(), "secret123");
		UUID activityId = createActivity(organizerToken, "Join Telegram", Instant.now().plus(6, ChronoUnit.DAYS), 2, 10);
		String joinerEmail = nextEmail();
		signup(joinerEmail, "secret123");
		long chatId = 6000L;
		link(6001, chatId, joinerEmail, "secret123");

		clearInvocations(telegramBotGateway);
		postCallback(6010, chatId, "cb-join", "join:" + activityId).andExpect(status().isOk());
		verify(telegramBotGateway).answerCallbackQuery("cb-join");
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Listo, te sumaste"), anyList());
		Activity activity = activityRepository.findByExternalId(activityId).orElseThrow();
		User joiner = userRepository.findByEmail(joinerEmail).orElseThrow();
		assertThat(activity.getParticipants().stream().anyMatch(p -> joiner.getId().equals(p.getUserId()))).isTrue();
	}

	@Test
	void sumarseAActividad_telegram_idInvalido() throws Exception {
		String email = nextEmail();
		signup(email, "secret123");
		long chatId = 6900L;
		link(6901, chatId, email, "secret123");

		clearInvocations(telegramBotGateway);
		postUpdate(6910, chatId, "private", "/join abcd").andExpect(status().isOk());
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Ese id no es válido"), anyList());
	}

	@Test
	void sumarseAActividad_telegram_cupoLleno() throws Exception {
		String organizerToken = signup(nextEmail(), "secret123");
		UUID activityId = createActivity(organizerToken, "Full Telegram", Instant.now().plus(6, ChronoUnit.DAYS), 1, 1);
		String joinerEmail = nextEmail();
		signup(joinerEmail, "secret123");
		long chatId = 7000L;
		link(7001, chatId, joinerEmail, "secret123");

		clearInvocations(telegramBotGateway);
		postUpdate(7010, chatId, "private", "/join " + activityId).andExpect(status().isOk());
		verify(telegramBotGateway).sendMessage(
			eq(chatId),
			contains("La actividad alcanzó el cupo máximo de participantes."),
			anyList()
		);
		Activity activity = activityRepository.findByExternalId(activityId).orElseThrow();
		assertThat(activity.participantsCount()).isEqualTo(1);
	}

	@Test
	void consultarPronostico_telegram() throws Exception {
		String token = signup(nextEmail(), "secret123");
		UUID activityId = createActivity(token, "Clima Telegram", Instant.now().plus(3, ChronoUnit.DAYS), 2, 10);
		String email = nextEmail();
		signup(email, "secret123");
		long chatId = 8000L;
		link(8001, chatId, email, "secret123");

		clearInvocations(telegramBotGateway);
		postUpdate(8010, chatId, "private", "/clima " + activityId).andExpect(status().isOk());
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Acorde · Condiciones óptimas"), anyList());
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Clima para"), anyList());
		assertThat(LEGACY.calls()).isZero();
	}

	@Test
	void consultarPronostico_telegram_legacy() throws Exception {
		String token = signup(nextEmail(), "secret123");
		UUID activityId = createActivity(token, "Clima Legacy", Instant.now().plus(5, ChronoUnit.DAYS), 2, 10);
		String email = nextEmail();
		String legacyToken = signup(email, "secret123");
		chooseLegacy(legacyToken);
		long chatId = 8300L;
		link(8301, chatId, email, "secret123");
		LEGACY.respond(200, LEGACY_OK);

		clearInvocations(telegramBotGateway);
		postUpdate(8310, chatId, "private", "/clima " + activityId).andExpect(status().isOk());
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Acorde · Condiciones óptimas"), anyList());
		verify(weatherProvider, never()).getForecast(any(Location.class), any(Instant.class));
		assertThat(LEGACY.calls()).isEqualTo(1);
	}

	@Test
	void consultarPronostico_telegram_callback_legacy() throws Exception {
		String token = signup(nextEmail(), "secret123");
		UUID activityId = createActivity(token, "Callback Legacy", Instant.now().plus(3, ChronoUnit.DAYS), 2, 10);
		String email = nextEmail();
		String legacyToken = signup(email, "secret123");
		chooseLegacy(legacyToken);
		long chatId = 8400L;
		link(8401, chatId, email, "secret123");
		LEGACY.respond(200, LEGACY_OK);

		clearInvocations(telegramBotGateway);
		postCallback(8410, chatId, "cb-clima-legacy", "clima:" + activityId).andExpect(status().isOk());
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Acorde · Condiciones óptimas"), anyList());
		verify(weatherProvider, never()).getForecast(any(Location.class), any(Instant.class));
		assertThat(LEGACY.calls()).isEqualTo(1);
	}

	@Test
	void consultarPronostico_telegram_sinIdListaActividades() throws Exception {
		String token = signup(nextEmail(), "secret123");
		createActivity(token, "Picnic Telegram", Instant.now().plus(3, ChronoUnit.DAYS), 2, 10);
		String email = nextEmail();
		signup(email, "secret123");
		long chatId = 8100L;
		link(8101, chatId, email, "secret123");

		clearInvocations(telegramBotGateway);
		postUpdate(8110, chatId, "private", "/clima").andExpect(status().isOk());
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Elegí una actividad"), anyList());
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Picnic Telegram"), anyList());
	}

	@Test
	void consultarPronostico_telegram_callback() throws Exception {
		String token = signup(nextEmail(), "secret123");
		UUID activityId = createActivity(token, "Callback Clima", Instant.now().plus(3, ChronoUnit.DAYS), 2, 10);
		String email = nextEmail();
		signup(email, "secret123");
		long chatId = 8200L;
		link(8201, chatId, email, "secret123");

		clearInvocations(telegramBotGateway);
		postCallback(8210, chatId, "cb-clima", "clima:" + activityId).andExpect(status().isOk());
		verify(telegramBotGateway).answerCallbackQuery("cb-clima");
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Clima para"), anyList());
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Acorde · Condiciones óptimas"), anyList());
	}

	@Test
	void obtenerMisActividades_telegram() throws Exception {
		String email = nextEmail();
		String token = signup(email, "secret123");
		createActivity(token, "Mias Telegram", Instant.now().plus(4, ChronoUnit.DAYS), 2, 10);
		long chatId = 9000L;
		link(9001, chatId, email, "secret123");

		clearInvocations(telegramBotGateway);
		postUpdate(9010, chatId, "private", "/mis").andExpect(status().isOk());
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Mias Telegram"), anyList());
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Organizo"), anyList());
	}

	@Test
	void notificarEventoActividad_telegram() throws Exception {
		String email = nextEmail();
		String token = signup(email, "secret123");
		UUID activityId = createActivity(token, "Aviso Telegram", Instant.now().plus(2, ChronoUnit.HOURS), 1, 10);
		long chatId = 9100L;
		link(9101, chatId, email, "secret123");
		Activity activity = activityRepository.findByExternalId(activityId).orElseThrow();
		User user = userRepository.findByEmail(email).orElseThrow();

		clearInvocations(telegramBotGateway);
		notificationService.emitToUser(
			user.getId(),
			activity.getId(),
			NotificationType.STARTING_SOON,
			null,
			activity.getScheduledAt()
		);
		verify(telegramBotGateway).sendMessage(eq(chatId), contains("Actividad por empezar"), anyList());
	}

	@Test
	void notificarEventoActividad_sinVinculo() throws Exception {
		String email = nextEmail();
		String token = signup(email, "secret123");
		UUID activityId = createActivity(token, "Sin vinculo aviso", Instant.now().plus(2, ChronoUnit.HOURS), 1, 10);
		Activity activity = activityRepository.findByExternalId(activityId).orElseThrow();
		User user = userRepository.findByEmail(email).orElseThrow();

		clearInvocations(telegramBotGateway);
		notificationService.emitToUser(
			user.getId(),
			activity.getId(),
			NotificationType.STARTING_SOON,
			null,
			activity.getScheduledAt()
		);
		verify(telegramBotGateway, never()).sendMessage(anyLong(), any(), anyList());
	}

	@Test
	void telegramIgnoraGrupo() throws Exception {
		clearInvocations(telegramBotGateway);
		postUpdate(9201, 999L, "group", "/start").andExpect(status().isOk());
		verify(telegramBotGateway, never()).sendMessage(anyLong(), any(), anyList());
	}

	@Test
	void segundoLoginReemplazaVinculoDelChat() throws Exception {
		String firstEmail = nextEmail();
		String secondEmail = nextEmail();
		signup(firstEmail, "secret123");
		signup(secondEmail, "secret123");
		long chatId = 9300L;
		link(9301, chatId, firstEmail, "secret123");
		link(9310, chatId, secondEmail, "secret123");

		assertThat(userRepository.findByEmail(firstEmail).orElseThrow().getTelegramChatId()).isNull();
		assertThat(userRepository.findByEmail(secondEmail).orElseThrow().getTelegramChatId()).isEqualTo(chatId);
	}

	private void link(int updateId, long chatId, String email, String password) throws Exception {
		postUpdate(updateId, chatId, "private", "/login").andExpect(status().isOk());
		postUpdate(updateId + 1, chatId, "private", email).andExpect(status().isOk());
		postUpdate(updateId + 2, chatId, "private", password).andExpect(status().isOk());
	}

	private org.springframework.test.web.servlet.ResultActions postUpdate(
		long updateId,
		long chatId,
		String type,
		String text
	) throws Exception {
		return mockMvc.perform(post("/api/telegram/webhook")
			.header(TelegramWebhookController.SECRET_HEADER, SECRET)
			.contentType(MediaType.APPLICATION_JSON)
			.content(messageUpdate(updateId, chatId, type, text)));
	}

	private org.springframework.test.web.servlet.ResultActions postCallback(
		long updateId,
		long chatId,
		String callbackId,
		String data
	) throws Exception {
		String body = """
			{
			  "update_id": %d,
			  "callback_query": {
			    "id": "%s",
			    "from": { "id": %d, "is_bot": false, "first_name": "Ana" },
			    "data": "%s",
			    "message": {
			      "message_id": 13,
			      "date": 1773000001,
			      "chat": { "id": %d, "type": "private" }
			    }
			  }
			}
			""".formatted(updateId, callbackId, chatId, data, chatId);
		return mockMvc.perform(post("/api/telegram/webhook")
			.header(TelegramWebhookController.SECRET_HEADER, SECRET)
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private static String messageUpdate(long updateId, long chatId, String type, String text) {
		return """
			{
			  "update_id": %d,
			  "message": {
			    "message_id": 12,
			    "date": 1773000000,
			    "chat": { "id": %d, "type": "%s" },
			    "from": { "id": %d, "is_bot": false, "first_name": "Ana" },
			    "text": "%s"
			  }
			}
			""".formatted(updateId, chatId, type, chatId, text);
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

	private String signup(String email, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"%s","password":"%s"}
					""".formatted(email, password)))
			.andExpect(status().isCreated())
			.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
	}

	private UUID createActivity(String token, String title, Instant scheduledAt, int min, int max) throws Exception {
		String body = """
			{
			  "title": "%s",
			  "description": "desc",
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
			  "allowedTo": "14:00:00"
			}
			""".formatted(title, scheduledAt.toString(), min, max, Math.max(min, 1));
		MvcResult result = mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andExpect(status().isCreated())
			.andReturn();
		return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("externalId").asText());
	}

	private static String nextEmail() {
		return "tg" + SEQ.incrementAndGet() + "@example.com";
	}
}
