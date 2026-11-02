package tacs.backend.application.telegram.command;

import org.springframework.stereotype.Component;

import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.UserRepository;

@Component
public class ClimaCallback extends TelegramCommand {

	private static final String PREFIX = "clima:";

	private final ClimaCommand climaCommand;

	public ClimaCallback(
		TelegramBotGateway telegramBotGateway,
		UserRepository userRepository,
		ClimaCommand climaCommand
	) {
		super(telegramBotGateway, userRepository);
		this.climaCommand = climaCommand;
	}

	@Override
	public String name() {
		return "clima-callback";
	}

	@Override
	public boolean handlesCallback(String data) {
		return data != null && data.startsWith(PREFIX);
	}

	@Override
	public void executeCallback(long chatId, String data, User user) {
		climaCommand.show(chatId, data.substring(PREFIX.length()).trim(), user);
	}
}
