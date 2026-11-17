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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import tacs.backend.api.dto.request.CreateActivityRequest;
import tacs.backend.api.dto.request.AddReschedulingOptionRequest;
import tacs.backend.api.dto.response.ApiErrorResponse;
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
import tacs.backend.application.command.UpdateActivityCommand;
import tacs.backend.application.query.SearchActivitiesQuery;
import tacs.backend.application.service.ActivityService;
import tacs.backend.application.service.VotingService;
import tacs.backend.application.service.WeatherService;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.User;
import tacs.backend.infrastructure.security.CurrentUser;

@RestController
@RequestMapping("/api/activities")
@SecurityRequirement(name = "bearerAuth")
public class ActivityController {

	private final ActivityService activityService;
	private final WeatherService weatherService;
	private final VotingService votingService;

	public ActivityController(
		ActivityService activityService,
		WeatherService weatherService,
		VotingService votingService
	) {
		this.activityService = activityService;
		this.weatherService = weatherService;
		this.votingService = votingService;
	}

	@PostMapping
	@Operation(summary = "Crear actividad")
	@ApiResponses({
		@ApiResponse(responseCode = "201", description = "Actividad creada"),
		@ApiResponse(responseCode = "400", description = "VALIDATION_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "403", description = "SCHEDULE_CONFLICT",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public ResponseEntity<ActivityResponse> create(
		@Valid @RequestBody CreateActivityRequest request,
		@CurrentUser User organizer
	) {
		Activity activity = activityService.create(toCommand(request, organizer.getId()));
		return ResponseEntity.status(HttpStatus.CREATED).body(ActivityMapper.toResponse(activity, organizer, organizer.getId()));
	}

	@GetMapping
	@Operation(summary = "Buscar actividades")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Pagina de actividades; sin coincidencias devuelve items vacio"),
		@ApiResponse(responseCode = "400", description = "INVALID_QUERY_PARAMETER",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public PageResponse<ActivitySummaryResponse> search(
		@RequestParam(required = false) String type,
		@RequestParam(required = false) String location,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "20") int size
	) {
		var activities = activityService.search(new SearchActivitiesQuery(type, location, date, page, size));
		List<ActivitySummaryResponse> items = activities.items().stream().map(ActivityMapper::toSummary).toList();
		return new PageResponse<>(items, page, size, activities.total(), activities.pagination().totalPages(activities.total()));
	}

	@GetMapping("/{externalId}")
	@Operation(summary = "Detalle de actividad")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Detalle de la actividad"),
		@ApiResponse(responseCode = "404", description = "ACTIVITY_NOT_FOUND",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public ActivityResponse get(@PathVariable UUID externalId, @CurrentUser User currentUser) {
		Activity activity = activityService.getByExternalId(externalId);
		User organizer = activityService.requireOrganizer(activity);
		return ActivityMapper.toResponse(activity, organizer, currentUser.getId());
	}

	@PutMapping("/{externalId}")
	@Operation(summary = "Editar actividad (organizador o ADMIN)",
		description = "Mismo body que el alta. Autoriza al organizador o a un usuario con role ADMIN leido de base; "
			+ "el claim role del JWT no autoriza (ADR-041). No modifica organizerId, participants, status ni externalId.")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Actividad actualizada"),
		@ApiResponse(responseCode = "400", description = "VALIDATION_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "403", description = "ORGANIZER_REQUIRED, SCHEDULE_CONFLICT",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "404", description = "ACTIVITY_NOT_FOUND",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "409", description = "ACTIVITY_NOT_EDITABLE, VOTING_IN_PROGRESS",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public ActivityResponse update(
		@PathVariable UUID externalId,
		@Valid @RequestBody CreateActivityRequest request,
		@CurrentUser User currentUser
	) {
		Activity activity = activityService.update(toUpdateCommand(externalId, request, currentUser.getId()));
		User organizer = activityService.requireOrganizer(activity);
		return ActivityMapper.toResponse(activity, organizer, currentUser.getId());
	}

	@PostMapping("/{externalId}/cancel")
	@Operation(summary = "Cancelar actividad (organizador)")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Actividad cancelada"),
		@ApiResponse(responseCode = "403", description = "ORGANIZER_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "404", description = "ACTIVITY_NOT_FOUND",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "409", description = "LEAVE_DEADLINE_PASSED, ACTIVITY_ALREADY_CANCELLED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public CancelActivityResponse cancel(@PathVariable UUID externalId, @CurrentUser User organizer) {
		Activity activity = activityService.cancel(externalId, organizer.getId());
		return new CancelActivityResponse(activity.getExternalId(), activity.getStatus().name());
	}

	@GetMapping("/{externalId}/join")
	@SecurityRequirements
	@Operation(summary = "Preview público para sumarse a una actividad")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Datos minimos de la actividad para la landing de invitacion"),
		@ApiResponse(responseCode = "404", description = "ACTIVITY_NOT_FOUND",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public JoinPreviewResponse joinPreview(@PathVariable UUID externalId) {
		Activity activity = activityService.getJoinPreview(externalId);
		return ActivityMapper.toJoinPreview(activity);
	}

	@PostMapping("/{externalId}/participants")
	@Operation(summary = "Sumarse a una actividad")
	@ApiResponses({
		@ApiResponse(responseCode = "201", description = "Participacion registrada"),
		@ApiResponse(responseCode = "403", description = "SCHEDULE_CONFLICT",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "404", description = "ACTIVITY_NOT_FOUND",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "409", description = "ACTIVITY_FULL, ALREADY_PARTICIPATING, JOIN_DEADLINE_PASSED, ACTIVITY_ALREADY_CANCELLED, VOTING_IN_PROGRESS",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public ResponseEntity<JoinActivityResponse> join(@PathVariable UUID externalId, @CurrentUser User user) {
		Activity activity = activityService.join(externalId, user.getId());
		return ResponseEntity.status(HttpStatus.CREATED).body(ActivityMapper.toJoinResponse(activity, user.getId()));
	}

	@DeleteMapping("/{externalId}/participants/me")
	@Operation(summary = "Bajarse de una actividad")
	@ApiResponses({
		@ApiResponse(responseCode = "204", description = "Baja registrada; sin cuerpo de respuesta"),
		@ApiResponse(responseCode = "404", description = "ACTIVITY_NOT_FOUND, PARTICIPATION_NOT_FOUND",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "409", description = "LEAVE_DEADLINE_PASSED, ORGANIZER_CANNOT_LEAVE, ACTIVITY_ALREADY_CANCELLED, VOTING_IN_PROGRESS",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public ResponseEntity<Void> leave(@PathVariable UUID externalId, @CurrentUser User user) {
		activityService.leave(externalId, user.getId());
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/{externalId}/weather")
	@Operation(summary = "Consultar pronóstico de una actividad")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Pronostico; si los proveedores fallan devuelve evaluation UNAVAILABLE"),
		@ApiResponse(responseCode = "404", description = "ACTIVITY_NOT_FOUND",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public WeatherForecastResponse weather(@PathVariable UUID externalId, @CurrentUser User user) {
		return ActivityMapper.toWeatherResponse(weatherService.getForecast(externalId, user));
	}

	@PostMapping("/{externalId}/rescheduling-options")
	@Operation(summary = "Agregar alternativa manual de reprogramación (organizador)")
	@ApiResponses({
		@ApiResponse(responseCode = "201", description = "Alternativa agregada a la votacion abierta"),
		@ApiResponse(responseCode = "403", description = "ORGANIZER_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "404", description = "ACTIVITY_NOT_FOUND, VOTING_NOT_FOUND",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "409", description = "VOTING_NOT_OPEN, RESCHEDULING_OPTION_OUTSIDE_POLICY",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public ResponseEntity<AddReschedulingOptionResponse> addReschedulingOption(
		@PathVariable UUID externalId,
		@Valid @RequestBody AddReschedulingOptionRequest request,
		@CurrentUser User organizer
	) {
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

	private static CreateActivityCommand toCommand(CreateActivityRequest request, UUID organizerUserId) {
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

	private static UpdateActivityCommand toUpdateCommand(UUID externalId, CreateActivityRequest request, UUID actorUserId) {
		return new UpdateActivityCommand(
			externalId,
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
			actorUserId
		);
	}
}
