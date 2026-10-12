package tacs.backend.domain.model;

import java.util.Map;

/**
 * Conteo acumulado de observaciones de clima persistidas (ADR-046).
 * No baja cuando una observación vence por TTL.
 */
public record WeatherUsageCounters(long total, Map<WeatherSource, Long> bySource) {

	public WeatherUsageCounters {
		bySource = Map.copyOf(bySource);
	}

	public long countFor(WeatherSource source) {
		return bySource.getOrDefault(source, 0L);
	}
}
