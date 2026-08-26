package tacs.backend.config;

import org.bson.UuidRepresentation;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.mongodb.autoconfigure.MongoClientSettingsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "mongodb")
public class MongoClientConfig {

	@Bean
	MongoClientSettingsBuilderCustomizer uuidRepresentationCustomizer() {
		return builder -> builder.uuidRepresentation(UuidRepresentation.STANDARD);
	}
}
