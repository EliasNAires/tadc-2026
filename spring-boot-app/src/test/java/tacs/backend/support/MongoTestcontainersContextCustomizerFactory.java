package tacs.backend.support;

import java.util.List;
import java.util.Locale;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;
import org.springframework.test.context.MergedContextConfiguration;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.testcontainers.mongodb.MongoDBContainer;

public class MongoTestcontainersContextCustomizerFactory implements ContextCustomizerFactory {

	@Override
	public ContextCustomizer createContextCustomizer(
		Class<?> testClass,
		List<ContextConfigurationAttributes> configAttributes
	) {
		if (!AnnotatedElementUtils.hasAnnotation(testClass, SpringBootTest.class)) {
			return null;
		}
		return new MongoTestcontainersContextCustomizer(testClass);
	}

	private record MongoTestcontainersContextCustomizer(Class<?> testClass) implements ContextCustomizer {

		@Override
		public void customizeContext(ConfigurableApplicationContext context, MergedContextConfiguration mergedConfig) {
			MongoDBContainer mongo = MongoTestcontainersHolder.container();
			String database = "pc_" + testClass.getSimpleName().replace("$", "_").toLowerCase(Locale.ROOT);
			String uri = mongo.getConnectionString();
			TestPropertySourceUtils.addInlinedPropertiesToEnvironment(
				context,
				"spring.mongodb.uri=" + uri,
				"MONGODB_URI=" + uri,
				"spring.mongodb.database=" + database,
				"spring.mongodb.representation.uuid=standard"
			);
		}
	}
}
