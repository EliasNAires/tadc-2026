package tacs.backend.domain.model;

/**
 * Origen de una observación de clima. {@link #CACHE} no llama a un proveedor;
 * los demás identifican cuál adaptador respondió (F-008, F-030).
 */
public enum WeatherSource {
	CACHE,
	OPEN_METEO,
	OPENWEATHERMAP,
	VISUALCROSSING,
	LEGACY
}
