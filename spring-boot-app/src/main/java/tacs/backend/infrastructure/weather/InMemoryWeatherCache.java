package tacs.backend.infrastructure.weather;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.port.WeatherCache;

@Component
@Primary
public class InMemoryWeatherCache implements WeatherCache {

	private static final Duration TTL = Duration.ofHours(1);

	private final Map<String, CacheEntry> entries = new ConcurrentHashMap<>();

	@Override
	public Optional<Forecast> get(String key) {
		CacheEntry entry = entries.get(key);
		if (entry == null) {
			return Optional.empty();
		}
		if (Instant.now().isAfter(entry.expiresAt())) {
			entries.remove(key, entry);
			return Optional.empty();
		}
		return Optional.of(entry.forecast());
	}

	@Override
	public void put(String key, Forecast forecast) {
		entries.put(key, new CacheEntry(forecast, Instant.now().plus(TTL)));
	}

	private record CacheEntry(Forecast forecast, Instant expiresAt) {
	}
}
