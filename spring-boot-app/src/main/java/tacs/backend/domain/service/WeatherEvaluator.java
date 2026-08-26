package tacs.backend.domain.service;

import java.math.BigDecimal;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.WeatherEvaluationResult;

public final class WeatherEvaluator {

	private WeatherEvaluator() {
	}

	public static WeatherEvaluationResult evaluate(Forecast forecast, Activity activity) {
		if (forecast == null
			|| forecast.rainProbability() == null
			|| forecast.temperature() == null
			|| forecast.windSpeed() == null) {
			return WeatherEvaluationResult.UNAVAILABLE;
		}

		if (exceeds(forecast.rainProbability(), activity.getMaxRainProbability())
			|| forecast.temperature().compareTo(activity.getMinTemperature()) < 0
			|| forecast.temperature().compareTo(activity.getMaxTemperature()) > 0
			|| exceeds(forecast.windSpeed(), activity.getMaxWindSpeed())) {
			return WeatherEvaluationResult.UNFAVORABLE;
		}

		return WeatherEvaluationResult.ACCEPTABLE;
	}

	private static boolean exceeds(BigDecimal value, BigDecimal max) {
		return max != null && value.compareTo(max) > 0;
	}
}
