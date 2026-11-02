package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "httpClientStatusPoints")
public class HttpClientStatusPointDocument {

	@Id
	private String id;
	private Instant at;
	private String client;
	private String circuitBreaker;

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public Instant getAt() {
		return at;
	}

	public void setAt(Instant at) {
		this.at = at;
	}

	public String getClient() {
		return client;
	}

	public void setClient(String client) {
		this.client = client;
	}

	public String getCircuitBreaker() {
		return circuitBreaker;
	}

	public void setCircuitBreaker(String circuitBreaker) {
		this.circuitBreaker = circuitBreaker;
	}
}
