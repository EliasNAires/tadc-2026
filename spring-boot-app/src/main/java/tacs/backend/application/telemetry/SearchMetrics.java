package tacs.backend.application.telemetry;

import java.util.List;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.DoubleHistogram;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.Meter;

/**
 * Instrumentos de la búsqueda (F-037). Se piden al {@link GlobalOpenTelemetry} vigente en cada
 * registro, no al cargar la clase: el SDK devuelve el mismo instrumento por nombre, y así los tests
 * pueden instalar un SDK en memoria aunque otra búsqueda haya corrido antes con el no-op.
 */
public final class SearchMetrics {
	private static final String OPERATION = "activities.search";
	private static final List<Double> BUCKETS = List.of(.005, .01, .025, .05, .1, .25, .5, 1., 2.5, 5., 10.);

	private SearchMetrics() {}

	private static Meter meter() {
		return GlobalOpenTelemetry.getMeter("plancast.activities");
	}

	private static DoubleHistogram histogram(String name) {
		return meter().histogramBuilder(name).setUnit("s")
			.setExplicitBucketBoundariesAdvice(BUCKETS)
			.build();
	}

	private static LongCounter counter(String name, String unit) {
		return meter().counterBuilder(name).setUnit(unit).build();
	}

	public static void completed() {
		counter("plancast.search.completed", "{search}")
			.add(1, Attributes.builder().put("operation", OPERATION).build());
	}

	public static void http(long start, boolean success) {
		var attributes = Attributes.builder().put("operation", OPERATION).put("method", "GET")
			.put("route", "/api/activities").put("outcome", success ? "success" : "failure").build();
		counter("plancast.search.http.requests", "{request}").add(1, attributes);
		histogram("plancast.search.http.duration").record((System.nanoTime() - start) / 1e9, attributes);
	}

	public static void mongo(long start, boolean success) {
		histogram("plancast.search.db.duration").record((System.nanoTime() - start) / 1e9, Attributes.builder()
			.put("operation", OPERATION)
			.put("collection", "activities").put("db_operation", "find")
			.put("outcome", success ? "success" : "failure").build());
	}
}
