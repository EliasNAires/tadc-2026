package tacs.backend.infrastructure.persistence.mongodb;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Transacciones de MongoDB. Requieren replica set (Atlas, o un nodo único con {@code --replSet} en local).
 */
@Configuration
public class MongoTransactionConfig {

	@Bean
	MongoTransactionManager transactionManager(MongoDatabaseFactory databaseFactory) {
		return new MongoTransactionManager(databaseFactory);
	}

	@Bean
	TransactionTemplate transactionTemplate(MongoTransactionManager transactionManager) {
		return new TransactionTemplate(transactionManager);
	}
}
