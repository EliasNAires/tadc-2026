package tacs.backend.domain.model;

import tacs.backend.domain.DomainException;

/**
 * Proveedor de clima que la aplicación usa para un usuario (F-029, entrega 4, historia 1).
 *
 * <p>La preferencia es del usuario, no de la actividad. {@link #CURRENT} es la cadena
 * Open-Meteo → OpenWeatherMap → Visual Crossing de F-008 con su caché; {@link #LEGACY} es el
 * binario heredado de F-028, inestable por diseño.
 *
 * <p>Valor inicial {@link #CURRENT} y documentos sin el campo leídos como {@link #CURRENT}
 * (ADR-048): usar el proveedor legacy es siempre un acto deliberado del usuario.
 */
public enum WeatherProviderPreference {
	CURRENT,
	LEGACY;

	/** Default de ADR-048; también el valor con el que se leen los documentos sin el campo. */
	public static final WeatherProviderPreference DEFAULT = CURRENT;

	public static WeatherProviderPreference parse(String raw) {
		if (raw == null || raw.isBlank()) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		try {
			return WeatherProviderPreference.valueOf(raw.trim());
		} catch (IllegalArgumentException ex) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
	}

	/** Resuelve la ausencia del campo en un documento de {@code users} (ADR-048). */
	public static WeatherProviderPreference orDefault(WeatherProviderPreference value) {
		return value == null ? DEFAULT : value;
	}
}
