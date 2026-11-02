package tacs.backend.infrastructure.http;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Una policy por nombre de cliente. El default es el de ADR-049; cada cliente
 * puede pisarlo con {@code plancast.http.clients.<nombre>.*}.
 */
@Component
public class HttpClientPolicyRegistry {

	public static final String OPEN_METEO = "open-meteo";
	public static final String OPEN_WEATHER_MAP = "openweathermap";
	public static final String VISUAL_CROSSING = "visualcrossing";
	public static final String LEGACY_WEATHER = "legacy-weather";
	public static final String TELEGRAM = "telegram";

	private final Environment environment;
	private final ConcurrentHashMap<String, HttpClientPolicy> policies = new ConcurrentHashMap<>();

	public HttpClientPolicyRegistry(Environment environment) {
		this.environment = environment;
	}

	public HttpClientPolicy policy(String clientName) {
		return policies.computeIfAbsent(clientName, this::create);
	}

	private HttpClientPolicy create(String clientName) {
		HttpClientPolicy.Settings settings = new HttpClientPolicy.Settings(
			duration(clientName, "timeout", Duration.ofSeconds(2)),
			integer(clientName, "retry.max-attempts", 3),
			duration(clientName, "retry.wait-duration", Duration.ofMillis(200)),
			duration(clientName, "retry.max-wait-duration", Duration.ofMillis(500)),
			floating(clientName, "circuit-breaker.failure-rate-threshold", 70f),
			integer(clientName, "circuit-breaker.sliding-window-size", 20),
			integer(clientName, "circuit-breaker.minimum-number-of-calls", 20),
			duration(clientName, "circuit-breaker.wait-duration-in-open-state", Duration.ofSeconds(30)),
			integer(clientName, "rate-limiter.limit-for-period", 5),
			duration(clientName, "rate-limiter.limit-refresh-period", Duration.ofSeconds(1))
		);
		return HttpClientPolicy.create(clientName, settings);
	}

	private Duration duration(String clientName, String key, Duration fallback) {
		Duration value = property(clientName, key, Duration.class);
		return value != null ? value : fallback;
	}

	private int integer(String clientName, String key, int fallback) {
		Integer value = property(clientName, key, Integer.class);
		return value != null ? value : fallback;
	}

	private float floating(String clientName, String key, float fallback) {
		Float value = property(clientName, key, Float.class);
		return value != null ? value : fallback;
	}

	private <T> T property(String clientName, String key, Class<T> type) {
		T specific = environment.getProperty("plancast.http.clients." + clientName + "." + key, type);
		if (specific != null) {
			return specific;
		}
		return environment.getProperty("plancast.http." + key, type);
	}
}
