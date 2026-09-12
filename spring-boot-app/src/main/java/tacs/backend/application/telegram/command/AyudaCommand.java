package tacs.backend.application.telegram.command;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.domain.port.UserRepository;

@Component
@Order(8)
public class AyudaCommand extends TelegramCommand {

	private static final String HELP_EXTRA = "No puedo crear actividades, cancelar ni votar desde acá. Eso es en la web.";

	public AyudaCommand(TelegramBotGateway telegramBotGateway, UserRepository userRepository) {
		super(telegramBotGateway, userRepository);
	}

	@Override
	public String name() {
		return "ayuda";
	}

	@Override
	public String menuDescription() {
		return "Qué puedo hacer";
	}

	@Override
	public void execute(long chatId, String argument) {
		reply(chatId, StartCommand.WELCOME + "\n" + HELP_EXTRA);
	}
}
