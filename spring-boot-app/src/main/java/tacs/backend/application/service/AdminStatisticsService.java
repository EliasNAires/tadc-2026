package tacs.backend.application.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.model.BusinessTime;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.model.WeatherUsageCounters;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.NotificationRepository;
import tacs.backend.domain.port.UserRepository;
import tacs.backend.domain.port.WeatherObservationRepository;

@Service
public class AdminStatisticsService {

	private final ActivityRepository activityRepository;
	private final UserRepository userRepository;
	private final NotificationRepository notificationRepository;
	private final WeatherObservationRepository weatherObservationRepository;
	private final Clock clock;

	public AdminStatisticsService(
		ActivityRepository activityRepository,
		UserRepository userRepository,
		NotificationRepository notificationRepository,
		WeatherObservationRepository weatherObservationRepository,
		Clock clock
	) {
		this.activityRepository = activityRepository;
		this.userRepository = userRepository;
		this.notificationRepository = notificationRepository;
		this.weatherObservationRepository = weatherObservationRepository;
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

		return new AdminStatistics(
			activityRepository.count(),
			activityRepository.countActiveOnDay(today),
			userRepository.count(),
			activityRepository.countRescheduledSince(sevenDaysAgo),
			byStatus,
			weatherTotal,
			Math.max(0, weatherTotal - weatherFromProviders),
			weatherByProvider,
			notificationRepository.count()
		);
	}
}
