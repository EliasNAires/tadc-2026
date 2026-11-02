package tacs.backend.infrastructure.http;

import java.time.Duration;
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

/**
 * Timeout, retry, circuit breaker y rate limit de un cliente HTTP saliente (ADR-049).
 * El timeout lo aplica el {@code RestClient}. Acá se cuentan las llamadas.
 */
public final class HttpClientPolicy {

	private final Duration timeout;
	private final CircuitBreaker circuitBreaker;
	private final Retry retry;
	private final RateLimiter rateLimiter;

	private HttpClientPolicy(Duration timeout, CircuitBreaker circuitBreaker, Retry retry, RateLimiter rateLimiter) {
		this.timeout = timeout;
		this.circuitBreaker = circuitBreaker;
		this.retry = retry;
		this.rateLimiter = rateLimiter;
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
		return new HttpClientPolicy(settings.timeout(), circuitBreaker, retry, rateLimiter);
	}

	public Duration timeout() {
		return timeout;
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
