package tacs.backend.infrastructure.telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.application.telegram.command.TelegramCommandCatalog;
import tacs.backend.config.TelegramProperties;

@Component
public class TelegramWebhookInitializer {

	private static final Logger log = LoggerFactory.getLogger(TelegramWebhookInitializer.class);

	private final TelegramProperties properties;
	private final TelegramBotGateway telegramBotGateway;
	private final TelegramCommandCatalog commands;

	public TelegramWebhookInitializer(
		TelegramProperties properties,
		TelegramBotGateway telegramBotGateway,
		TelegramCommandCatalog commands
	) {
		this.properties = properties;
		this.telegramBotGateway = telegramBotGateway;
		this.commands = commands;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void register() {
		if (!properties.isActive()) {
			return;
		}
		telegramBotGateway.setMyCommands(commands.menu());
		telegramBotGateway.setWebhook(properties.getWebhookUrl(), properties.getWebhookSecret());
		log.info("Telegram webhook registered at {}", properties.getWebhookUrl());
	}

	static void validateOrFail(TelegramProperties properties) {
		boolean token = StringUtils.hasText(properties.getBotToken());
		boolean url = StringUtils.hasText(properties.getWebhookUrl());
		boolean secret = StringUtils.hasText(properties.getWebhookSecret());
		if (!token && !url && !secret) {
			return;
		}
		if (!token || !url || !secret) {
			throw new IllegalStateException(
				"Telegram webhook requires PLANCAST_TELEGRAM_BOT_TOKEN, PLANCAST_TELEGRAM_WEBHOOK_URL and PLANCAST_TELEGRAM_WEBHOOK_SECRET"
			);
		}
		if (!properties.getWebhookUrl().startsWith("https://")) {
			throw new IllegalStateException("PLANCAST_TELEGRAM_WEBHOOK_URL must be an https URL");
		}
		String webhookSecret = properties.getWebhookSecret();
		if (webhookSecret.length() > 256 || !webhookSecret.matches("[A-Za-z0-9_-]+")) {
			throw new IllegalStateException(
				"PLANCAST_TELEGRAM_WEBHOOK_SECRET must be 1-256 characters [A-Za-z0-9_-]"
			);
		}
	}
}
