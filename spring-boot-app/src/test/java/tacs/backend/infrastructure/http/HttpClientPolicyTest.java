package tacs.backend.infrastructure.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import io.github.resilience4j.ratelimiter.RequestNotPermitted;

class HttpClientPolicyTest {

	@Test
	void retriesTransientFailuresAndThenGivesUp() {
		HttpClientPolicy policy = policy(3, 20, 50);
		AtomicInteger calls = new AtomicInteger();

		assertThatThrownBy(() -> policy.execute(() -> {
			calls.incrementAndGet();
			throw serverError();
		})).isInstanceOf(RestClientResponseException.class);

		assertThat(calls).hasValue(3);
	}

	@Test
	void doesNotRetryClientErrors() {
		HttpClientPolicy policy = policy(3, 20, 100);
		AtomicInteger calls = new AtomicInteger();

		assertThatThrownBy(() -> policy.execute(() -> {
			calls.incrementAndGet();
			throw new RestClientResponseException("bad", 400, "Bad Request", HttpHeaders.EMPTY, new byte[0], null);
		})).isInstanceOf(RestClientResponseException.class);

		assertThat(calls).hasValue(1);
	}

	@Test
	void openCircuitBreakerDoesNotCallAgain() {
		HttpClientPolicy policy = policy(1, 2, 100);
		AtomicInteger calls = new AtomicInteger();

		assertThatThrownBy(() -> policy.execute(() -> {
			calls.incrementAndGet();
			throw new RestClientException("down");
		})).isInstanceOf(RestClientException.class);
		assertThatThrownBy(() -> policy.execute(() -> {
			calls.incrementAndGet();
			throw new RestClientException("down");
		})).isInstanceOf(RestClientException.class);

		assertThatThrownBy(() -> policy.execute(() -> {
			calls.incrementAndGet();
			return "ok";
		})).isInstanceOf(RestClientException.class);

		assertThat(calls).hasValue(2);
	}

	@Test
	void rateLimiterRejectsWithoutCalling() {
		HttpClientPolicy policy = policy(1, 20, 1);

		assertThat(policy.execute(() -> "ok")).isEqualTo("ok");

		assertThatThrownBy(() -> policy.execute(() -> "again"))
			.isInstanceOf(RestClientException.class)
			.hasCauseInstanceOf(RequestNotPermitted.class);
	}

	private static HttpClientPolicy policy(int maxAttempts, int window, int limit) {
		return HttpClientPolicy.create("test", new HttpClientPolicy.Settings(
			Duration.ofMillis(50),
			maxAttempts,
			Duration.ofMillis(1),
			Duration.ofMillis(1),
			50f,
			window,
			window,
			Duration.ofSeconds(30),
			limit,
			Duration.ofHours(1)
		));
	}

	private static RestClientResponseException serverError() {
		return new RestClientResponseException("down", 500, "Internal Server Error", HttpHeaders.EMPTY, new byte[0], null);
	}
}
