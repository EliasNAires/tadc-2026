package tacs.backend.application.telegram.command;

import org.springframework.stereotype.Component;

import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.UserRepository;

@Component
public class JoinCallback extends TelegramCommand {

	private static final String PREFIX = "join:";

	private final JoinCommand joinCommand;

	public JoinCallback(
		TelegramBotGateway telegramBotGateway,
		UserRepository userRepository,
		JoinCommand joinCommand
	) {
		super(telegramBotGateway, userRepository);
		this.joinCommand = joinCommand;
	}

	@Override
	public String name() {
		return "join-callback";
	}

	@Override
	public boolean handlesCallback(String data) {
		return data != null && data.startsWith(PREFIX);
	}

	@Override
	public void executeCallback(long chatId, String data, User user) {
		joinCommand.join(chatId, user, data.substring(PREFIX.length()).trim());
	}
}
