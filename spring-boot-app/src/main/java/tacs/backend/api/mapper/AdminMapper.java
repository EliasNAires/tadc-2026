package tacs.backend.api.mapper;

import java.util.List;

import tacs.backend.api.dto.response.AdminStatisticsResponse;
import tacs.backend.api.dto.response.HttpClientStatisticsResponse;
import tacs.backend.api.dto.response.HttpClientStatusHistoryResponse;
import tacs.backend.api.dto.response.HttpClientStatusPointResponse;
import tacs.backend.api.dto.response.PageResponse;
import tacs.backend.api.dto.response.UserResponse;
import tacs.backend.api.dto.response.WeatherCacheRatioResponse;
import tacs.backend.api.dto.response.WeatherCachesResponse;
import tacs.backend.application.service.AdminStatistics;
import tacs.backend.application.service.HttpClientStatistics;
import tacs.backend.domain.model.HttpClientAvailability;
import tacs.backend.domain.model.HttpClientStatusPoint;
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
			statistics.notificationsTotal(),
			statistics.httpClients().stream().map(AdminMapper::toClient).toList(),
			new WeatherCachesResponse(
				new WeatherCacheRatioResponse(statistics.currentCacheHitRatio()),
				new WeatherCacheRatioResponse(statistics.legacyCacheHitRatio())
			)
		);
	}

	public static HttpClientStatusHistoryResponse toHistory(List<HttpClientStatusPoint> points) {
		return new HttpClientStatusHistoryResponse(points.stream().map(AdminMapper::toPoint).toList());
	}

	private static HttpClientStatisticsResponse toClient(HttpClientStatistics client) {
		return new HttpClientStatisticsResponse(
			client.name(),
			client.circuitBreaker(),
			client.status(),
			client.errors()
		);
	}

	private static HttpClientStatusPointResponse toPoint(HttpClientStatusPoint point) {
		return new HttpClientStatusPointResponse(
			point.at(),
			point.client(),
			point.circuitBreaker(),
			HttpClientAvailability.from(point.circuitBreaker())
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
