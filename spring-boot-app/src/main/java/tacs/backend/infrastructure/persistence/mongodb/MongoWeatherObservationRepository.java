package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Duration;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

import com.mongodb.MongoException;

import tacs.backend.domain.model.WeatherObservation;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.model.WeatherUsageCounters;
import tacs.backend.domain.port.WeatherObservationRepository;

@Repository
public class MongoWeatherObservationRepository implements WeatherObservationRepository {

	private static final Duration SAVE_RETRY_TIMEOUT = Duration.ofSeconds(10);

	private final SpringDataWeatherObservationMongoRepository springData;
	private final MongoTemplate mongoTemplate;
	private final TransactionTemplate transactionTemplate;

	public MongoWeatherObservationRepository(
		SpringDataWeatherObservationMongoRepository springData,
		MongoTemplate mongoTemplate,
		TransactionTemplate transactionTemplate
	) {
		this.springData = springData;
		this.mongoTemplate = mongoTemplate;
		this.transactionTemplate = transactionTemplate;
	}

	@Override
	public WeatherObservation save(WeatherObservation observation) {
		long deadline = System.nanoTime() + SAVE_RETRY_TIMEOUT.toNanos();
		while (true) {
			try {
				return transactionTemplate.execute(status -> {
					WeatherObservationDocument saved = springData.save(DocumentMapper.toDocument(observation));
					incrementUsageCounters(saved.getSource());
					return DocumentMapper.toDomain(saved);
				});
			}
			catch (DataAccessException | TransactionException ex) {
				// Dos transacciones sobre el mismo contador abortan con WriteConflict (TransientTransactionError).
				if (System.nanoTime() >= deadline || !isTransientTransactionError(ex)) {
					throw ex;
				}
			}
		}
	}

	@Override
	public WeatherUsageCounters getUsageCounters() {
		WeatherUsageCountersDocument document = mongoTemplate.findById(
			WeatherUsageCountersDocument.PLATFORM_ID,
			WeatherUsageCountersDocument.class
		);
		Map<WeatherSource, Long> bySource = new EnumMap<>(WeatherSource.class);
		if (document == null) {
			return new WeatherUsageCounters(0, bySource);
		}
		document.getBySource().forEach((source, count) -> bySource.put(WeatherSource.valueOf(source), count));
		return new WeatherUsageCounters(document.getTotal(), bySource);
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

	private static boolean isTransientTransactionError(Throwable ex) {
		for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
			if (cause instanceof MongoException mongoException
				&& mongoException.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)) {
				return true;
			}
		}
		return false;
	}

	private void incrementUsageCounters(WeatherSource source) {
		mongoTemplate.upsert(
			Query.query(Criteria.where("_id").is(WeatherUsageCountersDocument.PLATFORM_ID)),
			new Update().inc("total", 1L).inc("bySource." + source.name(), 1L),
			WeatherUsageCountersDocument.class
		);
	}
}
