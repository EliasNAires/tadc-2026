package tacs.backend.domain.port;

import java.util.List;
import java.util.Optional;

import tacs.backend.domain.model.WeatherObservation;
import tacs.backend.domain.model.WeatherUsageCounters;

public interface WeatherObservationRepository {

	/** Persiste la observación e incrementa {@link WeatherUsageCounters} (total y su {@code source}). */
	WeatherObservation save(WeatherObservation observation);

	WeatherUsageCounters getUsageCounters();

	Optional<WeatherObservation> findById(String id);

	List<WeatherObservation> findByActivityId(String activityId);
}
