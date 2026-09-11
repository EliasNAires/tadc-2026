package tacs.backend.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.WeatherEvaluationResult;
import tacs.backend.domain.model.WeatherSource;

class WeatherEvaluatorTest {

	@Test
	void evaluate_acceptable() {
		Activity activity = rules(40, 10, 35, 40);
		Forecast forecast = new Forecast(Instant.now(), BigDecimal.valueOf(20), BigDecimal.valueOf(22), BigDecimal.valueOf(10), WeatherSource.OPEN_METEO);
		assertThat(WeatherEvaluator.evaluate(forecast, activity)).isEqualTo(WeatherEvaluationResult.ACCEPTABLE);
	}

	@Test
	void evaluate_unfavorableRain() {
		Activity activity = rules(40, 10, 35, 40);
		Forecast forecast = new Forecast(Instant.now(), BigDecimal.valueOf(55), BigDecimal.valueOf(22), BigDecimal.valueOf(10), WeatherSource.OPEN_METEO);
		assertThat(WeatherEvaluator.evaluate(forecast, activity)).isEqualTo(WeatherEvaluationResult.UNFAVORABLE);
	}

	@Test
	void evaluate_unavailableWhenNull() {
		assertThat(WeatherEvaluator.evaluate(null, rules(40, 10, 35, 40)))
			.isEqualTo(WeatherEvaluationResult.UNAVAILABLE);
	}

	private static Activity rules(int maxRain, int minTemp, int maxTemp, int maxWind) {
		Activity activity = new Activity();
		activity.setMaxRainProbability(BigDecimal.valueOf(maxRain));
		activity.setMinTemperature(BigDecimal.valueOf(minTemp));
		activity.setMaxTemperature(BigDecimal.valueOf(maxTemp));
		activity.setMaxWindSpeed(BigDecimal.valueOf(maxWind));
		return activity;
	}
}
