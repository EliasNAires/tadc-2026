package tacs.backend.application.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.context.Scope;

import tacs.backend.application.command.CreateActivityCommand;
import tacs.backend.application.command.UpdateActivityCommand;
import tacs.backend.application.query.GetMyActivitiesQuery;
import tacs.backend.application.query.SearchActivitiesQuery;
import tacs.backend.application.telemetry.SearchMetrics;
import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.PagedList;
import tacs.backend.domain.model.Pagination;
import tacs.backend.domain.model.ActivityParticipant;
import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.model.BusinessTime;
import tacs.backend.domain.model.NotificationType;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.model.Voting;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.UserRepository;
import tacs.backend.domain.port.VotingRepository;

@Service
public class ActivityService {

	/** Catálogo cerrado de activityType (ADR-036, consigna §3.1); whitelist ampliable sin migración. */
	private static final Set<String> ACTIVITY_TYPES = Set.of("AIRE_LIBRE", "TECHADA", "MIXTA");
	private static final int MAX_RETRIES = 1;

	private final ActivityRepository activityRepository;
	private final UserRepository userRepository;
	private final VotingRepository votingRepository;
	private final ObjectProvider<NotificationService> notificationService;
	private final Clock clock;

	public ActivityService(
		ActivityRepository activityRepository,
		UserRepository userRepository,
		VotingRepository votingRepository,
		ObjectProvider<NotificationService> notificationService,
		Clock clock
	) {
		this.activityRepository = activityRepository;
		this.userRepository = userRepository;
		this.votingRepository = votingRepository;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	public Activity create(CreateActivityCommand command) {
		validate(command);
		Instant now = Instant.now(clock);

		Activity activity = new Activity();
		activity.setOrganizerId(command.organizerUserId());
		activity.setTitle(command.title().trim());
		activity.setDescription(command.description() == null ? "" : command.description());
		activity.setActivityType(command.activityType().trim());
		activity.setLocationName(command.locationName().trim());
		activity.setLatitude(command.latitude());
		activity.setLongitude(command.longitude());
		activity.setScheduledAt(command.scheduledAt());
		activity.setMinParticipants(command.minParticipants());
		activity.setMaxParticipants(command.maxParticipants());
		activity.setWarningAnticipation(command.warningAnticipation());
		activity.setJoinClosesHoursBefore(command.joinClosesHoursBefore());
		activity.setLeaveClosesHoursBefore(command.leaveClosesHoursBefore());
		activity.setVotingClosesHoursBefore(command.votingClosesHoursBefore());
		activity.setRequiredQuorum(command.requiredQuorum());
		activity.setMaxRainProbability(command.maxRainProbability());
		activity.setMinTemperature(command.minTemperature());
		activity.setMaxTemperature(command.maxTemperature());
		activity.setMaxWindSpeed(command.maxWindSpeed());
		activity.setMaxDaysAfter(command.maxDaysAfter());
		activity.setAllowedFrom(command.allowedFrom());
		activity.setAllowedTo(command.allowedTo());
		activity.setParticipants(new ArrayList<>(List.of(new ActivityParticipant(command.organizerUserId(), now))));
		activity.setStatus(command.minParticipants() <= 1 ? ActivityStatus.CONFIRMADA : ActivityStatus.PROPUESTA);
		activity.setCreatedAt(now);
		activity.setUpdatedAt(now);
		return activityRepository.save(activity);
	}

	public PagedList<Activity> search(SearchActivitiesQuery query) {
		Span span = GlobalOpenTelemetry.getTracer("plancast.activities").spanBuilder("activities.search")
			.setAttribute("plancast.operation", "activities.search")
			.setAttribute("plancast.filter.type.present", StringUtils.hasText(query.type()))
			.setAttribute("plancast.filter.location.present", StringUtils.hasText(query.location()))
			.setAttribute("plancast.filter.date.present", query.date() != null)
			.startSpan();
		try (Scope ignored = span.makeCurrent()) {
			Pagination pagination = new Pagination(query.page(), query.size());
			PagedList<Activity> matches = activityRepository.findByCriteria(query.type(), query.location(), query.date(),
				pagination);
			span.setAttribute("plancast.search.result_count", matches.items().size());
			SearchMetrics.completed();
			return matches;
		} catch (RuntimeException exception) {
			boolean invalidQuery = exception instanceof DomainException failure
				&& "INVALID_QUERY_PARAMETER".equals(failure.getCode());
			span.setAttribute("plancast.error.code", invalidQuery ? "INVALID_QUERY_PARAMETER" : "INTERNAL_ERROR");
			span.setStatus(StatusCode.ERROR);
			throw exception;
		} finally {
			span.end();
		}
	}

	public Activity getByExternalId(UUID externalId) {
		return activityRepository.findByExternalId(externalId)
			.orElseThrow(() -> new DomainException("ACTIVITY_NOT_FOUND", "No se encontró la actividad solicitada.", 404));
	}

	public Activity getJoinPreview(UUID externalId) {
		return getByExternalId(externalId);
	}

	public Activity join(UUID externalId, UUID userId) {
		for (int attempt = 0; ; attempt++) {
			try {
				return doJoin(externalId, userId);
			}
			catch (OptimisticLockingFailureException ex) {
				if (attempt >= MAX_RETRIES) {
					throw new DomainException(
						"CONCURRENT_MODIFICATION",
						"La actividad fue modificada por otro usuario. Intentá de nuevo.",
						409
					);
				}
			}
		}
	}

	private Activity doJoin(UUID externalId, UUID userId) {
		Activity activity = getByExternalId(externalId);
		Instant now = Instant.now(clock);

		if (activity.getStatus() == ActivityStatus.CANCELADA) {
			throw new DomainException("ACTIVITY_ALREADY_CANCELLED", "La actividad ya está cancelada.", 409);
		}

		boolean hasOpenVoting = votingRepository.findOpenByActivityId(activity.getId()).isPresent();
		if (hasOpenVoting) {
			throw new DomainException("VOTING_IN_PROGRESS", "No se permiten cambios de participantes mientras hay una votación en curso.", 409);
		}

		Instant joinDeadline = activity.getScheduledAt().minus(activity.getJoinClosesHoursBefore(), ChronoUnit.HOURS);
		if (!now.isBefore(joinDeadline)) {
			throw new DomainException("JOIN_DEADLINE_PASSED", "El plazo para sumarse a la actividad ya venció.", 409);
		}

		boolean alreadyParticipating = activity.getParticipants().stream()
			.anyMatch(participant -> userId.equals(participant.getUserId()));
		if (alreadyParticipating) {
			throw new DomainException("ALREADY_PARTICIPATING", "El usuario ya participa de la actividad.", 409);
		}

		if (activity.participantsCount() >= activity.getMaxParticipants()) {
			throw new DomainException("ACTIVITY_FULL", "La actividad alcanzó el cupo máximo de participantes.", 409);
		}

		validateScheduleConflict(activity, userId);

		List<ActivityParticipant> participants = new ArrayList<>(activity.getParticipants());
		participants.add(new ActivityParticipant(userId, now));
		activity.setParticipants(participants);
		applyQuorumStatus(activity);
		activity.setUpdatedAt(now);
		return activityRepository.save(activity);
	}

	public void leave(UUID externalId, UUID userId) {
		for (int attempt = 0; ; attempt++) {
			try {
				doLeave(externalId, userId);
				return;
			}
			catch (OptimisticLockingFailureException ex) {
				if (attempt >= MAX_RETRIES) {
					throw new DomainException(
						"CONCURRENT_MODIFICATION",
						"La actividad fue modificada por otro usuario. Intentá de nuevo.",
						409
					);
				}
			}
		}
	}

	private void doLeave(UUID externalId, UUID userId) {
		Activity activity = getByExternalId(externalId);
		Instant now = Instant.now(clock);

		if (userId.equals(activity.getOrganizerId())) {
			throw new DomainException("ORGANIZER_CANNOT_LEAVE", "El organizador de la actividad no puede darse de baja de la misma.", 409);
		}

		if (activity.getStatus() == ActivityStatus.CANCELADA) {
			throw new DomainException("ACTIVITY_ALREADY_CANCELLED", "La actividad ya está cancelada.", 409);
		}

		boolean hasOpenVoting = votingRepository.findOpenByActivityId(activity.getId()).isPresent();
		if (hasOpenVoting) {
			throw new DomainException("VOTING_IN_PROGRESS", "No se permiten cambios de participantes mientras hay una votación en curso.", 409);
		}

		Instant leaveDeadline = activity.getScheduledAt().minus(activity.getLeaveClosesHoursBefore(), ChronoUnit.HOURS);
		if (!now.isBefore(leaveDeadline)) {
			throw new DomainException("LEAVE_DEADLINE_PASSED", "El plazo para bajarse de la actividad ya venció.", 409);
		}

		List<ActivityParticipant> participants = new ArrayList<>(activity.getParticipants());
		boolean removed = participants.removeIf(participant -> userId.equals(participant.getUserId()));
		if (!removed) {
			throw new DomainException(
				"PARTICIPATION_NOT_FOUND",
				"El usuario no participa de la actividad solicitada.",
				404
			);
		}

		activity.setParticipants(participants);
		applyQuorumStatus(activity);
		activity.setUpdatedAt(now);
		activityRepository.save(activity);
	}

	public Activity cancel(UUID externalId, UUID organizerUserId) {
		Activity activity = getByExternalId(externalId);
		if (!organizerUserId.equals(activity.getOrganizerId())) {
			throw new DomainException("ORGANIZER_REQUIRED", "Solo el organizador puede cancelar la actividad.", 403);
		}
		if (activity.getStatus() == ActivityStatus.CANCELADA) {
			throw new DomainException("ACTIVITY_ALREADY_CANCELLED", "La actividad ya está cancelada.", 409);
		}
		Instant now = Instant.now(clock);
		Instant leaveDeadline = activity.getScheduledAt().minus(activity.getLeaveClosesHoursBefore(), ChronoUnit.HOURS);
		if (!now.isBefore(leaveDeadline)) {
			throw new DomainException("LEAVE_DEADLINE_PASSED", "El plazo para cancelar la actividad ya venció.", 409);
		}
		activity.setStatus(ActivityStatus.CANCELADA);
		activity.setUpdatedAt(now);
		Activity saved = activityRepository.save(activity);
		notificationService.ifAvailable(service ->
			service.emitToParticipants(saved, NotificationType.CANCELLED, null)
		);
		return saved;
	}

	public Activity update(UpdateActivityCommand command) {
		for (int attempt = 0; ; attempt++) {
			try {
				return doUpdate(command);
			}
			catch (OptimisticLockingFailureException ex) {
				if (attempt >= MAX_RETRIES) {
					throw new DomainException(
						"CONCURRENT_MODIFICATION",
						"La actividad fue modificada por otro usuario. Intentá de nuevo.",
						409
					);
				}
			}
		}
	}

	private Activity doUpdate(UpdateActivityCommand command) {
		Activity activity = getByExternalId(command.externalId());
		requireOrganizerOrAdmin(activity, command.actorUserId());

		if (activity.getStatus() == ActivityStatus.CANCELADA || activity.getStatus() == ActivityStatus.FINALIZADA) {
			throw new DomainException("ACTIVITY_NOT_EDITABLE", "La actividad ya no se puede editar.", 409);
		}

		if (votingRepository.findOpenByActivityId(activity.getId()).isPresent()) {
			throw new DomainException("VOTING_IN_PROGRESS", "No se permiten cambios en la actividad mientras hay una votación en curso.", 409);
		}

		validateActivityData(
			command.activityType(),
			command.latitude(),
			command.longitude(),
			command.minParticipants(),
			command.maxParticipants(),
			command.requiredQuorum(),
			command.scheduledAt()
		);
		if (command.maxParticipants() < activity.participantsCount()) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}

		if (hasScheduleConflict(activity.getExternalId(), command.scheduledAt(), activity.getOrganizerId())) {
			throw new DomainException(
				"SCHEDULE_CONFLICT",
				"El organizador ya tiene otra actividad programada en ese horario.",
				403
			);
		}

		activity.setTitle(command.title().trim());
		activity.setDescription(command.description() == null ? "" : command.description());
		activity.setActivityType(command.activityType().trim());
		activity.setLocationName(command.locationName().trim());
		activity.setLatitude(command.latitude());
		activity.setLongitude(command.longitude());
		activity.setScheduledAt(command.scheduledAt());
		activity.setMinParticipants(command.minParticipants());
		activity.setMaxParticipants(command.maxParticipants());
		activity.setWarningAnticipation(command.warningAnticipation());
		activity.setJoinClosesHoursBefore(command.joinClosesHoursBefore());
		activity.setLeaveClosesHoursBefore(command.leaveClosesHoursBefore());
		activity.setVotingClosesHoursBefore(command.votingClosesHoursBefore());
		activity.setRequiredQuorum(command.requiredQuorum());
		activity.setMaxRainProbability(command.maxRainProbability());
		activity.setMinTemperature(command.minTemperature());
		activity.setMaxTemperature(command.maxTemperature());
		activity.setMaxWindSpeed(command.maxWindSpeed());
		activity.setMaxDaysAfter(command.maxDaysAfter());
		activity.setAllowedFrom(command.allowedFrom());
		activity.setAllowedTo(command.allowedTo());
		activity.setUpdatedAt(Instant.now(clock));
		Activity saved = activityRepository.save(activity);
		notificationService.ifAvailable(service -> service.emitActivityUpdated(saved, command.actorUserId()));
		return saved;
	}

