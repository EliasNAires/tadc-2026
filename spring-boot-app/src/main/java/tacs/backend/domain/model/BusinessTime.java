package tacs.backend.domain.model;

import java.time.ZoneId;

/**
 * Zona horaria de negocio (ADR-047). Los valores de reloj (horarios permitidos,
 * días de calendario, "hoy") se interpretan en esta zona; los instantes siguen en UTC.
 */
public final class BusinessTime {

	public static final ZoneId ZONE = ZoneId.of("America/Argentina/Buenos_Aires");

	private BusinessTime() {
	}
}
