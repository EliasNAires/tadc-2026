package tacs.backend.infrastructure.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import tacs.backend.application.telegram.TelegramBotCommand;
import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.application.telegram.TelegramInlineButton;
import tacs.backend.application.telegram.command.TelegramCommandCatalog;
import tacs.backend.config.TelegramProperties;

class TelegramLifecycleTest {

	@Test
	void webhookModeRegistersWebhook() {
		TelegramProperties properties = activeProperties();
		RecordingGateway gateway = new RecordingGateway();
		TelegramCommandCatalog catalog = mock(TelegramCommandCatalog.class);
		List<TelegramBotCommand> menu = List.of(new TelegramBotCommand("start", "Bienvenida y comandos"));
		when(catalog.menu()).thenReturn(menu);
		new TelegramWebhookInitializer(properties, gateway, catalog).register();

		assertThat(gateway.setWebhook).isTrue();
		assertThat(gateway.commands).isEqualTo(menu);
	}

	@Test
	void validatorFailsWhenTokenWithoutWebhookUrl() {
		TelegramProperties properties = new TelegramProperties();
		properties.setBotToken("token");
		assertThatThrownBy(() -> TelegramWebhookInitializer.validateOrFail(properties))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("PLANCAST_TELEGRAM_WEBHOOK_URL");
	}

	@Test
	void validatorFailsWhenWebhookMissesSecret() {
		TelegramProperties properties = new TelegramProperties();
		properties.setBotToken("token");
		properties.setWebhookUrl("https://example.test/api/telegram/webhook");
		properties.setWebhookSecret("");
		assertThatThrownBy(() -> TelegramWebhookInitializer.validateOrFail(properties))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("PLANCAST_TELEGRAM_WEBHOOK_SECRET");
	}

	@Test
	void validatorFailsWhenUrlIsNotHttps() {
		TelegramProperties properties = new TelegramProperties();
		properties.setBotToken("token");
		properties.setWebhookUrl("http://localhost:8080/api/telegram/webhook");
		properties.setWebhookSecret("secret");
		assertThatThrownBy(() -> TelegramWebhookInitializer.validateOrFail(properties))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("https");
	}

	@Test
	void disabledDoesNotCallGatewayOnStartup() {
		TelegramProperties properties = new TelegramProperties();
		TelegramBotGateway gateway = mock(TelegramBotGateway.class);
		TelegramCommandCatalog catalog = mock(TelegramCommandCatalog.class);
		new TelegramWebhookInitializer(properties, gateway, catalog).register();
		verify(gateway, never()).setWebhook(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
	}

	private static TelegramProperties activeProperties() {
		TelegramProperties properties = new TelegramProperties();
		properties.setBotToken("token");
		properties.setWebhookUrl("https://example.test/api/telegram/webhook");
		properties.setWebhookSecret("secret");
		return properties;
	}

	private static final class RecordingGateway implements TelegramBotGateway {
		boolean setWebhook;
		List<TelegramBotCommand> commands = List.of();

		@Override
		public void sendMessage(long chatId, String htmlText, List<List<TelegramInlineButton>> inlineKeyboard) {
		}

		@Override
		public void answerCallbackQuery(String callbackQueryId) {
		}

		@Override
		public void setWebhook(String url, String secretToken) {
			setWebhook = true;
		}

		@Override
		public void setMyCommands(List<TelegramBotCommand> commands) {
			this.commands = commands;
		}
	}
}
