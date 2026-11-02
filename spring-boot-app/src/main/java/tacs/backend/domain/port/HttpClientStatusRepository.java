package tacs.backend.domain.port;

import java.time.Instant;
import java.util.List;

import tacs.backend.domain.model.HttpCircuitState;
import tacs.backend.domain.model.HttpClientStatusPoint;

public interface HttpClientStatusRepository {

	void append(Instant at, String client, HttpCircuitState circuitBreaker);

	List<HttpClientStatusPoint> findBetween(Instant from, Instant to);
}
