package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import tacs.backend.domain.model.HttpCircuitState;
import tacs.backend.domain.model.HttpClientStatusPoint;
import tacs.backend.domain.port.HttpClientStatusRepository;

@Repository
public class MongoHttpClientStatusRepository implements HttpClientStatusRepository {

	private final MongoTemplate mongoTemplate;

	public MongoHttpClientStatusRepository(MongoTemplate mongoTemplate) {
		this.mongoTemplate = mongoTemplate;
	}

	@Override
	public void append(Instant at, String client, HttpCircuitState circuitBreaker) {
		HttpClientStatusPointDocument document = new HttpClientStatusPointDocument();
		document.setAt(at);
		document.setClient(client);
		document.setCircuitBreaker(circuitBreaker.name());
		mongoTemplate.save(document);
	}

	@Override
	public List<HttpClientStatusPoint> findBetween(Instant from, Instant to) {
		Query query = Query.query(Criteria.where("at").gte(from).lte(to))
			.with(Sort.by(Sort.Direction.ASC, "at"));
		return mongoTemplate.find(query, HttpClientStatusPointDocument.class).stream()
			.map(document -> new HttpClientStatusPoint(
				document.getAt(),
				document.getClient(),
				HttpCircuitState.valueOf(document.getCircuitBreaker())
			))
			.toList();
	}
}
