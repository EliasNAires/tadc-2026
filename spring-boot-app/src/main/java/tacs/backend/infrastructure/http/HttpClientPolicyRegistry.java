package tacs.backend.infrastructure.http;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import tacs.backend.domain.model.HttpCircuitState;
import tacs.backend.domain.model.HttpClientMetric;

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

	public static final List<String> CLIENTS = List.of(
		OPEN_METEO,
		OPEN_WEATHER_MAP,
		VISUAL_CROSSING,
		LEGACY_WEATHER,
		TELEGRAM
	);

	private final Environment environment;
	private final ConcurrentHashMap<String, HttpClientPolicy> policies = new ConcurrentHashMap<>();
	private final List<BiConsumer<String, HttpCircuitState>> listeners = new CopyOnWriteArrayList<>();
	private final Object lock = new Object();

	public HttpClientPolicyRegistry(Environment environment) {
		this.environment = environment;
	}

	public HttpClientPolicy policy(String clientName) {
		synchronized (lock) {
			return policies.computeIfAbsent(clientName, this::create);
		}
	}

	public List<HttpClientMetric> snapshots() {
		return CLIENTS.stream().map(name -> policy(name).metric()).toList();
	}

	public void addStateListener(BiConsumer<String, HttpCircuitState> listener) {
		synchronized (lock) {
			listeners.add(listener);
			policies.forEach((name, policy) -> policy.onStateTransition(state -> listener.accept(name, state)));
		}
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
		HttpClientPolicy policy = HttpClientPolicy.create(clientName, settings);
		for (BiConsumer<String, HttpCircuitState> listener : listeners) {
			policy.onStateTransition(state -> listener.accept(clientName, state));
		}
		return policy;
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
