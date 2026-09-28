package tacs.backend.infrastructure.persistence.mongodb;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

@Configuration
public class MongoIndexConfig {

	private final MongoTemplate mongoTemplate;

	public MongoIndexConfig(MongoTemplate mongoTemplate) {
		this.mongoTemplate = mongoTemplate;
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
	}
}
