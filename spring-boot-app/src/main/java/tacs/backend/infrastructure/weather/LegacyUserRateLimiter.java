package tacs.backend.infrastructure.weather;

import java.time.Duration;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;

/** Cupo de consultas legacy por usuario, antes de llamar al binario (ADR-049). */
@Component
public class LegacyUserRateLimiter {

	private final RateLimiterRegistry registry;

	public LegacyUserRateLimiter(
		@Value("${plancast.weather.legacy.per-user-limit:10}") int limitForPeriod,
		@Value("${plancast.weather.legacy.per-user-refresh-period:1m}") Duration refreshPeriod
	) {
		RateLimiterConfig config = RateLimiterConfig.custom()
			.limitForPeriod(Math.max(1, limitForPeriod))
			.limitRefreshPeriod(refreshPeriod)
			.timeoutDuration(Duration.ZERO)
			.build();
		this.registry = RateLimiterRegistry.of(config);
	}

	public boolean tryAcquire(UUID userId) {
		RateLimiter limiter = registry.rateLimiter(userId.toString());
		return limiter.acquirePermission();
	}
}
