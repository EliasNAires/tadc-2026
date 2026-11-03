package tacs.backend.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.annotation.RestController;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import tacs.backend.domain.DomainException;

class GlobalExceptionHandlerTest {

	private static final String MENSAJE_INTERNO = "detalle interno secreto";

	@RestController
	static class FailingController {

		@GetMapping("/test/unexpected")
		String unexpected() {
			throw new RuntimeException(MENSAJE_INTERNO);
		}

		@GetMapping("/test/domain")
		String domain() {
			throw new DomainException("ACTIVITY_NOT_FOUND", "Actividad no encontrada.", 404);
		}

		@GetMapping("/test/query")
		String query(@RequestParam int page) {
			return "ok";
		}

		@PostMapping("/test/validation")
		String validation(@Valid @RequestBody NameRequest body) {
			return "ok";
		}

		@GetMapping("/test/missing")
		String missing() throws NoResourceFoundException {
			throw new NoResourceFoundException(HttpMethod.GET, "/test/missing", "No static resource test/missing.");
		}
	}

	record NameRequest(@NotBlank String name) {
	}

	private MockMvc mockMvc;
	private Logger handlerLogger;
	private ListAppender<ILoggingEvent> appender;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(new FailingController())
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
		handlerLogger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
		appender = new ListAppender<>();
		appender.start();
		handlerLogger.addAppender(appender);
	}

	@AfterEach
	void tearDown() {
		handlerLogger.detachAppender(appender);
	}

	@Test
	void ErrorInesperado_logueaYresponde500() throws Exception {
		String body = mockMvc.perform(get("/test/unexpected"))
			.andExpect(status().isInternalServerError())
			.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
			.andExpect(jsonPath("$.message").value("Ocurrió un error interno."))
			.andReturn().getResponse().getContentAsString();

		assertThat(body)
			.doesNotContain(MENSAJE_INTERNO)
			.doesNotContain("RuntimeException")
			.doesNotContain("at tacs.");

		assertThat(appender.list).hasSize(1);
		ILoggingEvent event = appender.list.get(0);
		assertThat(event.getLevel()).isEqualTo(Level.ERROR);
		assertThat(event.getFormattedMessage()).contains(MENSAJE_INTERNO);
		assertThat(event.getThrowableProxy()).isNotNull();
		assertThat(event.getThrowableProxy().getMessage()).isEqualTo(MENSAJE_INTERNO);
		assertThat(event.getThrowableProxy().getStackTraceElementProxyArray()).isNotEmpty();
	}

	@Test
	void ErrorDeDominio_noEsInesperado() throws Exception {
		mockMvc.perform(get("/test/domain"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("ACTIVITY_NOT_FOUND"));

		assertThat(appender.list).noneMatch(event -> event.getLevel() == Level.ERROR);
	}

	@Test
	void ErrorDeDominio_logueaWarn() throws Exception {
		mockMvc.perform(get("/test/domain"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("ACTIVITY_NOT_FOUND"))
			.andExpect(jsonPath("$.message").value("Actividad no encontrada."));

		assertThat(appender.list).hasSize(1);
		ILoggingEvent event = appender.list.get(0);
		assertThat(event.getLevel()).isEqualTo(Level.WARN);
		assertThat(event.getFormattedMessage())
			.contains("GET /test/domain")
			.contains("404")
			.contains("ACTIVITY_NOT_FOUND");
		assertThat(event.getThrowableProxy()).isNull();
	}

	@Test
	void ParametroInvalido_logueaWarn() throws Exception {
		mockMvc.perform(get("/test/query"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_QUERY_PARAMETER"));

		assertThat(appender.list).hasSize(1);
		ILoggingEvent event = appender.list.get(0);
		assertThat(event.getLevel()).isEqualTo(Level.WARN);
		assertThat(event.getFormattedMessage())
			.contains("GET /test/query")
			.contains("400")
			.contains("INVALID_QUERY_PARAMETER");
		assertThat(event.getThrowableProxy()).isNull();
	}

	@Test
	void ErrorDeValidacion_logueaWarn() throws Exception {
		mockMvc.perform(post("/test/validation")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		assertThat(appender.list).hasSize(1);
		ILoggingEvent event = appender.list.get(0);
		assertThat(event.getLevel()).isEqualTo(Level.WARN);
		assertThat(event.getFormattedMessage())
			.contains("POST /test/validation")
			.contains("400")
			.contains("VALIDATION_ERROR");
		assertThat(event.getThrowableProxy()).isNull();
	}

	@Test
	void JsonInvalido_esErrorDeValidacion() throws Exception {
		mockMvc.perform(post("/test/validation")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\": "))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.message").value("La solicitud contiene datos inválidos."));

		assertThat(appender.list).hasSize(1);
		ILoggingEvent event = appender.list.get(0);
		assertThat(event.getLevel()).isEqualTo(Level.WARN);
		assertThat(event.getFormattedMessage())
			.contains("POST /test/validation")
			.contains("400")
			.contains("VALIDATION_ERROR");
		assertThat(event.getThrowableProxy()).isNull();
	}

	@Test
	void RecursoInexistente_logueaWarn() throws Exception {
		mockMvc.perform(get("/test/missing"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));

		assertThat(appender.list).hasSize(1);
		ILoggingEvent event = appender.list.get(0);
		assertThat(event.getLevel()).isEqualTo(Level.WARN);
		assertThat(event.getFormattedMessage())
			.contains("GET /test/missing")
			.contains("404")
			.contains("NOT_FOUND");
		assertThat(event.getThrowableProxy()).isNull();
	}
}
