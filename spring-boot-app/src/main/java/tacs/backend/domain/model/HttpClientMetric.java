package tacs.backend.domain.model;

public record HttpClientMetric(String name, HttpCircuitState circuitBreaker, long errors) {
}
