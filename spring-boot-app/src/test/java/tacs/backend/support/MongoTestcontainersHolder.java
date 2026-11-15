package tacs.backend.support;

import org.testcontainers.mongodb.MongoDBContainer;

/**
 * Contenedor Mongo compartido por los {@code @SpringBootTest}. Requiere Docker.
 */
public final class MongoTestcontainersHolder {

	// Replica set: las transacciones de Mongo no corren en un standalone.
	// enableTestCommands habilita el failpoint failCommand para provocar fallos reales del driver (F-035, F-037).
	private static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0")
		.withReplicaSet()
		.withCommand("--replSet", "docker-rs", "--setParameter", "enableTestCommands=1");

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
