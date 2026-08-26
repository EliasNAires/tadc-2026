package tacs.backend.domain.port;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import tacs.backend.domain.model.Activity;

public interface ActivityRepository {

	Activity save(Activity activity);

	Optional<Activity> findById(String id);

	Optional<Activity> findByExternalId(UUID externalId);

	List<Activity> findAll();

	List<Activity> findActivitiesByParticipantUserId(String userId);

	List<Activity> findActivitiesByOrganizerId(String organizerId);

	/**
	 * Actividades en PROPUESTA / CONFIRMADA / REPROGRAMADA, ordenadas por scheduledAt asc.
	 * Filtros opcionales: type exacto, location parcial case-insensitive, date = día UTC de scheduledAt.
	 */
	List<Activity> findByCriteria(String type, String location, LocalDate date);
}
