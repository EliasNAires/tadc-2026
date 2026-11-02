package tacs.backend.domain.model;

public enum HttpClientAvailability {
	OK,
	DEGRADED,
	DOWN;

	public static HttpClientAvailability from(HttpCircuitState state) {
		return switch (state) {
			case CLOSED -> OK;
			case HALF_OPEN -> DEGRADED;
			case OPEN -> DOWN;
		};
	}
}
