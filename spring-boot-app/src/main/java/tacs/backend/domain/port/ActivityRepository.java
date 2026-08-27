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

	/**
	 * Busca si existe una actividad con el mismo título y organizador.
	 * Usado para prevenir duplicados al crear actividades.
	 */
	boolean existsByTitleAndOrganizerId(String title, String organizerId);

	/**
	 * Busca actividades del organizador en un día específico (UTC).
	 * Usado para detectar conflictos horarios.
	 */
	List<Activity> findByOrganizerIdAndScheduledDate(String organizerId, LocalDate date);
}
