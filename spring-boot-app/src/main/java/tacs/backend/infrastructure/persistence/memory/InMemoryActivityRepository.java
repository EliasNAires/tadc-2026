package tacs.backend.infrastructure.persistence.memory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityParticipant;
import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.infrastructure.persistence.IdGenerator;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryActivityRepository implements ActivityRepository {

	private static final Set<ActivityStatus> SEARCHABLE_STATUSES = EnumSet.of(
		ActivityStatus.PROPUESTA,
		ActivityStatus.CONFIRMADA,
		ActivityStatus.REPROGRAMADA
	);

	private final Map<String, Activity> byId = new ConcurrentHashMap<>();
	private final Map<UUID, String> byExternalId = new ConcurrentHashMap<>();
	/** Índice invertido: userId interno → activityIds (HU-12 / F-015). */
	private final Map<UUID, ConcurrentHashMap.KeySetView<String, Boolean>> byParticipantUserId = new ConcurrentHashMap<>();

	@Override
	public Activity save(Activity activity) {
		if (activity.getId() == null) {
			activity.setId(IdGenerator.newInternalId());
		}
		if (activity.getExternalId() == null) {
			activity.setExternalId(IdGenerator.newExternalId());
		}

		Activity previous = byId.get(activity.getId());
		if (previous != null) {
			removeFromParticipantIndex(previous);
		}

		byId.put(activity.getId(), activity);
		byExternalId.put(activity.getExternalId(), activity.getId());
		indexParticipants(activity);
		return activity;
	}

	@Override
	public Optional<Activity> findById(String id) {
		return Optional.ofNullable(byId.get(id));
	}

	@Override
	public Optional<Activity> findByExternalId(UUID externalId) {
		return Optional.ofNullable(byExternalId.get(externalId)).flatMap(this::findById);
	}

	@Override
	public List<Activity> findAll() {
		return new ArrayList<>(byId.values());
	}

	@Override
	public List<Activity> findByStatusInAndScheduledAtBetween(
		List<ActivityStatus> statuses,
		Instant from,
		Instant to
	) {
		return byId.values().stream()
			.filter(a -> statuses.contains(a.getStatus()))
			.filter(a -> a.getScheduledAt() != null)
			.filter(a -> !a.getScheduledAt().isBefore(from) && !a.getScheduledAt().isAfter(to))
			.toList();
	}

	@Override
	public List<Activity> findActivitiesByParticipantUserId(UUID userId) {
		var ids = byParticipantUserId.get(userId);
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}
		List<Activity> result = new ArrayList<>();
		for (String activityId : ids) {
			Activity activity = byId.get(activityId);
			if (activity != null) {
				result.add(activity);
			}
		}
		return result;
	}

	@Override
	public List<Activity> findActivitiesByOrganizerId(UUID organizerId) {
		return byId.values().stream()
			.filter(activity -> organizerId.equals(activity.getOrganizerId()))
			.toList();
	}

	@Override
	public List<Activity> findByCriteria(String type, String location, LocalDate date) {
		String normalizedType = StringUtils.hasText(type) ? type.trim() : null;
		String normalizedLocation = StringUtils.hasText(location)
			? location.trim().toLowerCase(Locale.ROOT)
			: null;

		return byId.values().stream()
			.filter(activity -> SEARCHABLE_STATUSES.contains(activity.getStatus()))
			.filter(activity -> normalizedType == null || normalizedType.equals(activity.getActivityType()))
			.filter(activity -> matchesLocation(activity, normalizedLocation))
			.filter(activity -> matchesDate(activity, date))
			.sorted(Comparator.comparing(Activity::getScheduledAt, Comparator.nullsLast(Comparator.naturalOrder())))
			.toList();
	}

	private static boolean matchesLocation(Activity activity, String normalizedLocation) {
		if (normalizedLocation == null) {
			return true;
		}
		String locationName = activity.getLocationName();
		return locationName != null && locationName.toLowerCase(Locale.ROOT).contains(normalizedLocation);
	}

	private static boolean matchesDate(Activity activity, LocalDate date) {
		if (date == null || activity.getScheduledAt() == null) {
			return date == null;
		}
		LocalDate scheduledDay = activity.getScheduledAt().atZone(ZoneOffset.UTC).toLocalDate();
		return date.equals(scheduledDay);
	}

	private void indexParticipants(Activity activity) {
		for (ActivityParticipant participant : activity.getParticipants()) {
			byParticipantUserId
				.computeIfAbsent(participant.getUserId(), key -> ConcurrentHashMap.newKeySet())
				.add(activity.getId());
		}
	}

	private void removeFromParticipantIndex(Activity activity) {
		for (ActivityParticipant participant : activity.getParticipants()) {
			var ids = byParticipantUserId.get(participant.getUserId());
			if (ids != null) {
				ids.remove(activity.getId());
			}
		}
	}

	@Override
	public boolean existsByTitleAndOrganizerId(String title, UUID organizerId) {
		if (title == null || organizerId == null) {
			return false;
		}
		String normalizedTitle = title.trim().toLowerCase(Locale.ROOT);
		return byId.values().stream()
			.anyMatch(activity ->
				organizerId.equals(activity.getOrganizerId()) &&
				activity.getTitle() != null &&
				activity.getTitle().trim().toLowerCase(Locale.ROOT).equals(normalizedTitle)
			);
	}

	@Override
	public List<Activity> findByOrganizerIdAndScheduledDate(UUID organizerId, LocalDate date) {
		if (organizerId == null || date == null) {
			return List.of();
		}
		return byId.values().stream()
			.filter(activity -> organizerId.equals(activity.getOrganizerId()))
			.filter(activity -> {
				if (activity.getScheduledAt() == null) {
					return false;
				}
				LocalDate scheduledDay = activity.getScheduledAt().atZone(ZoneOffset.UTC).toLocalDate();
				return date.equals(scheduledDay);
			})
			.toList();
	}

	@Override
	public long count() {
		return byId.size();
	}

	@Override
	public Map<ActivityStatus, Long> countGroupedByStatus() {
		return byId.values().stream()
			.filter(activity -> activity.getStatus() != null)
			.collect(Collectors.groupingBy(
				Activity::getStatus,
				() -> new EnumMap<>(ActivityStatus.class),
				Collectors.counting()
			));
	}

	@Override
	public long countActiveOnUtcDay(LocalDate utcDay) {
		if (utcDay == null) {
			return 0;
		}
		return byId.values().stream()
			.filter(activity -> activity.getScheduledAt() != null && activity.getStatus() != null)
			.filter(activity -> activity.getStatus() != ActivityStatus.CANCELADA
				&& activity.getStatus() != ActivityStatus.FINALIZADA)
			.filter(activity -> utcDay.equals(activity.getScheduledAt().atZone(ZoneOffset.UTC).toLocalDate()))
			.count();
	}

	@Override
	public long countRescheduledSince(Instant since) {
		if (since == null) {
			return 0;
		}
		return byId.values().stream()
			.filter(activity -> activity.getStatus() == ActivityStatus.REPROGRAMADA)
			.filter(activity -> activity.getUpdatedAt() != null && !activity.getUpdatedAt().isBefore(since))
			.count();
	}
}
