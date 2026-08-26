package tacs.backend.api.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import tacs.backend.api.dto.response.ItemsResponse;
import tacs.backend.api.dto.response.MyActivityItemResponse;
import tacs.backend.application.query.GetMyActivitiesQuery;
import tacs.backend.application.service.ActivityService;
import tacs.backend.domain.model.User;
import tacs.backend.infrastructure.security.CurrentUserService;

@RestController
@RequestMapping("/api/users/me")
@SecurityRequirement(name = "bearerAuth")
public class UserMeController {

	private final ActivityService activityService;
	private final CurrentUserService currentUserService;

	public UserMeController(ActivityService activityService, CurrentUserService currentUserService) {
		this.activityService = activityService;
		this.currentUserService = currentUserService;
	}

	@GetMapping("/activities")
	@Operation(summary = "Listar mis actividades (organizo / participo)")
	public ItemsResponse<MyActivityItemResponse> myActivities(
		@RequestParam(defaultValue = "all") String filter
	) {
		User user = currentUserService.requireUser();
		List<MyActivityItemResponse> items = activityService
			.getMyActivities(new GetMyActivitiesQuery(user.getId(), filter))
			.stream()
			.map(item -> new MyActivityItemResponse(
				item.externalId(),
				item.title(),
				item.scheduledAt(),
				item.locationName(),
				item.status(),
				item.role(),
				item.openVotingExternalId()
			))
			.toList();
		return new ItemsResponse<>(items);
	}
}
