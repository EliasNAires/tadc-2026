package tacs.backend.support;

import java.util.stream.Stream;

import org.testcontainers.mongodb.MongoDBContainer;

/**
 * Contenedor Mongo compartido por los {@code @SpringBootTest}. Requiere Docker.
 */
public final class MongoTestcontainersHolder {

	private static final MongoDBContainer MONGO = createContainer();

	private MongoTestcontainersHolder() {
	}

	// Replica set: las transacciones de Mongo no corren en un standalone.
	// enableTestCommands habilita el failpoint failCommand para provocar fallos reales del driver (F-035, F-037).
	// Se suma al comando que arma withReplicaSet() para no repetir el nombre del replica set de Testcontainers.
	private static MongoDBContainer createContainer() {
		MongoDBContainer mongo = new MongoDBContainer("mongo:7.0").withReplicaSet();
		return mongo.withCommand(Stream.concat(
			Stream.of(mongo.getCommandParts()),
			Stream.of("--setParameter", "enableTestCommands=1")
		).toArray(String[]::new));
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
