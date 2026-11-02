package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

@Configuration
public class MongoIndexConfig {

	private final MongoTemplate mongoTemplate;
	private final Duration observationRetention;

	public MongoIndexConfig(
		MongoTemplate mongoTemplate,
		@Value("${plancast.weather.observation-retention:90d}") Duration observationRetention
	) {
		this.mongoTemplate = mongoTemplate;
		this.observationRetention = observationRetention;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void ensureIndexes() {
		// users: el _id ya es el UUID de dominio (ADR-037); username y phone dejaron de ser únicos (ADR-039).
		IndexOperations users = mongoTemplate.indexOps(UserDocument.class);
		users.createIndex(new Index().on("email", Sort.Direction.ASC).unique());
		users.createIndex(new Index().on("telegramChatId", Sort.Direction.ASC).unique().sparse());

		IndexOperations activities = mongoTemplate.indexOps(ActivityDocument.class);
		activities.createIndex(new Index().on("externalId", Sort.Direction.ASC).unique());
		activities.createIndex(new Index().on("participants.userId", Sort.Direction.ASC));

		IndexOperations votings = mongoTemplate.indexOps(VotingDocument.class);
		votings.createIndex(new Index().on("externalId", Sort.Direction.ASC).unique());
		// Votaciones previas a @Version no tienen el campo: con version null, save() intenta un insert y choca por _id.
		mongoTemplate.updateMulti(
			Query.query(Criteria.where("version").exists(false)),
			new Update().set("version", 0L),
			VotingDocument.class
		);

		IndexOperations votes = mongoTemplate.indexOps(VoteDocument.class);
		votes.createIndex(new Index().on("externalId", Sort.Direction.ASC).unique());
		// Un voto por usuario y votación: rechaza el doble insert de dos votos simultáneos del mismo usuario.
		votes.createIndex(new Index()
			.on("votingId", Sort.Direction.ASC)
			.on("userId", Sort.Direction.ASC)
			.unique());

		IndexOperations notifications = mongoTemplate.indexOps(NotificationDocument.class);
		notifications.createIndex(new Index().on("externalId", Sort.Direction.ASC).unique());

		IndexOperations weatherObservations = mongoTemplate.indexOps(WeatherObservationDocument.class);
		weatherObservations.createIndex(new Index().on("activityId", Sort.Direction.ASC));

		IndexOperations httpClientStatus = mongoTemplate.indexOps(HttpClientStatusPointDocument.class);
		httpClientStatus.createIndex(new Index().on("at", Sort.Direction.ASC));
		ensureObservationRetentionIndex(observationRetention);

		// Dos transacciones que crean la colección implícitamente al mismo tiempo chocan con WriteConflict.
		if (!mongoTemplate.collectionExists(WeatherUsageCountersDocument.class)) {
			mongoTemplate.createCollection(WeatherUsageCountersDocument.class);
		}
	}

	void ensureObservationRetentionIndex(Duration retention) {
		IndexOperations weatherObservations = mongoTemplate.indexOps(WeatherObservationDocument.class);
		Optional<IndexInfo> existing = weatherObservations.getIndexInfo().stream()
			.filter(info -> info.isIndexForFields(List.of("fetchedAt")))
			.findFirst();
		if (existing.isEmpty()) {
			weatherObservations.createIndex(new Index().on("fetchedAt", Sort.Direction.ASC).expire(retention));
			return;
		}
		if (existing.get().getExpireAfter().map(retention::equals).orElse(false)) {
			return;
		}
		// createIndex con otro expireAfterSeconds falla por conflicto de opciones; collMod lo cambia en el lugar.
		mongoTemplate.executeCommand(new Document("collMod", mongoTemplate.getCollectionName(WeatherObservationDocument.class))
			.append("index", new Document("name", existing.get().getName())
				.append("expireAfterSeconds", retention.toSeconds())));
	}
}
