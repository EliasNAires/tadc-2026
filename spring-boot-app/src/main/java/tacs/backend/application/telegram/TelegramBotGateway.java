package tacs.backend.application.telegram;

import java.util.List;

/**
 * Puerto hacia Telegram Bot API. Los DTO snake_case del vendor quedan en infraestructura.
 */
public interface TelegramBotGateway {

	void sendMessage(long chatId, String htmlText, List<List<TelegramInlineButton>> inlineKeyboard);

	void answerCallbackQuery(String callbackQueryId);

	void setWebhook(String url, String secretToken);

	void setMyCommands(List<TelegramBotCommand> commands);
}
