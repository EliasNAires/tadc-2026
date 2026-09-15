package tacs.backend.support;

import org.testcontainers.mongodb.MongoDBContainer;

/**
 * Contenedor Mongo compartido por los {@code @SpringBootTest}. Requiere Docker.
 */
public final class MongoTestcontainersHolder {

	private static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");

	private MongoTestcontainersHolder() {
	}

	public static MongoDBContainer container() {
		if (!MONGO.isRunning()) {
			try {
				MONGO.start();
			}
			catch (IllegalStateException ex) {
				throw new IllegalStateException(
					"Los tests de integración requieren Docker con MongoDB (Testcontainers).",
					ex
				);
			}
		}
		return MONGO;
	}
}
