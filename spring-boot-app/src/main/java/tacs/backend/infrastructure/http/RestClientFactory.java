package tacs.backend.infrastructure.http;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class RestClientFactory {

	private final HttpClientPolicyRegistry policies;
	private final Duration fixedTimeout;

	@Autowired
	public RestClientFactory(HttpClientPolicyRegistry policies) {
		this.policies = policies;
		this.fixedTimeout = null;
	}

	/** Arma un cliente con un timeout fijo y sin policy. Lo usan los tests del socket. */
	public RestClientFactory(Duration timeout) {
		this.policies = null;
		this.fixedTimeout = timeout;
	}

	public RestClient create(String baseUrl) {
		return build(baseUrl, fixedTimeout != null ? fixedTimeout : policies.policy(HttpClientPolicyRegistry.OPEN_METEO).timeout());
	}

	public OutboundHttp outbound(String clientName, String baseUrl) {
		if (policies == null) {
			return OutboundHttp.direct(build(baseUrl, fixedTimeout));
		}
		HttpClientPolicy policy = policies.policy(clientName);
		return OutboundHttp.resilient(build(baseUrl, policy.timeout()), policy);
	}

	private static RestClient build(String baseUrl, Duration timeout) {
		HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(timeout)
			.build();
		JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
		factory.setReadTimeout(timeout);
		return RestClient.builder()
			.baseUrl(baseUrl)
			.requestFactory(factory)
			.build();
	}
}
