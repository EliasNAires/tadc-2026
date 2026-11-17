package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;

import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.trace.StatusCode;
import tacs.backend.application.telemetry.SearchMetrics;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.PagedList;
import tacs.backend.domain.model.Pagination;
import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.model.BusinessTime;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.infrastructure.persistence.IdGenerator;

@Repository
public class MongoActivityRepository implements ActivityRepository {

	private static final Set<ActivityStatus> SEARCHABLE_STATUSES = EnumSet.of(
		ActivityStatus.PROPUESTA,
		ActivityStatus.CONFIRMADA,
		ActivityStatus.REPROGRAMADA
	);

	private final SpringDataActivityMongoRepository springData;
	private final MongoTemplate mongoTemplate;

	@Value("${plancast.observability.demo-search-failure:false}")
	private boolean demoSearchFailure;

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
	public PagedList<Activity> findByCriteria(String type, String location, LocalDate date, Pagination pagination) {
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
			var start = date.atStartOfDay(BusinessTime.ZONE).toInstant();
			var end = date.plusDays(1).atStartOfDay(BusinessTime.ZONE).toInstant();
			query.addCriteria(Criteria.where("scheduledAt").gte(start).lt(end));
		}

		if (demoSearchFailure) {
			var span = GlobalOpenTelemetry.getTracer("plancast.activities")
				.spanBuilder("activities.search.injected_failure").startSpan();
			span.setStatus(StatusCode.ERROR);
			span.end();
			throw new IllegalStateException("Controlled activity search failure");
		}
		long total = mongoTemplate.count(query, ActivityDocument.class);
		if (pagination.skip() >= total && pagination.skip() != 0) {
			return new PagedList<>(List.of(), pagination, total);
		}
		Query pageQuery = Query.of(query)
			.with(Sort.by(Sort.Direction.ASC, "scheduledAt", "_id"))
			.skip(pagination.skip())
			.limit(pagination.limit());
		long start = System.nanoTime();
		boolean success = false;
		List<ActivityDocument> documents;
		try {
			documents = mongoTemplate.find(pageQuery, ActivityDocument.class);
			success = true;
		} finally {
			SearchMetrics.mongo(start, success);
		}
		List<Activity> items = documents.stream()
			.map(DocumentMapper::toDomain)
			.toList();
		return new PagedList<>(items, pagination, total);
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
		var start = date.atStartOfDay(BusinessTime.ZONE).toInstant();
		var end = date.plusDays(1).atStartOfDay(BusinessTime.ZONE).toInstant();
		
		Query query = new Query();
		query.addCriteria(Criteria.where("organizerId").is(organizerId));
		query.addCriteria(Criteria.where("scheduledAt").gte(start).lt(end));
		
		return mongoTemplate.find(query, ActivityDocument.class).stream()
			.map(DocumentMapper::toDomain)
			.toList();
	}

	@Override
	public long count() {
		return springData.count();
	}

	@Override
	public Map<ActivityStatus, Long> countGroupedByStatus() {
		Aggregation aggregation = Aggregation.newAggregation(
			Aggregation.group("status").count().as("total")
		);
		AggregationResults<Document> results = mongoTemplate.aggregate(
			aggregation,
			mongoTemplate.getCollectionName(ActivityDocument.class),
			Document.class
		);
		Map<ActivityStatus, Long> grouped = new EnumMap<>(ActivityStatus.class);
		for (Document row : results) {
			Object rawId = row.get("_id");
			Number total = row.get("total", Number.class);
			if (rawId == null || total == null) {
				continue;
			}
			grouped.put(ActivityStatus.valueOf(rawId.toString()), total.longValue());
		}
		return grouped;
	}

	@Override
	public long countActiveOnDay(LocalDate day) {
		if (day == null) {
			return 0;
		}
		var start = day.atStartOfDay(BusinessTime.ZONE).toInstant();
		var end = day.plusDays(1).atStartOfDay(BusinessTime.ZONE).toInstant();
		Query query = new Query();
		query.addCriteria(Criteria.where("scheduledAt").gte(start).lt(end));
		query.addCriteria(Criteria.where("status").nin(ActivityStatus.CANCELADA, ActivityStatus.FINALIZADA));
		return mongoTemplate.count(query, ActivityDocument.class);
	}

	@Override
	public long countRescheduledSince(Instant since) {
		if (since == null) {
			return 0;
		}
		Query query = new Query();
		query.addCriteria(Criteria.where("status").is(ActivityStatus.REPROGRAMADA));
		query.addCriteria(Criteria.where("updatedAt").gte(since));
		return mongoTemplate.count(query, ActivityDocument.class);
	}
}
