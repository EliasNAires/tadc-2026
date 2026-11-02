package tacs.backend.api.dto.response;

import java.time.Instant;

import tacs.backend.domain.model.HttpCircuitState;
import tacs.backend.domain.model.HttpClientAvailability;

public record HttpClientStatusPointResponse(
	Instant at,
	String client,
	HttpCircuitState circuitBreaker,
	HttpClientAvailability status
) {
}
