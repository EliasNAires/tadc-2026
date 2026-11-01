package tacs.backend.api.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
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
import jakarta.validation.Valid;
import tacs.backend.api.dto.request.WeatherProviderPreferenceRequest;
import tacs.backend.api.dto.response.ApiErrorResponse;
import tacs.backend.api.dto.response.ItemsResponse;
import tacs.backend.api.dto.response.MyActivityItemResponse;
import tacs.backend.api.dto.response.WeatherProviderPreferenceResponse;
import tacs.backend.application.query.GetMyActivitiesQuery;
import tacs.backend.application.service.ActivityService;
import tacs.backend.application.service.WeatherProviderPreferenceService;
import tacs.backend.domain.model.User;
import tacs.backend.infrastructure.security.CurrentUser;

@RestController
@RequestMapping("/api/users/me")
@SecurityRequirement(name = "bearerAuth")
public class UserMeController {

	private final ActivityService activityService;
	private final WeatherProviderPreferenceService weatherProviderPreferenceService;

	public UserMeController(
		ActivityService activityService,
		WeatherProviderPreferenceService weatherProviderPreferenceService
	) {
		this.activityService = activityService;
		this.weatherProviderPreferenceService = weatherProviderPreferenceService;
	}

	@GetMapping("/activities")
	@Operation(summary = "Listar mis actividades (organizo / participo)")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Actividades que el usuario organiza o en las que participa"),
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
	public ItemsResponse<MyActivityItemResponse> myActivities(
		@RequestParam(defaultValue = "all") String filter,
		@CurrentUser User user
	) {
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

	@GetMapping("/weather-provider")
	@Operation(summary = "Ver qué proveedor de clima usa la aplicación para mí")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Preferencia vigente del usuario autenticado"),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public WeatherProviderPreferenceResponse weatherProvider(@CurrentUser User user) {
		return new WeatherProviderPreferenceResponse(
			weatherProviderPreferenceService.get(user.getId()).name());
	}

	@PutMapping("/weather-provider")
	@Operation(summary = "Elegir qué proveedor de clima usa la aplicación para mí")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Preferencia persistida"),
		@ApiResponse(responseCode = "400", description = "VALIDATION_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public WeatherProviderPreferenceResponse updateWeatherProvider(
		@Valid @RequestBody WeatherProviderPreferenceRequest request,
		@CurrentUser User user
	) {
		return new WeatherProviderPreferenceResponse(
			weatherProviderPreferenceService.update(user.getId(), request.provider()).name());
	}
}
