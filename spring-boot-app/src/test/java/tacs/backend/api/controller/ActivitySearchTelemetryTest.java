package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.client.MongoClient;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.metrics.SdkMeterProvider;
import io.opentelemetry.sdk.metrics.data.MetricData;
import io.opentelemetry.sdk.testing.exporter.InMemoryMetricReader;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;

/**
 * F-035 y F-037: span de negocio y métricas manuales de {@code GET /api/activities}, con un SDK
 * en memoria en lugar del agente Java. Los spans automáticos de HTTP y Mongo los aporta el agente
 * y no se ven acá; se verifican en Jaeger.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ActivitySearchTelemetryTest {

	private static final String SECRET_LOCATION = "Plaza-Secreta-" + UUID.randomUUID();
	private static final AttributeKey<String> OUTCOME = AttributeKey.stringKey("outcome");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private MongoClient mongoClient;

	@Autowired
	private MongoTemplate mongoTemplate;

	private final InMemorySpanExporter spans = InMemorySpanExporter.create();
	private final InMemoryMetricReader metrics = InMemoryMetricReader.create();
	private OpenTelemetrySdk sdk;

	@BeforeEach
	void installSdk() {
		GlobalOpenTelemetry.resetForTest();
		sdk = OpenTelemetrySdk.builder()
			.setTracerProvider(SdkTracerProvider.builder().addSpanProcessor(SimpleSpanProcessor.create(spans)).build())
			.setMeterProvider(SdkMeterProvider.builder().registerMetricReader(metrics).build())
			.buildAndRegisterGlobal();
	}

	@AfterEach
	void removeSdk() {
		sdk.close();
		GlobalOpenTelemetry.resetForTest();
	}

	@Test
	void busquedaExitosa_sumaRequestBusquedaYAccesoMongo() throws Exception {
		Session session = signup();

		mockMvc.perform(get("/api/activities").param("location", SECRET_LOCATION)
				.header("Authorization", "Bearer " + session.token()))
			.andExpect(status().isOk());

		List<MetricData> data = collect();
		assertThat(counter(data, "plancast.search.http.requests", "success")).isEqualTo(1);
		assertThat(counter(data, "plancast.search.http.requests", "failure")).isZero();
		assertThat(histogramCount(data, "plancast.search.http.duration", "success")).isEqualTo(1);
		assertThat(counter(data, "plancast.search.completed", null)).isEqualTo(1);
		assertThat(histogramCount(data, "plancast.search.db.duration", "success")).isEqualTo(1);
		assertThat(histogramCount(data, "plancast.search.db.duration", "failure")).isZero();

		SpanData search = onlySearchSpan();
		assertThat(search.hasEnded()).isTrue();
		assertThat(search.getStatus().getStatusCode()).isEqualTo(StatusCode.UNSET);
		assertThat(search.getAttributes().get(AttributeKey.booleanKey("plancast.filter.location.present"))).isTrue();
		assertThat(search.getAttributes().get(AttributeKey.longKey("plancast.search.result_count"))).isZero();
		assertNoSensitiveValues(data, session);
	}

	@Test
	void busquedaConResultados_sumaIgualQueLaVaciaYCuentaCoincidencias() throws Exception {
		Session session = signup();
		createActivity(session.token(), SECRET_LOCATION);

		mockMvc.perform(get("/api/activities").param("location", SECRET_LOCATION)
				.header("Authorization", "Bearer " + session.token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1));

		List<MetricData> data = collect();
		assertThat(counter(data, "plancast.search.http.requests", "success")).isEqualTo(1);
		assertThat(histogramCount(data, "plancast.search.http.duration", "success")).isEqualTo(1);
		assertThat(counter(data, "plancast.search.completed", null)).isEqualTo(1);
		assertThat(histogramCount(data, "plancast.search.db.duration", "success")).isEqualTo(1);

		SpanData search = onlySearchSpan();
		assertThat(search.getStatus().getStatusCode()).isEqualTo(StatusCode.UNSET);
		assertThat(search.getAttributes().get(AttributeKey.longKey("plancast.search.result_count"))).isEqualTo(1);
		assertNoSensitiveValues(data, session);
	}

	@Test
	void paginaInvalida_esRequestFallidaSinBusquedaNiMongo() throws Exception {
		Session session = signup();

		mockMvc.perform(get("/api/activities").param("page", "-1").param("location", SECRET_LOCATION)
				.header("Authorization", "Bearer " + session.token()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));

		List<MetricData> data = collect();
		assertThat(counter(data, "plancast.search.http.requests", "failure")).isEqualTo(1);
		assertThat(histogramCount(data, "plancast.search.http.duration", "failure")).isEqualTo(1);
		assertThat(counter(data, "plancast.search.completed", null)).isZero();
		assertThat(histogramCount(data, "plancast.search.db.duration", null)).isZero();

		SpanData search = onlySearchSpan();
		assertThat(search.getStatus().getStatusCode()).isEqualTo(StatusCode.ERROR);
		assertThat(search.getAttributes().get(AttributeKey.stringKey("plancast.error.code")))
			.isEqualTo("INVALID_QUERY_PARAMETER");
		assertNoSensitiveValues(data, session);
	}

	@Test
	void fechaInvalida_esRequestFallidaSinBusquedaNiMongo() throws Exception {
		Session session = signup();

		mockMvc.perform(get("/api/activities").param("date", "no-es-fecha")
				.header("Authorization", "Bearer " + session.token()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));

		List<MetricData> data = collect();
		assertThat(counter(data, "plancast.search.http.requests", "failure")).isEqualTo(1);
		assertThat(counter(data, "plancast.search.completed", null)).isZero();
		assertThat(histogramCount(data, "plancast.search.db.duration", null)).isZero();
	}

	@Test
	void sinJwt_esRequestFallidaSinSpanDeNegocio() throws Exception {
		mockMvc.perform(get("/api/activities"))
			.andExpect(status().isUnauthorized());

		List<MetricData> data = collect();
		assertThat(counter(data, "plancast.search.http.requests", "failure")).isEqualTo(1);
		assertThat(histogramCount(data, "plancast.search.http.duration", "failure")).isEqualTo(1);
		assertThat(counter(data, "plancast.search.completed", null)).isZero();
		assertThat(histogramCount(data, "plancast.search.db.duration", null)).isZero();
		assertThat(spans.getFinishedSpanItems()).noneMatch(span -> span.getName().equals("activities.search"));
	}

	@Test
	void falloRealDeMongo_marcaErrorYNoCuentaBusqueda() throws Exception {
		Session session = signup();
		String namespace = mongoTemplate.getDb().getName() + ".activities";
		// Solo falla el find de activities: el find de users de la autenticación (ADR-041) sigue andando.
		setFailCommand(new Document("mode", "alwaysOn").append("data", new Document("failCommands", List.of("find"))
			.append("namespace", namespace)
			.append("errorCode", 2)));
		try {
			mockMvc.perform(get("/api/activities").param("location", SECRET_LOCATION)
					.header("Authorization", "Bearer " + session.token()))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));
		}
		finally {
			setFailCommand(new Document("mode", "off"));
		}

		List<MetricData> data = collect();
		assertThat(counter(data, "plancast.search.http.requests", "failure")).isEqualTo(1);
		assertThat(counter(data, "plancast.search.completed", null)).isZero();
		assertThat(histogramCount(data, "plancast.search.db.duration", "failure")).isEqualTo(1);
		assertThat(histogramCount(data, "plancast.search.db.duration", "success")).isZero();

		SpanData search = onlySearchSpan();
		assertThat(search.getStatus().getStatusCode()).isEqualTo(StatusCode.ERROR);
		assertThat(search.getAttributes().get(AttributeKey.stringKey("plancast.error.code"))).isEqualTo("INTERNAL_ERROR");
		assertThat(search.getEvents()).isEmpty();
		assertNoSensitiveValues(data, session);
	}

	private void setFailCommand(Document settings) {
		mongoClient.getDatabase("admin").runCommand(new Document("configureFailPoint", "failCommand").append("mode",
			settings.get("mode")).append("data", settings.get("data", new Document())));
	}

	private SpanData onlySearchSpan() {
		List<SpanData> search = spans.getFinishedSpanItems().stream()
			.filter(span -> span.getName().equals("activities.search"))
			.toList();
		assertThat(search).hasSize(1);
		return search.getFirst();
	}

	private List<MetricData> collect() {
		return List.copyOf(metrics.collectAllMetrics());
	}

	private static long counter(List<MetricData> data, String name, String outcome) {
		return data.stream().filter(metric -> metric.getName().equals(name))
			.flatMap(metric -> metric.getLongSumData().getPoints().stream())
			.filter(point -> outcome == null || outcome.equals(point.getAttributes().get(OUTCOME)))
			.mapToLong(point -> point.getValue())
			.sum();
	}

	private static long histogramCount(List<MetricData> data, String name, String outcome) {
		return data.stream().filter(metric -> metric.getName().equals(name))
			.flatMap(metric -> metric.getHistogramData().getPoints().stream())
			.filter(point -> outcome == null || outcome.equals(point.getAttributes().get(OUTCOME)))
			.mapToLong(point -> point.getCount())
			.sum();
	}

	private void assertNoSensitiveValues(List<MetricData> data, Session session) {
		List<Attributes> attributes = new ArrayList<>();
		spans.getFinishedSpanItems().forEach(span -> attributes.add(span.getAttributes()));
		data.forEach(metric -> metric.getData().getPoints().forEach(point -> attributes.add(point.getAttributes())));
		assertThat(attributes).isNotEmpty();
		for (Attributes values : attributes) {
			assertThat(values.asMap().values().toString())
				.doesNotContain(SECRET_LOCATION)
				.doesNotContain(session.email())
				.doesNotContain(session.token());
		}
	}

	private void createActivity(String token, String location) throws Exception {
		mockMvc.perform(post("/api/activities")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{
					  "title": "Telemetria %s",
					  "description": "desc",
					  "activityType": "AIRE_LIBRE",
					  "locationName": "%s",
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
					""".formatted(UUID.randomUUID(), location, Instant.now().plus(7, ChronoUnit.DAYS))))
			.andExpect(status().isCreated());
	}

	private Session signup() throws Exception {
		String email = "search-otel-" + UUID.randomUUID() + "@example.com";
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
		String token = objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
		return new Session(email, token);
	}

	private record Session(String email, String token) {
	}
}
