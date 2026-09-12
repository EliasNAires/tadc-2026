package tacs.backend.api.controller;

import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import tacs.backend.api.dto.response.ApiErrorResponse;
import tacs.backend.application.telegram.IncomingTelegramUpdate;
import tacs.backend.application.telegram.TelegramUpdateHandler;
import tacs.backend.config.TelegramProperties;
import tacs.backend.domain.DomainException;
import tacs.backend.infrastructure.telegram.TelegramBotClient;
import tacs.backend.infrastructure.telegram.TelegramUpdateMapper;

@RestController
@RequestMapping("/api/telegram")
public class TelegramWebhookController {

	public static final String SECRET_HEADER = "X-Telegram-Bot-Api-Secret-Token";

	private final TelegramProperties properties;
	private final TelegramUpdateHandler telegramUpdateHandler;
	private final ObjectMapper objectMapper;
	private final Executor telegramUpdateExecutor;

	public TelegramWebhookController(
		TelegramProperties properties,
		TelegramUpdateHandler telegramUpdateHandler,
		ObjectMapper objectMapper,
		@Value("${plancast.telegram.process-updates-inline:false}") boolean processUpdatesInline
	) {
		this.properties = properties;
		this.telegramUpdateHandler = telegramUpdateHandler;
		this.objectMapper = objectMapper;
		this.telegramUpdateExecutor = processUpdatesInline
			? Runnable::run
			: Executors.newVirtualThreadPerTaskExecutor();
	}

	@PostMapping("/webhook")
	@SecurityRequirements
	@Operation(summary = "Webhook de Telegram Bot API")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Update aceptado"),
		@ApiResponse(responseCode = "400", description = "VALIDATION_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "INVALID_TELEGRAM_SECRET",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "404", description = "Webhook inactivo (bot sin token, URL o secreto)")
	})
	public ResponseEntity<Map<String, Object>> webhook(
		@RequestHeader(value = SECRET_HEADER, required = false) String secret,
		@RequestBody(required = false) String rawBody
	) {
		if (!properties.isActive()) {
			return ResponseEntity.notFound().build();
		}
		if (secret == null || !secret.equals(properties.getWebhookSecret())) {
			throw new DomainException(
				"INVALID_TELEGRAM_SECRET",
				"El secreto de Telegram es inválido.",
				401
			);
		}
		IncomingTelegramUpdate update = parse(rawBody);
		telegramUpdateExecutor.execute(() -> telegramUpdateHandler.handle(update));
		return ResponseEntity.ok(Map.of());
	}

	private IncomingTelegramUpdate parse(String rawBody) {
		if (rawBody == null || rawBody.isBlank()) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		try {
			TelegramBotClient.UpdateDto dto = objectMapper.readValue(rawBody, TelegramBotClient.UpdateDto.class);
			IncomingTelegramUpdate update = TelegramUpdateMapper.toIncoming(dto);
			if (update == null) {
				throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
			}
			return update;
		}
		catch (JsonProcessingException ex) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
	}
}
