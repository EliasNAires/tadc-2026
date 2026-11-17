package tacs.backend.domain.port;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.Pagination;
import tacs.backend.domain.model.PagedList;
import tacs.backend.domain.model.ActivityStatus;

public interface ActivityRepository {

	Activity save(Activity activity);

	Optional<Activity> findById(String id);

	Optional<Activity> findByExternalId(UUID externalId);

	List<Activity> findAll();

	List<Activity> findByStatusInAndScheduledAtBetween(
		List<ActivityStatus> statuses,
		Instant from,
		Instant to
	);

	List<Activity> findActivitiesByParticipantUserId(UUID userId);

	List<Activity> findActivitiesByOrganizerId(UUID organizerId);

	/**
	 * Actividades en PROPUESTA / CONFIRMADA / REPROGRAMADA, ordenadas por scheduledAt asc.
	 * Filtros opcionales: type exacto, location parcial case-insensitive, date = día UTC de scheduledAt.
	 */
	PagedList<Activity> findByCriteria(String type, String location, LocalDate date, Pagination pagination);

	/**
	 * Busca si existe una actividad con el mismo título y organizador.
	 * Usado para prevenir duplicados al crear actividades.
	 */
	boolean existsByTitleAndOrganizerId(String title, UUID organizerId);

	/**
	 * Busca actividades del organizador en un día específico (UTC).
	 * Usado para detectar conflictos horarios.
	 */
	List<Activity> findByOrganizerIdAndScheduledDate(UUID organizerId, LocalDate date);

	long count();

	Map<ActivityStatus, Long> countGroupedByStatus();

	/** Actividades con `scheduledAt` en el día dado (zona de negocio, ADR-047) y status ∉ {CANCELADA, FINALIZADA}. */
	long countActiveOnDay(LocalDate day);

	/** Actividades con status REPROGRAMADA y `updatedAt` ≥ {@code since}. */
	long countRescheduledSince(Instant since);
}
