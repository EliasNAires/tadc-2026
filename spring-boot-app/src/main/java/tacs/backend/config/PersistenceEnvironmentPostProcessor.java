package tacs.backend.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * When {@code plancast.persistence} is {@code memory} (default), excludes Mongo
 * auto-configuration and disables Mongo health so {@code /actuator/health} stays UP
 * without a running MongoDB. F-011.
 */
public class PersistenceEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

	static final String PROPERTY_SOURCE_NAME = "plancastPersistenceExclusions";

	private static final List<String> MONGO_AUTO_CONFIGS = List.of(
		"org.springframework.boot.mongodb.autoconfigure.MongoAutoConfiguration",
		"org.springframework.boot.mongodb.autoconfigure.MongoReactiveAutoConfiguration",
		"org.springframework.boot.mongodb.autoconfigure.health.MongoHealthContributorAutoConfiguration",
		"org.springframework.boot.mongodb.autoconfigure.health.MongoReactiveHealthContributorAutoConfiguration",
		"org.springframework.boot.mongodb.autoconfigure.metrics.MongoMetricsAutoConfiguration",
		"org.springframework.boot.data.mongodb.autoconfigure.DataMongoAutoConfiguration",
		"org.springframework.boot.data.mongodb.autoconfigure.DataMongoReactiveAutoConfiguration",
		"org.springframework.boot.data.mongodb.autoconfigure.DataMongoRepositoriesAutoConfiguration",
		"org.springframework.boot.data.mongodb.autoconfigure.DataMongoReactiveRepositoriesAutoConfiguration"
	);

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
		String persistence = environment.getProperty("plancast.persistence", "memory");
		if ("mongodb".equalsIgnoreCase(persistence)) {
			return;
		}

		Set<String> excludes = new LinkedHashSet<>();
		String existing = environment.getProperty("spring.autoconfigure.exclude");
		if (existing != null && !existing.isBlank()) {
			Arrays.stream(existing.split(","))
				.map(String::trim)
				.filter(s -> !s.isEmpty())
				.forEach(excludes::add);
		}
		excludes.addAll(MONGO_AUTO_CONFIGS);

		environment.getPropertySources().addFirst(new MapPropertySource(
			PROPERTY_SOURCE_NAME,
			Map.of(
				"spring.autoconfigure.exclude", String.join(",", new ArrayList<>(excludes)),
				"management.health.mongodb.enabled", "false"
			)
		));
	}

	@Override
	public int getOrder() {
		return Ordered.LOWEST_PRECEDENCE;
	}
}
