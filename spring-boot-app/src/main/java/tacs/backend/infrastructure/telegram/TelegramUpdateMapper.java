package tacs.backend.infrastructure.telegram;

import tacs.backend.application.telegram.IncomingTelegramUpdate;
import tacs.backend.infrastructure.telegram.TelegramBotClient.CallbackQueryDto;
import tacs.backend.infrastructure.telegram.TelegramBotClient.ChatDto;
import tacs.backend.infrastructure.telegram.TelegramBotClient.MessageDto;
import tacs.backend.infrastructure.telegram.TelegramBotClient.UpdateDto;

public final class TelegramUpdateMapper {

	private TelegramUpdateMapper() {
	}

	public static IncomingTelegramUpdate toIncoming(UpdateDto dto) {
		if (dto == null) {
			return null;
		}
		if (dto.callbackQuery() != null) {
			CallbackQueryDto callback = dto.callbackQuery();
			ChatDto chat = callback.message() == null ? null : callback.message().chat();
			return new IncomingTelegramUpdate(
				dto.updateId(),
				chat == null ? null : chat.id(),
				chat == null ? null : chat.type(),
				null,
				callback.id(),
				callback.data()
			);
		}
		MessageDto message = dto.message();
		ChatDto chat = message == null ? null : message.chat();
		return new IncomingTelegramUpdate(
			dto.updateId(),
			chat == null ? null : chat.id(),
			chat == null ? null : chat.type(),
			message == null ? null : message.text(),
			null,
			null
		);
	}
}
