package tacs.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class BackendApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void contextLoads() throws Exception {
		Path root = Path.of("src/main/java/tacs/backend");
		assertThat(Files.isDirectory(root.resolve("api"))).isTrue();
		assertThat(Files.isDirectory(root.resolve("application"))).isTrue();
		assertThat(Files.isDirectory(root.resolve("domain"))).isTrue();
		assertThat(Files.isDirectory(root.resolve("infrastructure"))).isTrue();
		assertThat(Files.isDirectory(root.resolve("domain/port"))).isTrue();

		Path domain = root.resolve("domain");
		try (Stream<Path> files = Files.walk(domain)) {
			boolean importsSpringWeb = files
				.filter(p -> p.toString().endsWith(".java"))
				.anyMatch(p -> {
					try {
						return Files.readString(p).contains("org.springframework.web");
					} catch (Exception e) {
						throw new RuntimeException(e);
					}
				});
			assertThat(importsSpringWeb).isFalse();
		}
	}

	@Test
	void healthUp() throws Exception {
		mockMvc.perform(get("/actuator/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"));
	}

	@Test
	void denyAllUnprotected() throws Exception {
		mockMvc.perform(get("/api/activities"))
			.andExpect(status().isUnauthorized());
	}
}
