package tacs.backend.infrastructure.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import tacs.backend.api.GlobalExceptionHandler;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class AccessLogFilterTest {

	@Autowired
	private MockMvc mockMvc;

	private Logger accessLogger;
	private Logger handlerLogger;
	private ListAppender<ILoggingEvent> accessAppender;
	private ListAppender<ILoggingEvent> handlerAppender;

	@BeforeEach
	void setUp() {
		accessLogger = (Logger) LoggerFactory.getLogger(AccessLogFilter.class);
		accessAppender = new ListAppender<>();
		accessAppender.start();
		accessLogger.addAppender(accessAppender);

		handlerLogger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
		handlerAppender = new ListAppender<>();
		handlerAppender.start();
		handlerLogger.addAppender(handlerAppender);
	}

	@AfterEach
	void tearDown() {
		accessLogger.detachAppender(accessAppender);
		handlerLogger.detachAppender(handlerAppender);
	}

	@Test
	void Request_devuelveTraceIdYLogueaAcceso(CapturedOutput output) throws Exception {
		String traceId = mockMvc.perform(get("/api/activities"))
			.andExpect(status().isUnauthorized())
			.andExpect(header().exists(AccessLogFilter.TRACE_ID_HEADER))
			.andReturn().getResponse().getHeader(AccessLogFilter.TRACE_ID_HEADER);

		assertThat(UUID.fromString(traceId).toString()).isEqualTo(traceId);

		assertThat(accessAppender.list).hasSize(1);
		ILoggingEvent event = accessAppender.list.get(0);
		assertThat(event.getLevel()).isEqualTo(Level.INFO);
		assertThat(event.getFormattedMessage())
			.contains("GET /api/activities")
			.contains("401")
			.containsPattern("\\(\\d+ ms\\)");
		assertThat(event.getMDCPropertyMap()).containsEntry(AccessLogFilter.TRACE_ID_KEY, traceId);

		assertThat(output.getOut()).contains("[" + traceId + "]");
	}

	@Test
	void RequestsDistintas_traceIdDistinto() throws Exception {
		String first = mockMvc.perform(get("/api/activities"))
			.andReturn().getResponse().getHeader(AccessLogFilter.TRACE_ID_HEADER);
		String second = mockMvc.perform(get("/api/activities"))
			.andReturn().getResponse().getHeader(AccessLogFilter.TRACE_ID_HEADER);

		assertThat(first).isNotNull();
		assertThat(second).isNotNull();
		assertThat(first).isNotEqualTo(second);
	}

	@Test
	void LogsDeLaRequest_compartenTraceId() throws Exception {
		String traceId = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}"))
			.andExpect(status().isBadRequest())
			.andReturn().getResponse().getHeader(AccessLogFilter.TRACE_ID_HEADER);

		List<ILoggingEvent> warnings = handlerAppender.list.stream()
			.filter(event -> event.getLevel() == Level.WARN)
			.toList();
		assertThat(warnings).hasSize(1);
		assertThat(warnings.get(0).getMDCPropertyMap()).containsEntry(AccessLogFilter.TRACE_ID_KEY, traceId);
		assertThat(accessAppender.list.get(0).getMDCPropertyMap()).containsEntry(AccessLogFilter.TRACE_ID_KEY, traceId);

		assertThat(MDC.get(AccessLogFilter.TRACE_ID_KEY)).isNull();
	}

	@Test
	void Healthcheck_sinAccessLog() throws Exception {
		mockMvc.perform(get("/actuator/health"))
			.andExpect(header().exists(AccessLogFilter.TRACE_ID_HEADER));

		assertThat(accessAppender.list).isEmpty();
	}
}
