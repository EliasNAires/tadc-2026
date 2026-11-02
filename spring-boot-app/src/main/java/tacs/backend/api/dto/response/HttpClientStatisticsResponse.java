package tacs.backend.api.dto.response;

import tacs.backend.domain.model.HttpCircuitState;
import tacs.backend.domain.model.HttpClientAvailability;

public record HttpClientStatisticsResponse(
	String name,
	HttpCircuitState circuitBreaker,
	HttpClientAvailability status,
	long errors
) {
}
