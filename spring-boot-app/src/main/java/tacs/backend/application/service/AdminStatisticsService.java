package tacs.backend.application.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.model.BusinessTime;
import tacs.backend.domain.model.HttpClientAvailability;
import tacs.backend.domain.model.HttpClientMetric;
import tacs.backend.domain.model.HttpClientStatusPoint;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.model.WeatherUsageCounters;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.HttpClientMetrics;
import tacs.backend.domain.port.HttpClientStatusRepository;
import tacs.backend.domain.port.NotificationRepository;
import tacs.backend.domain.port.UserRepository;
import tacs.backend.domain.port.WeatherCacheStats;
import tacs.backend.domain.port.WeatherObservationRepository;

@Service
public class AdminStatisticsService {

	private final ActivityRepository activityRepository;
	private final UserRepository userRepository;
	private final NotificationRepository notificationRepository;
	private final WeatherObservationRepository weatherObservationRepository;
	private final HttpClientMetrics httpClientMetrics;
	private final WeatherCacheStats weatherCacheStats;
	private final HttpClientStatusRepository httpClientStatusRepository;
	private final Clock clock;

	public AdminStatisticsService(
		ActivityRepository activityRepository,
		UserRepository userRepository,
		NotificationRepository notificationRepository,
		WeatherObservationRepository weatherObservationRepository,
		HttpClientMetrics httpClientMetrics,
		WeatherCacheStats weatherCacheStats,
		HttpClientStatusRepository httpClientStatusRepository,
		Clock clock
	) {
		this.activityRepository = activityRepository;
		this.userRepository = userRepository;
		this.notificationRepository = notificationRepository;
		this.weatherObservationRepository = weatherObservationRepository;
		this.httpClientMetrics = httpClientMetrics;
		this.weatherCacheStats = weatherCacheStats;
		this.httpClientStatusRepository = httpClientStatusRepository;
		this.clock = clock;
	}

	public AdminStatistics get() {
		Instant now = Instant.now(clock);
		LocalDate today = now.atZone(BusinessTime.ZONE).toLocalDate();
		Instant sevenDaysAgo = now.minus(7, ChronoUnit.DAYS);

		Map<ActivityStatus, Long> grouped = activityRepository.countGroupedByStatus();
		Map<ActivityStatus, Long> byStatus = new LinkedHashMap<>();
		for (ActivityStatus status : ActivityStatus.values()) {
			byStatus.put(status, grouped.getOrDefault(status, 0L));
		}

		WeatherUsageCounters weatherCounters = weatherObservationRepository.getUsageCounters();
		long weatherTotal = weatherCounters.total();
		Map<WeatherSource, Long> weatherByProvider = new LinkedHashMap<>();
		long weatherFromProviders = 0;
		for (WeatherSource source : List.of(
			WeatherSource.OPEN_METEO,
			WeatherSource.OPENWEATHERMAP,
			WeatherSource.VISUALCROSSING,
			WeatherSource.LEGACY
		)) {
			long count = weatherCounters.countFor(source);
			weatherByProvider.put(source, count);
			weatherFromProviders += count;
		}

		List<HttpClientStatistics> httpClients = httpClientMetrics.list().stream()
			.map(AdminStatisticsService::toClientStatistics)
			.toList();

		return new AdminStatistics(
			activityRepository.count(),
			activityRepository.countActiveOnDay(today),
			userRepository.count(),
			activityRepository.countRescheduledSince(sevenDaysAgo),
			byStatus,
			weatherTotal,
			Math.max(0, weatherTotal - weatherFromProviders),
			weatherByProvider,
			notificationRepository.count(),
			httpClients,
			weatherCacheStats.currentHitRatio(),
			weatherCacheStats.legacyHitRatio()
		);
	}

	public List<HttpClientStatusPoint> history(String fromRaw, String toRaw) {
		Instant now = Instant.now(clock);
		Instant from = parseInstant(fromRaw, now.minus(24, ChronoUnit.HOURS));
		Instant to = parseInstant(toRaw, now);
		if (from.isAfter(to)) {
			throw invalidRange();
		}
		return httpClientStatusRepository.findBetween(from, to);
	}

	private static HttpClientStatistics toClientStatistics(HttpClientMetric metric) {
		return new HttpClientStatistics(
			metric.name(),
			metric.circuitBreaker(),
			HttpClientAvailability.from(metric.circuitBreaker()),
			metric.errors()
		);
	}

	private static Instant parseInstant(String raw, Instant fallback) {
		if (raw == null || raw.isBlank()) {
			return fallback;
		}
		try {
			return Instant.parse(raw);
		}
		catch (DateTimeParseException ex) {
			throw invalidRange();
		}
	}

	private static DomainException invalidRange() {
		return new DomainException(
			"INVALID_QUERY_PARAMETER",
			"Uno o más parámetros de búsqueda son inválidos.",
			400
		);
	}
}
