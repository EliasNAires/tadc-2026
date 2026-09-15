package tacs.backend.deploy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;

import tacs.backend.BackendApplication;

class JwtProdSinSecretTest {

	@Test
	void jwtProdSinSecret_failsToStart() {
		assertThatThrownBy(() -> SpringApplication.run(
			BackendApplication.class,
			"--spring.main.web-application-type=none",
			"--spring.main.register-shutdown-hook=false",
			"--spring.profiles.active=prod",
			"--spring.docker.compose.enabled=false",
			"--MONGODB_URI=mongodb://127.0.0.1:27017/plancast",
			"--plancast.jwt.secret=${F016_UNSET_JWT}"
		)).isInstanceOf(Exception.class)
			.satisfies(ex -> assertThat(flatten(ex)).containsAnyOf(
				"F016_UNSET_JWT",
				"Could not resolve placeholder",
				"plancast.jwt.secret"
			));
	}

	private static String flatten(Throwable ex) {
		StringBuilder sb = new StringBuilder();
		for (Throwable c = ex; c != null; c = c.getCause()) {
			sb.append(c.getClass().getName()).append(':').append(c.getMessage()).append('\n');
		}
		return sb.toString();
	}
}
