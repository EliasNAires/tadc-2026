package tacs.backend.application.telegram.command;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.application.telegram.TelegramLoginSessionStore;
import tacs.backend.domain.port.UserRepository;

@Component
@Order(3)
public class LogoutCommand extends TelegramCommand {

	private static final String DONE = """
		Listo, desvinculé este chat. Ya no te van a llegar avisos de PlanCast acá.

		Para volver a usarlo, /login.
		""";

	private final TelegramLoginSessionStore loginSessions;

	public LogoutCommand(
		TelegramBotGateway telegramBotGateway,
		UserRepository userRepository,
		TelegramLoginSessionStore loginSessions
	) {
		super(telegramBotGateway, userRepository);
		this.loginSessions = loginSessions;
	}

	@Override
	public String name() {
		return "logout";
	}

	@Override
	public String menuDescription() {
		return "Desvincular este chat";
	}

	@Override
	public void execute(long chatId, String argument) {
		userRepository.findByTelegramChatId(chatId).ifPresent(user -> {
			user.setTelegramChatId(null);
			userRepository.save(user);
		});
		loginSessions.clear(chatId);
		reply(chatId, DONE);
	}
}
