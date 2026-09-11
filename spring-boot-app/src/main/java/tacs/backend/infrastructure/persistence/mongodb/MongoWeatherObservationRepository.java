package tacs.backend.infrastructure.persistence.mongodb;

import java.util.List;
import java.util.Optional;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import tacs.backend.domain.model.WeatherObservation;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.port.WeatherObservationRepository;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "mongodb")
public class MongoWeatherObservationRepository implements WeatherObservationRepository {

	private final SpringDataWeatherObservationMongoRepository springData;

	public MongoWeatherObservationRepository(SpringDataWeatherObservationMongoRepository springData) {
		this.springData = springData;
	}

	@Override
	public WeatherObservation save(WeatherObservation observation) {
		WeatherObservationDocument saved = springData.save(DocumentMapper.toDocument(observation));
		return DocumentMapper.toDomain(saved);
	}

	@Override
	public Optional<WeatherObservation> findById(String id) {
		return springData.findById(DocumentMapper.toObjectId(id)).map(DocumentMapper::toDomain);
	}

	@Override
	public List<WeatherObservation> findByActivityId(String activityId) {
		return springData.findByActivityId(activityId).stream()
			.map(DocumentMapper::toDomain)
			.toList();
	}

	@Override
	public long count() {
		return springData.count();
	}

	@Override
	public long countBySource(WeatherSource source) {
		return springData.countBySource(source);
	}
}
