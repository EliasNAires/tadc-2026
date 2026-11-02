package tacs.backend.domain.port;

import java.util.Optional;

import tacs.backend.domain.model.Forecast;

public interface WeatherCache {

	Optional<Forecast> get(String key);

	void put(String key, Forecast forecast);

	long hitCount();

	long missCount();
}
