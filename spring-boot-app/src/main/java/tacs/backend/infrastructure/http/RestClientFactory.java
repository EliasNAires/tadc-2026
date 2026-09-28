package tacs.backend.infrastructure.http;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class RestClientFactory {

	private final Duration timeout;

	public RestClientFactory(@Value("${plancast.http.timeout:10s}") Duration timeout) {
		this.timeout = timeout;
	}

	public RestClient create(String baseUrl) {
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
