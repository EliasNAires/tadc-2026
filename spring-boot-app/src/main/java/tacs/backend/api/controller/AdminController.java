package tacs.backend.api.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
import tacs.backend.api.dto.request.AssignUserRoleRequest;
import tacs.backend.api.dto.response.AdminStatisticsResponse;
import tacs.backend.api.dto.response.ApiErrorResponse;
import tacs.backend.api.dto.response.HttpClientStatusHistoryResponse;
import tacs.backend.api.dto.response.PageResponse;
import tacs.backend.api.dto.response.UserResponse;
import tacs.backend.api.mapper.AdminMapper;
import tacs.backend.api.mapper.AuthMapper;
import tacs.backend.application.command.AssignUserRoleCommand;
import tacs.backend.application.query.ListAdminUsersQuery;
import tacs.backend.application.service.AdminStatisticsService;
import tacs.backend.application.service.AdminUsersService;
import tacs.backend.domain.model.Pagination;
import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.infrastructure.security.CurrentUser;

@RestController
@RequestMapping("/api/admin")
@SecurityRequirement(name = "bearerAuth")
public class AdminController {

	private final AdminStatisticsService adminStatisticsService;
	private final AdminUsersService adminUsersService;

	public AdminController(
		AdminStatisticsService adminStatisticsService,
		AdminUsersService adminUsersService
	) {
		this.adminStatisticsService = adminStatisticsService;
		this.adminUsersService = adminUsersService;
	}

	@GetMapping("/statistics")
	@Operation(summary = "Estadisticas de uso de la plataforma (solo ADMIN)")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Metricas de uso de la plataforma",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = AdminStatisticsResponse.class))),
		@ApiResponse(responseCode = "403", description = "ADMIN_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public AdminStatisticsResponse statistics() {
		return AdminMapper.toResponse(adminStatisticsService.get());
	}

	@GetMapping("/weather-providers/history")
	@Operation(summary = "Serie de estado de los clientes HTTP de clima (solo ADMIN)")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Cambios de estado del circuit breaker",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = HttpClientStatusHistoryResponse.class))),
		@ApiResponse(responseCode = "400", description = "INVALID_QUERY_PARAMETER",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "403", description = "ADMIN_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public HttpClientStatusHistoryResponse weatherProviderHistory(
		@RequestParam(required = false) String from,
		@RequestParam(required = false) String to
	) {
		return AdminMapper.toHistory(adminStatisticsService.history(from, to));
	}

	@GetMapping("/users")
	@Operation(summary = "Listar usuarios (solo ADMIN)")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Listado paginado de usuarios"),
		@ApiResponse(responseCode = "400", description = "INVALID_QUERY_PARAMETER",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "403", description = "ADMIN_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public PageResponse<UserResponse> listUsers(
		@RequestParam(required = false) String q,
		@RequestParam(required = false) Role role,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "20") int size
	) {
		return AdminMapper.toUserPage(adminUsersService.list(new ListAdminUsersQuery(q, role, new Pagination(page, size))));
	}

	@PatchMapping("/users/{id}/role")
	@Operation(summary = "Asignar o quitar el rol de administrador (solo ADMIN)")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Usuario actualizado",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = UserResponse.class))),
		@ApiResponse(responseCode = "400", description = "VALIDATION_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "403", description = "ADMIN_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "404", description = "USER_NOT_FOUND",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "409", description = "CANNOT_CHANGE_OWN_ROLE",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public UserResponse assignRole(
		@PathVariable UUID id,
		@Valid @RequestBody AssignUserRoleRequest request,
		@CurrentUser User actor
	) {
		return AuthMapper.toUserResponse(
			adminUsersService.assignRole(new AssignUserRoleCommand(actor.getId(), id, request.role()))
		);
	}
}
