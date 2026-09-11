package tacs.backend.domain.port;

import java.util.List;
import java.util.Optional;

import tacs.backend.domain.model.WeatherObservation;
import tacs.backend.domain.model.WeatherSource;

public interface WeatherObservationRepository {

	WeatherObservation save(WeatherObservation observation);

	Optional<WeatherObservation> findById(String id);

	List<WeatherObservation> findByActivityId(String activityId);

	long count();

	long countBySource(WeatherSource source);
}
