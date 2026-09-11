package tacs.backend.api.mapper;

import tacs.backend.api.dto.response.AdminStatisticsResponse;
import tacs.backend.api.dto.response.PageResponse;
import tacs.backend.api.dto.response.UserResponse;
import tacs.backend.application.service.AdminStatistics;
import tacs.backend.domain.model.PagedList;
import tacs.backend.domain.model.Pagination;
import tacs.backend.domain.model.User;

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
			statistics.weatherObservationsCached(),
			statistics.weatherByProvider(),
			statistics.notificationsTotal()
		);
	}

	public static PageResponse<UserResponse> toUserPage(PagedList<User> page) {
		Pagination pagination = page.pagination();
		return new PageResponse<>(
			page.items().stream().map(AuthMapper::toUserResponse).toList(),
			pagination.page(),
			pagination.size(),
			page.total(),
			pagination.totalPages(page.total())
		);
	}
}
