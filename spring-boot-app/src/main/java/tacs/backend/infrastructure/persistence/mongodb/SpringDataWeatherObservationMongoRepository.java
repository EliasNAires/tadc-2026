package tacs.backend.infrastructure.persistence.mongodb;

import java.util.List;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

import tacs.backend.domain.model.WeatherSource;

interface SpringDataWeatherObservationMongoRepository extends MongoRepository<WeatherObservationDocument, ObjectId> {

	List<WeatherObservationDocument> findByActivityId(String activityId);

	long countBySource(WeatherSource source);
}
