package tacs.backend.api.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import tacs.backend.api.dto.request.MarkNotificationsReadRequest;
import tacs.backend.api.dto.response.ItemsResponse;
import tacs.backend.api.dto.response.MarkNotificationReadResponse;
import tacs.backend.api.dto.response.MarkNotificationsReadResponse;
import tacs.backend.api.dto.response.NotificationItemResponse;
import tacs.backend.application.service.NotificationService;
import tacs.backend.domain.model.User;
import tacs.backend.infrastructure.security.CurrentUserService;

@RestController
@RequestMapping("/api/users/me/notifications")
@SecurityRequirement(name = "bearerAuth")
public class NotificationController {

	private final NotificationService notificationService;
	private final CurrentUserService currentUserService;

	public NotificationController(
		NotificationService notificationService,
		CurrentUserService currentUserService
	) {
		this.notificationService = notificationService;
		this.currentUserService = currentUserService;
	}

	@GetMapping
	@Operation(summary = "Listar notificaciones del usuario autenticado")
	public ItemsResponse<NotificationItemResponse> list(
		@RequestParam(defaultValue = "false") boolean read
	) {
		User user = currentUserService.requireUser();
		List<NotificationItemResponse> items = notificationService.listByUser(user.getId(), read).stream()
			.map(item -> new NotificationItemResponse(
				item.externalId(),
				item.type(),
				item.read(),
				item.createdAt(),
				item.activityExternalId(),
				item.votingExternalId(),
				item.title(),
				item.cta()
			))
			.toList();
		return new ItemsResponse<>(items);
	}

	@PatchMapping("/{externalId}/read")
	@Operation(summary = "Marcar una notificación como leída")
	public MarkNotificationReadResponse markRead(@PathVariable UUID externalId) {
		User user = currentUserService.requireUser();
		var item = notificationService.markRead(externalId, user.getId());
		return new MarkNotificationReadResponse(item.externalId(), true);
	}

	@PostMapping("/read")
	@Operation(summary = "Marcar notificaciones seleccionadas como leídas")
	public MarkNotificationsReadResponse markReadBulk(@RequestBody MarkNotificationsReadRequest request) {
		User user = currentUserService.requireUser();
		List<UUID> externalIds = request == null ? List.of() : request.externalIds();
		int updated = notificationService.markReadBulk(externalIds, user.getId());
		return new MarkNotificationsReadResponse(updated);
	}
}
