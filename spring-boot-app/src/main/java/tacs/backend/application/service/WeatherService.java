package tacs.backend.application.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.User;
import tacs.backend.domain.model.WeatherEvaluationResult;
import tacs.backend.domain.model.WeatherObservation;
import tacs.backend.domain.model.WeatherProviderPreference;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.WeatherObservationRepository;
import tacs.backend.domain.port.WeatherProvider;
import tacs.backend.domain.service.WeatherEvaluator;
import tacs.backend.infrastructure.weather.LegacyForecastGateway;
import tacs.backend.infrastructure.weather.WeatherProviderException;

@Service
public class WeatherService {

	private final ActivityRepository activityRepository;
	private final WeatherProvider currentWeatherProvider;
	private final LegacyForecastGateway legacyForecastGateway;
	private final WeatherObservationRepository weatherObservationRepository;
	private final Clock clock;
	private final int forecastHorizonDays;

	public WeatherService(
		ActivityRepository activityRepository,
		@Qualifier("weatherProvider") WeatherProvider currentWeatherProvider,
		LegacyForecastGateway legacyForecastGateway,
		WeatherObservationRepository weatherObservationRepository,
		Clock clock,
		@Value("${plancast.weather.forecast-horizon-days:16}") int forecastHorizonDays
	) {
		this.activityRepository = activityRepository;
		this.currentWeatherProvider = currentWeatherProvider;
		this.legacyForecastGateway = legacyForecastGateway;
		this.weatherObservationRepository = weatherObservationRepository;
		this.clock = clock;
		this.forecastHorizonDays = forecastHorizonDays;
	}

	public WeatherResult getForecast(UUID activityExternalId, User user) {
		Activity activity = activityRepository.findByExternalId(activityExternalId)
			.orElseThrow(() -> new DomainException("ACTIVITY_NOT_FOUND", "No se encontró la actividad solicitada.", 404));

		Instant forecastFor = activity.getScheduledAt();
		Instant horizonLimit = Instant.now(clock).plus(forecastHorizonDays, ChronoUnit.DAYS);
		if (forecastFor.isAfter(horizonLimit)) {
			return WeatherResult.unavailable(activity.getExternalId(), forecastFor);
		}

		try {
			Location location = new Location(
				activity.getLocationName(),
				activity.getLatitude(),
				activity.getLongitude()
			);
			Forecast forecast = forecastFor(user, location, forecastFor);
			WeatherEvaluationResult evaluation = WeatherEvaluator.evaluate(forecast, activity);
			persistObservation(activity, forecast, evaluation);
			return new WeatherResult(
				activity.getExternalId(),
				forecast.forecastFor(),
				forecast.rainProbability(),
				forecast.temperature(),
				forecast.windSpeed(),
				evaluation
			);
		}
		catch (WeatherProviderException ex) {
			return WeatherResult.unavailable(activity.getExternalId(), forecastFor);
		}
	}

	private Forecast forecastFor(User user, Location location, Instant forecastFor) {
		if (WeatherProviderPreference.orDefault(user.getWeatherProvider()) != WeatherProviderPreference.LEGACY) {
			return currentWeatherProvider.getForecast(location, forecastFor);
		}
		try {
			return legacyForecastGateway.getForecast(user.getId(), location, forecastFor);
		}
		catch (WeatherProviderException ex) {
			return currentWeatherProvider.getForecast(location, forecastFor);
		}
	}

	private void persistObservation(Activity activity, Forecast forecast, WeatherEvaluationResult evaluation) {
		WeatherObservation observation = new WeatherObservation();
		observation.setActivityId(activity.getId());
		observation.setForecastFor(forecast.forecastFor());
		observation.setFetchedAt(Instant.now(clock));
		observation.setRainProbability(forecast.rainProbability());
		observation.setTemperature(forecast.temperature());
		observation.setWindSpeed(forecast.windSpeed());
		observation.setEvaluationResult(evaluation);
		observation.setSource(forecast.source());
		weatherObservationRepository.save(observation);
	}

	public record WeatherResult(
		UUID activityExternalId,
		Instant forecastFor,
		java.math.BigDecimal rainProbability,
		java.math.BigDecimal temperature,
		java.math.BigDecimal windSpeed,
		WeatherEvaluationResult evaluation
	) {
		static WeatherResult unavailable(UUID activityExternalId, Instant forecastFor) {
			return new WeatherResult(
				activityExternalId,
				forecastFor,
				null,
				null,
				null,
				WeatherEvaluationResult.UNAVAILABLE
			);
		}
	}
}
