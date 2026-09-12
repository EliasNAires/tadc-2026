package tacs.backend.application.telegram;

public record IncomingTelegramUpdate(
	long updateId,
	Long chatId,
	String chatType,
	String text,
	String callbackQueryId,
	String callbackData
) {
	public boolean isPrivateChat() {
		return "private".equalsIgnoreCase(chatType);
	}

	public boolean isCallback() {
		return callbackQueryId != null && !callbackQueryId.isBlank();
	}
}
