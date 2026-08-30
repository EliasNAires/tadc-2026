package tacs.backend.infrastructure.persistence.memory;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityParticipant;
import tacs.backend.domain.model.ActivityStatus;

class InMemoryActivityRepositoryTest {

	private InMemoryActivityRepository repository;

	@BeforeEach
	void setUp() {
		repository = new InMemoryActivityRepository();
	}

	@Test
	void saveAndFindByExternalId() {
		Activity activity = new Activity();
		activity.setTitle("Picnic");
		activity.setStatus(ActivityStatus.PROPUESTA);
		activity.setOrganizerId(UUID.randomUUID());

		Activity saved = repository.save(activity);

		assertThat(saved.getId()).isNotBlank();
		assertThat(saved.getExternalId()).isNotNull();
		assertThat(saved.getId()).isNotEqualTo(saved.getExternalId().toString());

		Activity found = repository.findByExternalId(saved.getExternalId()).orElseThrow();
		assertThat(found.getTitle()).isEqualTo("Picnic");
		assertThat(found.getId()).isEqualTo(saved.getId());
	}

	@Test
	void findActivitiesByParticipantUserId() {
		UUID userId = UUID.randomUUID();
		Activity activity = new Activity();
		activity.setTitle("Corrida");
		activity.setStatus(ActivityStatus.CONFIRMADA);
		activity.setOrganizerId(UUID.randomUUID());
		activity.setParticipants(List.of(new ActivityParticipant(userId, Instant.now())));

		repository.save(activity);

		List<Activity> found = repository.findActivitiesByParticipantUserId(userId);
		assertThat(found).hasSize(1);
		assertThat(found.getFirst().getTitle()).isEqualTo("Corrida");
		assertThat(repository.findActivitiesByParticipantUserId(UUID.randomUUID())).isEmpty();
	}

	@Test
	void findByExternalIdUsesUuidNotInternalId() {
		Activity saved = repository.save(newActivity("A"));
		assertThat(repository.findByExternalId(UUID.fromString(saved.getId()))).isEmpty();
		assertThat(repository.findByExternalId(saved.getExternalId())).isPresent();
	}

	@Test
	void findByCriteria_filtersActiveStatusesAndType() {
		Activity propuesta = newActivity("A", ActivityStatus.PROPUESTA, "SPORT");
		propuesta.setScheduledAt(Instant.parse("2026-09-01T10:00:00Z"));
		propuesta.setLocationName("Parque Norte");
		Activity cancelada = newActivity("B", ActivityStatus.CANCELADA, "SPORT");
		cancelada.setScheduledAt(Instant.parse("2026-09-02T10:00:00Z"));
		cancelada.setLocationName("Parque Sur");
		Activity social = newActivity("C", ActivityStatus.CONFIRMADA, "SOCIAL");
		social.setScheduledAt(Instant.parse("2026-09-03T10:00:00Z"));
		social.setLocationName("Quincho");

		repository.save(propuesta);
		repository.save(cancelada);
		repository.save(social);

		assertThat(repository.findByCriteria(null, null, null)).hasSize(2);
		assertThat(repository.findByCriteria("SPORT", null, null)).extracting(Activity::getTitle).containsExactly("A");
		assertThat(repository.findByCriteria(null, "parque", null)).extracting(Activity::getTitle).containsExactly("A");
		assertThat(repository.findByCriteria(null, null, LocalDate.parse("2026-09-03")))
			.extracting(Activity::getTitle)
			.containsExactly("C");
	}

	private static Activity newActivity(String title) {
		Activity activity = new Activity();
		activity.setTitle(title);
		activity.setStatus(ActivityStatus.PROPUESTA);
		activity.setOrganizerId(UUID.randomUUID());
		return activity;
	}

	private static Activity newActivity(String title, ActivityStatus status, String type) {
		Activity activity = newActivity(title);
		activity.setStatus(status);
		activity.setActivityType(type);
		return activity;
	}
}