	/** El rol se lee del repositorio: el claim {@code role} del JWT no autoriza (ADR-041). */
	private void requireOrganizerOrAdmin(Activity activity, UUID actorUserId) {
		if (actorUserId.equals(activity.getOrganizerId())) {
			return;
		}
		boolean isAdmin = userRepository.findById(actorUserId)
			.map(user -> user.hasRole(Role.ADMIN))
			.orElse(false);
		if (!isAdmin) {
			throw new DomainException("ORGANIZER_REQUIRED", "La operación solo puede realizarla el organizador de la actividad.", 403);
		}
	}

	public User requireOrganizer(Activity activity) {
		return userRepository.findById(activity.getOrganizerId())
			.orElseThrow(() -> new DomainException("ACTIVITY_NOT_FOUND", "No se encontró la actividad solicitada.", 404));
	}

	/**
	 * Actividades donde el usuario organiza y/o participa. Si organiza y participa, role = ORGANIZER (sin duplicar).
	 */
	public List<MyActivityItem> getMyActivities(GetMyActivitiesQuery query) {
		String filter = query.filter() == null ? "all" : query.filter().trim().toLowerCase(Locale.ROOT);
		if (!filter.equals("all") && !filter.equals("organizer") && !filter.equals("participant")) {
			throw new DomainException(
				"INVALID_QUERY_PARAMETER",
				"Uno o más parámetros de búsqueda son inválidos.",
				400
			);
		}

		Map<String, MyActivityItem> byActivityId = new LinkedHashMap<>();

		if (!filter.equals("participant")) {
			for (Activity activity : activityRepository.findActivitiesByOrganizerId(query.userId())) {
				byActivityId.put(activity.getId(), toMyActivityItem(activity, "ORGANIZER"));
			}
		}

		if (!filter.equals("organizer")) {
			for (Activity activity : activityRepository.findActivitiesByParticipantUserId(query.userId())) {
				if (byActivityId.containsKey(activity.getId())) {
					continue;
				}
				if (query.userId().equals(activity.getOrganizerId())) {
					continue;
				}
				byActivityId.put(activity.getId(), toMyActivityItem(activity, "PARTICIPANT"));
			}
		}

		return byActivityId.values().stream()
			.sorted(Comparator.comparing(MyActivityItem::scheduledAt, Comparator.nullsLast(Comparator.naturalOrder())))
			.toList();
	}

