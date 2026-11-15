package tacs.backend.application.telemetry;

import java.util.List;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.DoubleHistogram;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.Meter;

public final class SearchMetrics {
	private static final Meter METER = GlobalOpenTelemetry.getMeter("plancast.activities");
	private static final String OPERATION = "activities.search";

	private SearchMetrics() {}

	private static DoubleHistogram histogram(String name) {
		return METER.histogramBuilder(name).setUnit("s")
			.setExplicitBucketBoundariesAdvice(List.of(.005, .01, .025, .05, .1, .25, .5, 1., 2.5, 5., 10.))
			.build();
	}

	private static final LongCounter REQUESTS =
		METER.counterBuilder("plancast.search.http.requests").setUnit("{request}").build();
	private static final LongCounter COMPLETED =
		METER.counterBuilder("plancast.search.completed").setUnit("{search}").build();
	private static final DoubleHistogram HTTP = histogram("plancast.search.http.duration");
	private static final DoubleHistogram DB = histogram("plancast.search.db.duration");

	public static void completed() {
		COMPLETED.add(1, Attributes.builder().put("operation", OPERATION).build());
	}

	public static void http(long start, boolean success) {
		var attributes = Attributes.builder().put("operation", OPERATION).put("method", "GET")
			.put("route", "/api/activities").put("outcome", success ? "success" : "failure").build();
		REQUESTS.add(1, attributes);
		HTTP.record((System.nanoTime() - start) / 1e9, attributes);
	}

	public static void mongo(long start, boolean success) {
		DB.record((System.nanoTime() - start) / 1e9, Attributes.builder().put("operation", OPERATION)
			.put("collection", "activities").put("db_operation", "find")
			.put("outcome", success ? "success" : "failure").build());
	}
}
