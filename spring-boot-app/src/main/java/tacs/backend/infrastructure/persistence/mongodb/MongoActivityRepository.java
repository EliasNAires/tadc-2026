package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.infrastructure.persistence.IdGenerator;

@Repository
@ConditionalOnProperty(name = "plancast.persistence", havingValue = "mongodb")
public class MongoActivityRepository implements ActivityRepository {

	private static final Set<ActivityStatus> SEARCHABLE_STATUSES = EnumSet.of(
		ActivityStatus.PROPUESTA,
		ActivityStatus.CONFIRMADA,
		ActivityStatus.REPROGRAMADA
	);

	private final SpringDataActivityMongoRepository springData;
	private final MongoTemplate mongoTemplate;

	public MongoActivityRepository(SpringDataActivityMongoRepository springData, MongoTemplate mongoTemplate) {
		this.springData = springData;
		this.mongoTemplate = mongoTemplate;
	}

	@Override
	public Activity save(Activity activity) {
		if (activity.getExternalId() == null) {
			activity.setExternalId(IdGenerator.newExternalId());
		}
		ActivityDocument saved = springData.save(DocumentMapper.toDocument(activity));
		return DocumentMapper.toDomain(saved);
	}

	@Override
	public Optional<Activity> findById(String id) {
		return springData.findById(DocumentMapper.toObjectId(id)).map(DocumentMapper::toDomain);
	}

	@Override
	public Optional<Activity> findByExternalId(UUID externalId) {
		return springData.findByExternalId(externalId).map(DocumentMapper::toDomain);
	}

	@Override
	public List<Activity> findAll() {
		return StreamSupport.stream(springData.findAll().spliterator(), false)
			.map(DocumentMapper::toDomain)
			.toList();
	}

	@Override
	public List<Activity> findByStatusInAndScheduledAtBetween(
		List<ActivityStatus> statuses,
		Instant from,
		Instant to
	) {
		return springData.findByStatusInAndScheduledAtBetween(statuses, from, to).stream()
			.map(DocumentMapper::toDomain)
			.toList();
	}

	@Override
	public List<Activity> findActivitiesByParticipantUserId(UUID userId) {
		return springData.findByParticipantsUserId(userId).stream()
			.map(DocumentMapper::toDomain)
			.toList();
	}

	@Override
	public List<Activity> findActivitiesByOrganizerId(UUID organizerId) {
		return springData.findByOrganizerId(organizerId).stream()
			.map(DocumentMapper::toDomain)
			.toList();
	}

	@Override
	public List<Activity> findByCriteria(String type, String location, LocalDate date) {
		Query query = new Query();
		query.addCriteria(Criteria.where("status").in(SEARCHABLE_STATUSES));

		if (StringUtils.hasText(type)) {
			query.addCriteria(Criteria.where("activityType").is(type.trim()));
		}
		if (StringUtils.hasText(location)) {
			String pattern = ".*" + Pattern.quote(location.trim()) + ".*";
			query.addCriteria(Criteria.where("locationName").regex(pattern, "i"));
		}
		if (date != null) {
			var start = date.atStartOfDay(ZoneOffset.UTC).toInstant();
			var end = date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
			query.addCriteria(Criteria.where("scheduledAt").gte(start).lt(end));
		}

		query.with(Sort.by(Sort.Direction.ASC, "scheduledAt"));
		return mongoTemplate.find(query, ActivityDocument.class).stream()
			.map(DocumentMapper::toDomain)
			.toList();
	}

	@Override
	public boolean existsByTitleAndOrganizerId(String title, UUID organizerId) {
		if (title == null || organizerId == null) {
			return false;
		}
		return springData.existsByTitleIgnoreCaseAndOrganizerId(title.trim(), organizerId);
	}

	@Override
	public List<Activity> findByOrganizerIdAndScheduledDate(UUID organizerId, LocalDate date) {
		if (organizerId == null || date == null) {
			return List.of();
		}
		var start = date.atStartOfDay(ZoneOffset.UTC).toInstant();
		var end = date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
		
		Query query = new Query();
		query.addCriteria(Criteria.where("organizerId").is(organizerId));
		query.addCriteria(Criteria.where("scheduledAt").gte(start).lt(end));
		
		return mongoTemplate.find(query, ActivityDocument.class).stream()
			.map(DocumentMapper::toDomain)
			.toList();
	}
}