	private MyActivityItem toMyActivityItem(Activity activity, String role) {
		UUID openVotingExternalId = votingRepository.findOpenByActivityId(activity.getId())
			.map(Voting::getExternalId)
			.orElse(null);
		return new MyActivityItem(
			activity.getExternalId(),
			activity.getTitle(),
			activity.getScheduledAt(),
			activity.getLocationName(),
			activity.getStatus().name(),
			role,
			openVotingExternalId
		);
	}

	public record MyActivityItem(
		UUID externalId,
		String title,
		Instant scheduledAt,
		String locationName,
		String status,
		String role,
		UUID openVotingExternalId
	) {
	}

	private static void applyQuorumStatus(Activity activity) {
		if (activity.getStatus() == ActivityStatus.CANCELADA
			|| activity.getStatus() == ActivityStatus.FINALIZADA
			|| activity.getStatus() == ActivityStatus.REPROGRAMADA) {
			return;
		}
		if (activity.participantsCount() >= activity.getMinParticipants()) {
			activity.setStatus(ActivityStatus.CONFIRMADA);
		}
		else {
			activity.setStatus(ActivityStatus.PROPUESTA);
		}
	}

	private void validate(CreateActivityCommand command) {
		validateActivityData(
			command.activityType(),
			command.latitude(),
			command.longitude(),
			command.minParticipants(),
			command.maxParticipants(),
			command.requiredQuorum(),
			command.scheduledAt()
		);
		
		// Validar actividad duplicada (mismo título y organizador) - comentado según spec actualizado
		// if (activityRepository.existsByTitleAndOrganizerId(command.title(), command.organizerUserId())) {
		// 	throw new DomainException("DUPLICATE_ACTIVITY", "Ya existe una actividad con este título.", 403);
		// }
		
		// Validar conflictos horarios con actividades existentes del mismo organizador
		validateScheduleConflicts(command);
	}

