package tacs.backend.infrastructure.http;

import java.util.List;

import org.springframework.stereotype.Component;

import tacs.backend.domain.model.HttpClientMetric;
import tacs.backend.domain.port.HttpClientMetrics;

@Component
public class Resilience4jHttpClientMetrics implements HttpClientMetrics {

	private final HttpClientPolicyRegistry registry;

	public Resilience4jHttpClientMetrics(HttpClientPolicyRegistry registry) {
		this.registry = registry;
	}

	@Override
	public List<HttpClientMetric> list() {
		return registry.snapshots();
	}
}
