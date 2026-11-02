package tacs.backend.infrastructure.http;

import java.util.function.Function;

import org.springframework.web.client.RestClient;

/** Cliente saliente. La policy es la de ese nombre; los tests pueden ir directo. */
public final class OutboundHttp {

	private final RestClient restClient;
	private final HttpClientPolicy policy;

	private OutboundHttp(RestClient restClient, HttpClientPolicy policy) {
		this.restClient = restClient;
		this.policy = policy;
	}

	public static OutboundHttp direct(RestClient restClient) {
		return new OutboundHttp(restClient, null);
	}

	static OutboundHttp resilient(RestClient restClient, HttpClientPolicy policy) {
		return new OutboundHttp(restClient, policy);
	}

	public <T> T execute(Function<RestClient, T> call) {
		if (policy == null) {
			return call.apply(restClient);
		}
		return policy.execute(() -> call.apply(restClient));
	}
}
