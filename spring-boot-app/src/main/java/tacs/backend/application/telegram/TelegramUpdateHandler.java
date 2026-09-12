package tacs.backend.application.telegram;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import tacs.backend.application.telegram.command.LoginCommand;
import tacs.backend.application.telegram.command.TelegramCommand;
import tacs.backend.application.telegram.command.TelegramCommandCatalog;
import tacs.backend.domain.port.UserRepository;

@Service
public class TelegramUpdateHandler {

	private static final Logger log = LoggerFactory.getLogger(TelegramUpdateHandler.class);
	private static final int PROCESSED_CAP = 5000;

	private final TelegramBotGateway telegramBotGateway;
	private final TelegramLoginSessionStore loginSessions;
	private final TelegramCommandCatalog commands;
	private final LoginCommand loginCommand;
	private final UserRepository userRepository;
	private final Set<Long> processedUpdateIds = ConcurrentHashMap.newKeySet();

	public TelegramUpdateHandler(
		TelegramBotGateway telegramBotGateway,
		TelegramLoginSessionStore loginSessions,
		TelegramCommandCatalog commands,
		LoginCommand loginCommand,
		UserRepository userRepository
	) {
		this.telegramBotGateway = telegramBotGateway;
		this.loginSessions = loginSessions;
		this.commands = commands;
		this.loginCommand = loginCommand;
		this.userRepository = userRepository;
	}

	public void handle(IncomingTelegramUpdate update) {
		if (update == null || !processedUpdateIds.add(update.updateId())) {
			return;
		}
		trimProcessed();
		if (!update.isPrivateChat() || update.chatId() == null) {
			return;
		}
		try {
			if (update.isCallback()) {
				telegramBotGateway.answerCallbackQuery(update.callbackQueryId());
				handleCallback(update);
				return;
			}
			handleMessage(update);
		}
		catch (RuntimeException ex) {
			log.warn("Telegram update {} failed: {}", update.updateId(), ex.getMessage());
			try {
				telegramBotGateway.sendMessage(update.chatId(), "Ocurrió un error interno.", List.of());
			}
			catch (RuntimeException sendEx) {
				log.warn("Could not send Telegram error message: {}", sendEx.getMessage());
			}
		}
	}

	private void handleCallback(IncomingTelegramUpdate update) {
		String data = update.callbackData() == null ? "" : update.callbackData();
		var user = userRepository.findByTelegramChatId(update.chatId());
		if (user.isEmpty()) {
			telegramBotGateway.sendMessage(update.chatId(), TelegramCommand.UNLINKED.trim(), List.of());
			return;
		}
		commands.findCallback(data)
			.ifPresent(command -> command.executeCallback(update.chatId(), data, user.get()));
	}

	private void handleMessage(IncomingTelegramUpdate update) {
		String text = update.text() == null ? "" : update.text().trim();
		if (text.isEmpty()) {
			return;
		}
		ParsedCommand parsed = parseCommand(text);
		if (parsed != null) {
			loginSessions.clear(update.chatId());
			commands.findSlash(parsed.name())
				.ifPresent(command -> command.execute(update.chatId(), parsed.argument()));
			return;
		}
		loginCommand.continueDraft(update.chatId(), text);
	}

	private void trimProcessed() {
		if (processedUpdateIds.size() > PROCESSED_CAP) {
			processedUpdateIds.clear();
		}
	}

	private static ParsedCommand parseCommand(String text) {
		if (!text.startsWith("/")) {
			return null;
		}
		String withoutSlash = text.substring(1).trim();
		int space = indexOfWhitespace(withoutSlash);
		String head = space < 0 ? withoutSlash : withoutSlash.substring(0, space);
		String argument = space < 0 ? "" : withoutSlash.substring(space).trim();
		int at = head.indexOf('@');
		String name = (at < 0 ? head : head.substring(0, at)).toLowerCase();
		if (name.isEmpty()) {
			return null;
		}
		return new ParsedCommand(name, argument);
	}

	private static int indexOfWhitespace(String value) {
		for (int i = 0; i < value.length(); i++) {
			if (Character.isWhitespace(value.charAt(i))) {
				return i;
			}
		}
		return -1;
	}

	private record ParsedCommand(String name, String argument) {
	}
}
