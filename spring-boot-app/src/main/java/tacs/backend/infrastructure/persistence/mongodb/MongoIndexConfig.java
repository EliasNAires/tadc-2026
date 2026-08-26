package tacs.backend.infrastructure.persistence.mongodb;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;

@Configuration
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "mongodb")
public class MongoIndexConfig {

	private final MongoTemplate mongoTemplate;

	public MongoIndexConfig(MongoTemplate mongoTemplate) {
		this.mongoTemplate = mongoTemplate;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void ensureIndexes() {
		IndexOperations users = mongoTemplate.indexOps(UserDocument.class);
		users.createIndex(new Index().on("externalId", Sort.Direction.ASC).unique());
		users.createIndex(new Index().on("username", Sort.Direction.ASC).unique());
		users.createIndex(new Index().on("email", Sort.Direction.ASC).unique());
		users.createIndex(new Index().on("phone", Sort.Direction.ASC).unique());

		IndexOperations activities = mongoTemplate.indexOps(ActivityDocument.class);
		activities.createIndex(new Index().on("externalId", Sort.Direction.ASC).unique());
		activities.createIndex(new Index().on("participants.userId", Sort.Direction.ASC));

		IndexOperations votings = mongoTemplate.indexOps(VotingDocument.class);
		votings.createIndex(new Index().on("externalId", Sort.Direction.ASC).unique());

		IndexOperations votes = mongoTemplate.indexOps(VoteDocument.class);
		votes.createIndex(new Index().on("externalId", Sort.Direction.ASC).unique());

		IndexOperations notifications = mongoTemplate.indexOps(NotificationDocument.class);
		notifications.createIndex(new Index().on("externalId", Sort.Direction.ASC).unique());

		IndexOperations weatherObservations = mongoTemplate.indexOps(WeatherObservationDocument.class);
		weatherObservations.createIndex(new Index().on("activityId", Sort.Direction.ASC));
	}
}
