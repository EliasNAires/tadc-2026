package tacs.backend.infrastructure.persistence.mongodb;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.EnabledIfDockerAvailable;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityParticipant;
import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.NotificationRepository;
import tacs.backend.domain.port.UserRepository;
import tacs.backend.domain.port.VoteRepository;
import tacs.backend.domain.port.VotingRepository;
import tacs.backend.domain.port.WeatherObservationRepository;
import tacs.backend.infrastructure.persistence.memory.InMemoryActivityRepository;
import tacs.backend.infrastructure.persistence.memory.InMemoryUserRepository;

@EnabledIfDockerAvailable
@Testcontainers
@SpringBootTest(properties = "plancast.persistence=mongodb")
class MongoPersistenceSwitchTest {

	@Container
	static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");

	@DynamicPropertySource
	static void mongoProperties(DynamicPropertyRegistry registry) {
		registry.add("spring.mongodb.uri", MONGO::getConnectionString);
		registry.add("spring.mongodb.database", () -> "plancast");
		registry.add("spring.mongodb.representation.uuid", () -> "standard");
	}

	@Autowired
	private ApplicationContext context;

	@Autowired
	private ActivityRepository activityRepository;

	@Test
	void persistenceSwitch_mongodb_oneBeanPerPort() {
		assertThat(context.getBeansOfType(UserRepository.class)).hasSize(1);
		assertThat(context.getBeansOfType(ActivityRepository.class)).hasSize(1);
		assertThat(context.getBeansOfType(VotingRepository.class)).hasSize(1);
		assertThat(context.getBeansOfType(VoteRepository.class)).hasSize(1);
		assertThat(context.getBeansOfType(NotificationRepository.class)).hasSize(1);
		assertThat(context.getBeansOfType(WeatherObservationRepository.class)).hasSize(1);

		assertThat(context.getBean(UserRepository.class)).isInstanceOf(MongoUserRepository.class);
		assertThat(context.getBean(ActivityRepository.class)).isInstanceOf(MongoActivityRepository.class);
		assertThat(context.getBeansOfType(InMemoryUserRepository.class)).isEmpty();
		assertThat(context.getBeansOfType(InMemoryActivityRepository.class)).isEmpty();
	}

	@Test
	void saveFind_activityWithParticipants_survives() {
		String participantUserId = new org.bson.types.ObjectId().toHexString();
		Activity activity = newActivity("SaveFind hike", participantUserId);

		Activity saved = activityRepository.save(activity);
		assertThat(saved.getId()).isNotBlank();
		assertThat(saved.getExternalId()).isNotNull();
		assertThat(saved.getParticipants()).hasSize(1);
		assertThat(saved.getParticipants().getFirst().getUserId()).isEqualTo(participantUserId);

		Activity found = activityRepository.findByExternalId(saved.getExternalId()).orElseThrow();
		assertThat(found.getId()).isEqualTo(saved.getId());
		assertThat(found.getTitle()).isEqualTo("SaveFind hike");
		assertThat(found.getParticipants()).hasSize(1);
		assertThat(found.getParticipants().getFirst().getUserId()).isEqualTo(participantUserId);
	}

	@Test
	void findByParticipant_multikey() {
		String participantUserId = new org.bson.types.ObjectId().toHexString();
		String otherUserId = new org.bson.types.ObjectId().toHexString();

		Activity matching = activityRepository.save(newActivity("With participant", participantUserId));
		activityRepository.save(newActivity("Other participant", otherUserId));

		List<Activity> found = activityRepository.findActivitiesByParticipantUserId(participantUserId);
		assertThat(found).extracting(Activity::getExternalId).containsExactly(matching.getExternalId());
	}

	private static Activity newActivity(String title, String participantUserId) {
		Activity activity = new Activity();
		activity.setExternalId(UUID.randomUUID());
		activity.setOrganizerId(new org.bson.types.ObjectId().toHexString());
		activity.setTitle(title);
		activity.setDescription("desc");
		activity.setActivityType("hiking");
		activity.setLocationName("Buenos Aires");
		activity.setLatitude(new BigDecimal("-34.60"));
		activity.setLongitude(new BigDecimal("-58.38"));
		activity.setScheduledAt(Instant.parse("2030-01-15T15:00:00Z"));
		activity.setMinParticipants(1);
		activity.setMaxParticipants(10);
		activity.setStatus(ActivityStatus.CONFIRMADA);
		activity.setWarningAnticipation(Duration.ofHours(24));
		activity.setJoinClosesHoursBefore(2);
		activity.setLeaveClosesHoursBefore(1);
		activity.setVotingClosesHoursBefore(3);
		activity.setRequiredQuorum(2);
		activity.setMaxRainProbability(new BigDecimal("0.40"));
		activity.setMinTemperature(new BigDecimal("10"));
		activity.setMaxTemperature(new BigDecimal("30"));
		activity.setMaxWindSpeed(new BigDecimal("40"));
		activity.setMaxDaysAfter(3);
		activity.setAllowedFrom(LocalTime.of(8, 0));
		activity.setAllowedTo(LocalTime.of(20, 0));
		activity.setParticipants(List.of(new ActivityParticipant(participantUserId, Instant.parse("2030-01-01T12:00:00Z"))));
		activity.setCreatedAt(Instant.parse("2030-01-01T10:00:00Z"));
		activity.setUpdatedAt(Instant.parse("2030-01-01T10:00:00Z"));
		return activity;
	}
}
