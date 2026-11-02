package tacs.backend.application.service;

import tacs.backend.domain.model.HttpCircuitState;
import tacs.backend.domain.model.HttpClientAvailability;

public record HttpClientStatistics(
	String name,
	HttpCircuitState circuitBreaker,
	HttpClientAvailability status,
	long errors
) {
}
