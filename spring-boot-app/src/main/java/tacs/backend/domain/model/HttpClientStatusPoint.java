package tacs.backend.domain.model;

import java.time.Instant;

public record HttpClientStatusPoint(Instant at, String client, HttpCircuitState circuitBreaker) {
}