	private void validateActivityData(
		String activityType,
		BigDecimal latitude,
		BigDecimal longitude,
		int minParticipants,
		int maxParticipants,
		int requiredQuorum,
		Instant scheduledAt
	) {
		if (latitude == null || longitude == null) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		if (maxParticipants < minParticipants) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		if (activityType == null || !ACTIVITY_TYPES.contains(activityType.trim())) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		if (requiredQuorum < minParticipants || requiredQuorum > maxParticipants) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		if (!scheduledAt.isAfter(Instant.now(clock))) {
			throw new DomainException("VALIDATION_ERROR", "La fecha de la actividad tiene que ser posterior a ahora.", 400);
		}
	}

	private void validateScheduleConflicts(CreateActivityCommand command) {
		LocalDate scheduledDate = command.scheduledAt().atZone(BusinessTime.ZONE).toLocalDate();
		List<Activity> activitiesOnSameDay = activityRepository.findByOrganizerIdAndScheduledDate(
			command.organizerUserId(),
			scheduledDate
		);

		if (activitiesOnSameDay.isEmpty()) {
			return;
		}

		// Obtener la hora de la nueva actividad
		LocalTime newActivityTime = command.scheduledAt().atZone(BusinessTime.ZONE).toLocalTime();
		LocalTime newFrom = command.allowedFrom();
		LocalTime newTo = command.allowedTo();

		// Verificar solapamiento con cada actividad existente
		for (Activity existing : activitiesOnSameDay) {
			if (existing.getStatus() == ActivityStatus.CANCELADA || existing.getStatus() == ActivityStatus.FINALIZADA) {
				continue;
			}
			LocalTime existingTime = existing.getScheduledAt().atZone(BusinessTime.ZONE).toLocalTime();
			LocalTime existingFrom = existing.getAllowedFrom();
			LocalTime existingTo = existing.getAllowedTo();

			// Verificar si los rangos horarios se solapan
			if (timeRangesOverlap(newFrom, newTo, existingFrom, existingTo)) {
				throw new DomainException(
					"SCHEDULE_CONFLICT",
					"Ya tiene una actividad programada en ese horario.",
					403
				);
			}

			// También verificar si scheduledAt cae dentro del rango de la otra actividad
			if (isTimeBetween(newActivityTime, existingFrom, existingTo) ||
				isTimeBetween(existingTime, newFrom, newTo)) {
				throw new DomainException(
					"SCHEDULE_CONFLICT",
					"Ya tiene una actividad programada en ese horario.",
					403
				);
			}
		}
	}

