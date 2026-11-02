package tacs.backend.infrastructure.http;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import tacs.backend.domain.model.HttpCircuitState;
import tacs.backend.domain.model.HttpClientMetric;

/**
 * Timeout, retry, circuit breaker y rate limit de un cliente HTTP saliente (ADR-049).
 * El timeout lo aplica el {@code RestClient}. Acá se cuentan las llamadas.
 */
public final class HttpClientPolicy {

	private final String name;
	private final Duration timeout;
	private final CircuitBreaker circuitBreaker;
	private final Retry retry;
	private final RateLimiter rateLimiter;
	private final AtomicLong errors = new AtomicLong();

	private HttpClientPolicy(
		String name,
		Duration timeout,
		CircuitBreaker circuitBreaker,
		Retry retry,
		RateLimiter rateLimiter
	) {
		this.name = name;
		this.timeout = timeout;
		this.circuitBreaker = circuitBreaker;
		this.retry = retry;
		this.rateLimiter = rateLimiter;
		circuitBreaker.getEventPublisher().onError(event -> errors.incrementAndGet());
	}

	public static HttpClientPolicy create(String name, Settings settings) {
		int window = Math.max(1, settings.slidingWindowSize());
		int minimumCalls = Math.min(Math.max(1, settings.minimumNumberOfCalls()), window);
		CircuitBreaker circuitBreaker = CircuitBreaker.of(name, CircuitBreakerConfig.custom()
			.failureRateThreshold(settings.failureRateThreshold())
			.slidingWindowSize(window)
			.minimumNumberOfCalls(minimumCalls)
			.waitDurationInOpenState(settings.waitDurationInOpenState())
			.slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
			.recordException(HttpClientPolicy::isTransient)
			.ignoreException(HttpClientPolicy::isIgnored)
			.build());
		Retry retry = Retry.of(name, RetryConfig.custom()
			.maxAttempts(Math.max(1, settings.maxAttempts()))
			.intervalFunction(IntervalFunction.ofExponentialRandomBackoff(
				settings.waitDuration(),
				2.0d,
				0.5d,
				settings.maxWaitDuration()
			))
			.retryOnException(HttpClientPolicy::isTransient)
			.build());
		RateLimiter rateLimiter = RateLimiter.of(name, RateLimiterConfig.custom()
			.limitForPeriod(Math.max(1, settings.limitForPeriod()))
			.limitRefreshPeriod(settings.limitRefreshPeriod())
			.timeoutDuration(Duration.ZERO)
			.build());
		return new HttpClientPolicy(name, settings.timeout(), circuitBreaker, retry, rateLimiter);
	}

	public Duration timeout() {
		return timeout;
	}

	public HttpClientMetric metric() {
		HttpCircuitState state = map(circuitBreaker.getState());
		if (state == null) {
			state = HttpCircuitState.CLOSED;
		}
		return new HttpClientMetric(name, state, errors.get());
	}

	public void onStateTransition(Consumer<HttpCircuitState> listener) {
		circuitBreaker.getEventPublisher().onStateTransition(event -> {
			HttpCircuitState state = map(event.getStateTransition().getToState());
			if (state != null) {
				listener.accept(state);
			}
		});
	}

	public <T> T execute(Supplier<T> call) {
		Supplier<T> decorated = Retry.decorateSupplier(retry,
			CircuitBreaker.decorateSupplier(circuitBreaker,
				RateLimiter.decorateSupplier(rateLimiter, call)));
		try {
			return decorated.get();
		}
		catch (CallNotPermittedException | RequestNotPermitted ex) {
			throw new RestClientException(ex.getMessage(), ex);
		}
	}

	/**
	 * Cuelgue, conexión rechazada, HTTP 5xx y cuerpo que no parsea.
	 * Un 4xx ya clasificado no se reintenta ni abre el breaker.
	 */
	static boolean isTransient(Throwable throwable) {
		Throwable ex = unwrap(throwable);
		if (ex instanceof RestClientResponseException response) {
			return response.getStatusCode().is5xxServerError();
		}
		if (isIgnored(ex)) {
			return false;
		}
		return ex instanceof RestClientException;
	}

	static boolean isIgnored(Throwable throwable) {
		Throwable ex = unwrap(throwable);
		if (ex instanceof CallNotPermittedException || ex instanceof RequestNotPermitted) {
			return true;
		}
		return ex instanceof RestClientResponseException response && response.getStatusCode().is4xxClientError();
	}

	private static HttpCircuitState map(CircuitBreaker.State state) {
		return switch (state) {
			case CLOSED -> HttpCircuitState.CLOSED;
			case OPEN -> HttpCircuitState.OPEN;
			case HALF_OPEN -> HttpCircuitState.HALF_OPEN;
			default -> null;
		};
	}

	private static Throwable unwrap(Throwable throwable) {
		Throwable current = throwable;
		while (current.getCause() != null && current.getCause() != current
			&& !(current instanceof RestClientException)
			&& !(current instanceof CallNotPermittedException)
			&& !(current instanceof RequestNotPermitted)) {
			current = current.getCause();
		}
		return current;
	}

	public record Settings(
		Duration timeout,
		int maxAttempts,
		Duration waitDuration,
		Duration maxWaitDuration,
		float failureRateThreshold,
		int slidingWindowSize,
		int minimumNumberOfCalls,
		Duration waitDurationInOpenState,
		int limitForPeriod,
		Duration limitRefreshPeriod
	) {
	}
}
