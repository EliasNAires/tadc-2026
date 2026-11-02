package tacs.backend.domain.port;

public interface WeatherCacheStats {

	double currentHitRatio();

	double legacyHitRatio();
}
