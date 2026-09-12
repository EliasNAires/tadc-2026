package tacs.backend.application.telegram.command;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.domain.port.UserRepository;

@Component
@Order(4)
public class BuscarCommand extends TelegramCommand {

	private final TelegramActivityBrowser activityBrowser;

	public BuscarCommand(
		TelegramBotGateway telegramBotGateway,
		UserRepository userRepository,
		TelegramActivityBrowser activityBrowser
	) {
		super(telegramBotGateway, userRepository);
		this.activityBrowser = activityBrowser;
	}

	@Override
	public String name() {
		return "buscar";
	}

	@Override
	public String menuDescription() {
		return "Ver actividades abiertas";
	}

	@Override
	public void execute(long chatId, String argument) {
		if (requireLinked(chatId).isEmpty()) {
			return;
		}
		activityBrowser.listOpen(chatId, null, false);
	}
}
