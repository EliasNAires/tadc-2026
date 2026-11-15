package tacs.backend.application.telemetry;

import java.util.List;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.DoubleHistogram;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.Meter;

/**
 * Instrumentos de la búsqueda (F-037). Se crean una vez por cada {@link GlobalOpenTelemetry} vigente:
 * con el agente eso pasa una sola vez, y los tests pueden instalar un SDK en memoria aunque otra
 * búsqueda haya corrido antes con el no-op. Crearlos en cada registro pasaría por el lock del
 * registro de instrumentos del SDK en cada request.
 */
public final class SearchMetrics {
	private static final String OPERATION = "activities.search";
	private static final List<Double> BUCKETS = List.of(.005, .01, .025, .05, .1, .25, .5, 1., 2.5, 5., 10.);

	private record Instruments(
		OpenTelemetry owner,
		LongCounter requests,
		LongCounter completed,
		DoubleHistogram http,
		DoubleHistogram db
	) {
		static Instruments of(OpenTelemetry owner) {
			Meter meter = owner.getMeter("plancast.activities");
			return new Instruments(
				owner,
				meter.counterBuilder("plancast.search.http.requests").setUnit("{request}").build(),
				meter.counterBuilder("plancast.search.completed").setUnit("{search}").build(),
				histogram(meter, "plancast.search.http.duration"),
				histogram(meter, "plancast.search.db.duration")
			);
		}

		private static DoubleHistogram histogram(Meter meter, String name) {
			return meter.histogramBuilder(name).setUnit("s").setExplicitBucketBoundariesAdvice(BUCKETS).build();
		}
	}

	private static volatile Instruments instruments;

	private SearchMetrics() {}

	private static Instruments instruments() {
		OpenTelemetry current = GlobalOpenTelemetry.get();
		Instruments cached = instruments;
		if (cached == null || cached.owner() != current) {
			cached = Instruments.of(current);
			instruments = cached;
		}
		return cached;
	}

	public static void completed() {
		instruments().completed().add(1, Attributes.builder().put("operation", OPERATION).build());
	}

	public static void http(long start, boolean success) {
		var attributes = Attributes.builder().put("operation", OPERATION).put("method", "GET")
			.put("route", "/api/activities").put("outcome", success ? "success" : "failure").build();
		Instruments current = instruments();
		current.requests().add(1, attributes);
		current.http().record((System.nanoTime() - start) / 1e9, attributes);
	}

	public static void mongo(long start, boolean success) {
		instruments().db().record((System.nanoTime() - start) / 1e9, Attributes.builder()
			.put("operation", OPERATION)
			.put("collection", "activities").put("db_operation", "find")
			.put("outcome", success ? "success" : "failure").build());
	}
}