	private boolean timeRangesOverlap(LocalTime start1, LocalTime end1, LocalTime start2, LocalTime end2) {
		// Dos rangos se solapan si: start1 < end2 && start2 < end1
		return start1.isBefore(end2) && start2.isBefore(end1);
	}

	private boolean isTimeBetween(LocalTime time, LocalTime start, LocalTime end) {
		return !time.isBefore(start) && !time.isAfter(end);
	}

	private void validateScheduleConflict(Activity targetActivity, UUID userId) {
		if (targetActivity.getScheduledAt() == null) {
			return;
		}
		if (hasScheduleConflict(targetActivity.getExternalId(), targetActivity.getScheduledAt(), userId)) {
			throw new DomainException(
				"SCHEDULE_CONFLICT",
				"El usuario ya participa en otra actividad programada en ese horario.",
				409
			);
		}
	}

	private boolean hasScheduleConflict(UUID targetExternalId, Instant scheduledAt, UUID userId) {
		List<Activity> userActivities = new ArrayList<>(activityRepository.findActivitiesByParticipantUserId(userId));
		for (Activity organizerActivity : activityRepository.findActivitiesByOrganizerId(userId)) {
			if (userActivities.stream().noneMatch(a -> Objects.equals(a.getExternalId(), organizerActivity.getExternalId()))) {
				userActivities.add(organizerActivity);
			}
		}

		for (Activity existing : userActivities) {
			if (Objects.equals(existing.getExternalId(), targetExternalId)) {
				continue;
			}
			if (existing.getStatus() == ActivityStatus.CANCELADA || existing.getStatus() == ActivityStatus.FINALIZADA) {
				continue;
			}
			if (existing.getScheduledAt() == null) {
				continue;
			}

			if (scheduledAt.equals(existing.getScheduledAt())) {
				return true;
			}
		}
		return false;
	}
}
