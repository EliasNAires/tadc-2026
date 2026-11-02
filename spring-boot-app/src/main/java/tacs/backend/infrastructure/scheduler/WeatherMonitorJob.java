package tacs.backend.infrastructure.scheduler;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import tacs.backend.application.service.VotingService;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.WeatherEvaluationResult;
import tacs.backend.domain.model.WeatherObservation;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.VotingRepository;
import tacs.backend.domain.port.WeatherObservationRepository;
import tacs.backend.domain.port.WeatherProvider;
import tacs.backend.domain.service.WeatherEvaluator;
import tacs.backend.infrastructure.weather.Geohash;
import tacs.backend.infrastructure.weather.WeatherProviderException;

@Component
public class WeatherMonitorJob {

	private static final Logger log = LoggerFactory.getLogger(WeatherMonitorJob.class);

	private final ActivityRepository activityRepository;
	private final VotingRepository votingRepository;
	private final WeatherProvider weatherProvider;
	private final WeatherObservationRepository weatherObservationRepository;
	private final VotingService votingService;
	private final Clock clock;

	public WeatherMonitorJob(
		ActivityRepository activityRepository,
		VotingRepository votingRepository,
		@Qualifier("weatherProvider") WeatherProvider weatherProvider,
		WeatherObservationRepository weatherObservationRepository,
		VotingService votingService,
		Clock clock
	) {
		this.activityRepository = activityRepository;
		this.votingRepository = votingRepository;
		this.weatherProvider = weatherProvider;
		this.weatherObservationRepository = weatherObservationRepository;
		this.votingService = votingService;
		this.clock = clock;
	}

	@Scheduled(fixedDelayString = "${plancast.monitor.fixed-delay-ms:600000}")
	public void run() {
		Instant now = Instant.now(clock);
		List<Activity> candidates = new ArrayList<>();
		for (Activity activity : activityRepository.findAll()) {
			if (activity.getStatus() != ActivityStatus.CONFIRMADA
				&& activity.getStatus() != ActivityStatus.REPROGRAMADA) {
				continue;
			}
			if (activity.getWarningAnticipation() == null || activity.getScheduledAt() == null) {
				continue;
			}
			Instant windowStart = activity.getScheduledAt().minus(activity.getWarningAnticipation());
			if (now.isBefore(windowStart)) {
				continue;
			}
			if (votingRepository.findOpenByActivityId(activity.getId()).isPresent()) {
				continue;
			}
			candidates.add(activity);
		}

		Map<String, Forecast> forecastCache = new HashMap<>();
		for (Activity activity : candidates) {
			try {
				String cacheKey = Geohash.encode(activity.getLatitude(), activity.getLongitude(), 5)
					+ ":"
					+ activity.getScheduledAt().truncatedTo(ChronoUnit.HOURS);
				Forecast forecast = forecastCache.get(cacheKey);
				if (forecast == null) {
					Location location = new Location(
						activity.getLocationName(),
						activity.getLatitude(),
						activity.getLongitude()
					);
					forecast = weatherProvider.getForecast(location, activity.getScheduledAt());
					forecastCache.put(cacheKey, forecast);
				}
				else {
					forecast = new Forecast(
						forecast.forecastFor(),
						forecast.rainProbability(),
						forecast.temperature(),
						forecast.windSpeed(),
						WeatherSource.CACHE
					);
				}

				WeatherEvaluationResult evaluation = WeatherEvaluator.evaluate(forecast, activity);
				persistObservation(activity, forecast, evaluation, now);

				if (evaluation == WeatherEvaluationResult.UNFAVORABLE) {
					votingService.openVotingForUnfavorableWeather(activity);
				}
			}
			catch (WeatherProviderException ex) {
				log.warn(
					"Weather monitor skipped activity {}: providers failed ({})",
					activity.getExternalId(),
					ex.getMessage()
				);
			}
			catch (RuntimeException ex) {
				log.error("Weather monitor error for activity {}", activity.getExternalId(), ex);
			}
		}
	}

	private void persistObservation(
		Activity activity,
		Forecast forecast,
		WeatherEvaluationResult evaluation,
		Instant fetchedAt
	) {
		WeatherObservation observation = new WeatherObservation();
		observation.setActivityId(activity.getId());
		observation.setForecastFor(forecast.forecastFor());
		observation.setFetchedAt(fetchedAt);
		observation.setRainProbability(forecast.rainProbability());
		observation.setTemperature(forecast.temperature());
		observation.setWindSpeed(forecast.windSpeed());
		observation.setEvaluationResult(evaluation);
		observation.setSource(forecast.source());
		weatherObservationRepository.save(observation);
	}
}
