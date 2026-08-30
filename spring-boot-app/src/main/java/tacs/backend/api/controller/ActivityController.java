package tacs.backend.api.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import tacs.backend.api.dto.request.CreateActivityRequest;
import tacs.backend.api.dto.request.AddReschedulingOptionRequest;
import tacs.backend.api.dto.response.ActivityResponse;
import tacs.backend.api.dto.response.ActivitySummaryResponse;
import tacs.backend.api.dto.response.AddReschedulingOptionResponse;
import tacs.backend.api.dto.response.CancelActivityResponse;
import tacs.backend.api.dto.response.JoinActivityResponse;
import tacs.backend.api.dto.response.JoinPreviewResponse;
import tacs.backend.api.dto.response.PageResponse;
import tacs.backend.api.dto.response.VotingOptionResponse;
import tacs.backend.api.dto.response.WeatherForecastResponse;
import tacs.backend.api.mapper.ActivityMapper;
import tacs.backend.application.command.CreateActivityCommand;
import tacs.backend.application.query.SearchActivitiesQuery;
import tacs.backend.application.service.ActivityService;
import tacs.backend.application.service.VotingService;
import tacs.backend.application.service.WeatherService;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.User;
import tacs.backend.infrastructure.security.CurrentUserService;

@RestController
@RequestMapping("/api/activities")
@SecurityRequirement(name = "bearerAuth")
public class ActivityController {

	private final ActivityService activityService;
	private final WeatherService weatherService;
	private final VotingService votingService;
	private final CurrentUserService currentUserService;

	public ActivityController(
		ActivityService activityService,
		WeatherService weatherService,
		VotingService votingService,
		CurrentUserService currentUserService
	) {
		this.activityService = activityService;
		this.weatherService = weatherService;
		this.votingService = votingService;
		this.currentUserService = currentUserService;
	}

	@PostMapping
	@Operation(summary = "Crear actividad")
	public ResponseEntity<ActivityResponse> create(@Valid @RequestBody CreateActivityRequest request) {
		User organizer = currentUserService.requireUser();
		Activity activity = activityService.create(toCommand(request, organizer.getId()));
		return ResponseEntity.status(HttpStatus.CREATED).body(ActivityMapper.toResponse(activity, organizer, organizer.getId()));
	}

	@GetMapping
	@Operation(summary = "Buscar actividades")
	public PageResponse<ActivitySummaryResponse> search(
		@RequestParam(required = false) String type,
		@RequestParam(required = false) String location,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "20") int size
	) {
		currentUserService.requireAuthenticated();
		List<Activity> activities = activityService.search(new SearchActivitiesQuery(type, location, date, page, size));
		List<ActivitySummaryResponse> items = activities.stream().map(ActivityMapper::toSummary).toList();
		return PageResponse.of(items, page, size);
	}

	@GetMapping("/{externalId}")
	@Operation(summary = "Detalle de actividad")
	public ActivityResponse get(@PathVariable UUID externalId) {
		User currentUser = currentUserService.requireUser();
		Activity activity = activityService.getByExternalId(externalId);
		User organizer = activityService.requireOrganizer(activity);
		return ActivityMapper.toResponse(activity, organizer, currentUser.getId());
	}

	@PostMapping("/{externalId}/cancel")
	@Operation(summary = "Cancelar actividad (organizador)")
	public CancelActivityResponse cancel(@PathVariable UUID externalId) {
		User organizer = currentUserService.requireUser();
		Activity activity = activityService.cancel(externalId, organizer.getId());
		return new CancelActivityResponse(activity.getExternalId(), activity.getStatus().name());
	}

	@GetMapping("/{externalId}/join")
	@SecurityRequirements
	@Operation(summary = "Preview público para sumarse a una actividad")
	public JoinPreviewResponse joinPreview(@PathVariable UUID externalId) {
		Activity activity = activityService.getJoinPreview(externalId);
		return ActivityMapper.toJoinPreview(activity);
	}

	@PostMapping("/{externalId}/participants")
	@Operation(summary = "Sumarse a una actividad")
	public ResponseEntity<JoinActivityResponse> join(@PathVariable UUID externalId) {
		User user = currentUserService.requireUser();
		Activity activity = activityService.join(externalId, user.getId());
		return ResponseEntity.status(HttpStatus.CREATED).body(ActivityMapper.toJoinResponse(activity, user.getId()));
	}

	@DeleteMapping("/{externalId}/participants/me")
	@Operation(summary = "Bajarse de una actividad")
	public ResponseEntity<Void> leave(@PathVariable UUID externalId) {
		User user = currentUserService.requireUser();
		activityService.leave(externalId, user.getId());
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/{externalId}/weather")
	@Operation(summary = "Consultar pronóstico de una actividad")
	public WeatherForecastResponse weather(@PathVariable UUID externalId) {
		currentUserService.requireAuthenticated();
		return ActivityMapper.toWeatherResponse(weatherService.getForecast(externalId));
	}

	@PostMapping("/{externalId}/rescheduling-options")
	@Operation(summary = "Agregar alternativa manual de reprogramación (organizador)")
	public ResponseEntity<AddReschedulingOptionResponse> addReschedulingOption(
		@PathVariable UUID externalId,
		@Valid @RequestBody AddReschedulingOptionRequest request
	) {
		User organizer = currentUserService.requireUser();
		VotingService.ManualOptionResult result =
			votingService.addManualOption(externalId, request.proposedAt(), organizer.getId());
		return ResponseEntity.status(HttpStatus.CREATED).body(new AddReschedulingOptionResponse(
			result.voting().getExternalId(),
			new VotingOptionResponse(
				result.option().getExternalId(),
				result.option().getProposedAt(),
				result.option().getSource().name()
			)
		));
	}

	private static CreateActivityCommand toCommand(CreateActivityRequest request, String organizerUserId) {
		return new CreateActivityCommand(
			request.title(),
			request.description(),
			request.activityType(),
			request.locationName(),
			request.latitude(),
			request.longitude(),
			request.scheduledAt(),
			request.minParticipants(),
			request.maxParticipants(),
			request.warningAnticipation(),
			request.joinClosesHoursBefore(),
			request.leaveClosesHoursBefore(),
			request.votingClosesHoursBefore(),
			request.requiredQuorum(),
			request.maxRainProbability(),
			request.minTemperature(),
			request.maxTemperature(),
			request.maxWindSpeed(),
			request.maxDaysAfter(),
			request.allowedFrom(),
			request.allowedTo(),
			organizerUserId
		);
	}
}
