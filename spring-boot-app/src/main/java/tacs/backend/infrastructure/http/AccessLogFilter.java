package tacs.backend.infrastructure.http;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tacs.backend.application.telemetry.SearchMetrics;

/**
 * Asigna un {@code traceId} a cada request (MDC + header {@code X-Trace-Id}) y, al terminar,
 * escribe una línea de access log. Corre antes que Spring Security para que los 401/403 también
 * queden registrados. El {@code traceId} siempre se genera acá: no se acepta del cliente para no
 * permitir contenido arbitrario en los logs.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AccessLogFilter extends OncePerRequestFilter {

	public static final String TRACE_ID_KEY = "traceId";
	public static final String TRACE_ID_HEADER = "X-Trace-Id";

	private static final Logger log = LoggerFactory.getLogger(AccessLogFilter.class);

	@Override
	protected void doFilterInternal(
		HttpServletRequest request,
		HttpServletResponse response,
		FilterChain filterChain
	) throws ServletException, IOException {
		String traceId = UUID.randomUUID().toString();
		MDC.put(TRACE_ID_KEY, traceId);
		response.setHeader(TRACE_ID_HEADER, traceId);
		long start = System.nanoTime();
		boolean returned = false;
		try {
			filterChain.doFilter(request, response);
			returned = true;
		} finally {
			if ("GET".equals(request.getMethod())
				&& (request.getContextPath() + "/api/activities").equals(request.getRequestURI())) {
				int status = response.getStatus();
				SearchMetrics.http(start, returned && status >= 200 && status < 300);
			}
			if (!request.getRequestURI().startsWith("/actuator/")) {
				long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
				log.info("{} {} -> {} ({} ms)", request.getMethod(), request.getRequestURI(), response.getStatus(), durationMs);
			}
			MDC.remove(TRACE_ID_KEY);
		}
	}
}
