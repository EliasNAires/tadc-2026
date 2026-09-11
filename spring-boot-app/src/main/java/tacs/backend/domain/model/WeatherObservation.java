package tacs.backend.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public class WeatherObservation {

	private String id;
	private String activityId;
	private Instant forecastFor;
	private Instant fetchedAt;
	private BigDecimal rainProbability;
	private BigDecimal temperature;
	private BigDecimal windSpeed;
	private WeatherEvaluationResult evaluationResult;
	private WeatherSource source;

	public WeatherObservation() {
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getActivityId() {
		return activityId;
	}

	public void setActivityId(String activityId) {
		this.activityId = activityId;
	}

	public Instant getForecastFor() {
		return forecastFor;
	}

	public void setForecastFor(Instant forecastFor) {
		this.forecastFor = forecastFor;
	}

	public Instant getFetchedAt() {
		return fetchedAt;
	}

	public void setFetchedAt(Instant fetchedAt) {
		this.fetchedAt = fetchedAt;
	}

	public BigDecimal getRainProbability() {
		return rainProbability;
	}

	public void setRainProbability(BigDecimal rainProbability) {
		this.rainProbability = rainProbability;
	}

	public BigDecimal getTemperature() {
		return temperature;
	}

	public void setTemperature(BigDecimal temperature) {
		this.temperature = temperature;
	}

	public BigDecimal getWindSpeed() {
		return windSpeed;
	}

	public void setWindSpeed(BigDecimal windSpeed) {
		this.windSpeed = windSpeed;
	}

	public WeatherEvaluationResult getEvaluationResult() {
		return evaluationResult;
	}

	public void setEvaluationResult(WeatherEvaluationResult evaluationResult) {
		this.evaluationResult = evaluationResult;
	}

	public WeatherSource getSource() {
		return source;
	}

	public void setSource(WeatherSource source) {
		this.source = source;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof WeatherObservation that)) {
			return false;
		}
		return Objects.equals(id, that.id);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id);
	}
}
