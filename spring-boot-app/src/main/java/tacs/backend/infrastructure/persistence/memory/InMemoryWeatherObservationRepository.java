package tacs.backend.infrastructure.persistence.memory;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import tacs.backend.domain.model.WeatherObservation;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.port.WeatherObservationRepository;
import tacs.backend.infrastructure.persistence.IdGenerator;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryWeatherObservationRepository implements WeatherObservationRepository {

	private final Map<String, WeatherObservation> byId = new ConcurrentHashMap<>();

	@Override
	public WeatherObservation save(WeatherObservation observation) {
		if (observation.getId() == null) {
			observation.setId(IdGenerator.newInternalId());
		}
		byId.put(observation.getId(), observation);
		return observation;
	}

	@Override
	public Optional<WeatherObservation> findById(String id) {
		return Optional.ofNullable(byId.get(id));
	}

	@Override
	public List<WeatherObservation> findByActivityId(String activityId) {
		return byId.values().stream()
			.filter(observation -> activityId.equals(observation.getActivityId()))
			.toList();
	}

	@Override
	public long count() {
		return byId.size();
	}

	@Override
	public long countBySource(WeatherSource source) {
		return byId.values().stream()
			.filter(observation -> observation.getSource() == source)
			.count();
	}
}
