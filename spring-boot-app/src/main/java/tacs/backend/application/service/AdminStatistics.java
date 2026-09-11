package tacs.backend.application.service;

import java.util.Map;

import tacs.backend.domain.model.ActivityStatus;

public record AdminStatistics(
	long activitiesTotal,
	long activitiesActiveToday,
	long usersTotal,
	long rescheduledLast7d,
	Map<ActivityStatus, Long> byStatus,
	long weatherObservationsTotal,
	long notificationsTotal
) {
}
