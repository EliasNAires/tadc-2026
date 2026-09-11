package tacs.backend.api.mapper;

import tacs.backend.api.dto.response.AdminStatisticsResponse;
import tacs.backend.application.service.AdminStatistics;

public final class AdminMapper {

	private AdminMapper() {
	}

	public static AdminStatisticsResponse toResponse(AdminStatistics statistics) {
		return new AdminStatisticsResponse(
			statistics.activitiesTotal(),
			statistics.activitiesActiveToday(),
			statistics.usersTotal(),
			statistics.rescheduledLast7d(),
			statistics.byStatus(),
			statistics.weatherObservationsTotal(),
			statistics.notificationsTotal()
		);
	}
}
