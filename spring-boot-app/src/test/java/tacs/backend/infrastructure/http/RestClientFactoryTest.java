package tacs.backend.infrastructure.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;

class RestClientFactoryTest {

	@Test
	void create_aplicaTimeoutYFallaRapidoContraHostInalcanzable() {
		var client = new RestClientFactory(Duration.ofMillis(200)).create("http://192.0.2.1");
		long start = System.nanoTime();

		assertThatThrownBy(() -> client.get().uri("/").retrieve().toBodilessEntity())
			.isInstanceOf(RestClientException.class);

		long elapsedMs = Duration.ofNanos(System.nanoTime() - start).toMillis();
		assertThat(elapsedMs)
			.as("el connect timeout debería abortar mucho antes que el default de TCP")
			.isLessThan(2000);
	}
}
