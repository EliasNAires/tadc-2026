package tacs.backend.infrastructure.persistence.memory;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.NotificationRepository;
import tacs.backend.domain.port.UserRepository;
import tacs.backend.domain.port.VoteRepository;
import tacs.backend.domain.port.VotingRepository;
import tacs.backend.domain.port.WeatherObservationRepository;
import tacs.backend.infrastructure.persistence.mongodb.MongoActivityRepository;
import tacs.backend.infrastructure.persistence.mongodb.MongoNotificationRepository;
import tacs.backend.infrastructure.persistence.mongodb.MongoUserRepository;
import tacs.backend.infrastructure.persistence.mongodb.MongoVoteRepository;
import tacs.backend.infrastructure.persistence.mongodb.MongoVotingRepository;
import tacs.backend.infrastructure.persistence.mongodb.MongoWeatherObservationRepository;

@SpringBootTest(properties = "plancast.persistence=memory")
class MemoryPersistenceSwitchTest {

	@Autowired
	private ApplicationContext context;

	@Test
	void persistenceSwitch_memory() {
		assertThat(context.getBeansOfType(UserRepository.class)).hasSize(1);
		assertThat(context.getBeansOfType(ActivityRepository.class)).hasSize(1);
		assertThat(context.getBeansOfType(VotingRepository.class)).hasSize(1);
		assertThat(context.getBeansOfType(VoteRepository.class)).hasSize(1);
		assertThat(context.getBeansOfType(NotificationRepository.class)).hasSize(1);
		assertThat(context.getBeansOfType(WeatherObservationRepository.class)).hasSize(1);

		assertThat(context.getBean(UserRepository.class)).isInstanceOf(InMemoryUserRepository.class);
		assertThat(context.getBean(ActivityRepository.class)).isInstanceOf(InMemoryActivityRepository.class);
		assertThat(context.getBeansOfType(UserRepository.class).values())
			.allMatch(bean -> bean.getClass().getPackageName().contains(".memory"));

		assertThat(context.getBeansOfType(MongoUserRepository.class)).isEmpty();
		assertThat(context.getBeansOfType(MongoActivityRepository.class)).isEmpty();
		assertThat(context.getBeansOfType(MongoVotingRepository.class)).isEmpty();
		assertThat(context.getBeansOfType(MongoVoteRepository.class)).isEmpty();
		assertThat(context.getBeansOfType(MongoNotificationRepository.class)).isEmpty();
		assertThat(context.getBeansOfType(MongoWeatherObservationRepository.class)).isEmpty();
	}
}
