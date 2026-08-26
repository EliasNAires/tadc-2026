package tacs.backend.infrastructure.persistence;

import java.util.UUID;

public final class IdGenerator {

	private IdGenerator() {
	}

	public static String newInternalId() {
		return UUID.randomUUID().toString();
	}

	public static UUID newExternalId() {
		return UUID.randomUUID();
	}
}
