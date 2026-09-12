package tacs.backend.application.telegram.command;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import tacs.backend.application.command.LoginUserCommand;
import tacs.backend.application.service.AuthService;
import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.application.telegram.TelegramHtml;
import tacs.backend.application.telegram.TelegramLoginSessionStore;
import tacs.backend.application.telegram.TelegramLoginSessionStore.Draft;
import tacs.backend.application.telegram.TelegramLoginSessionStore.Step;
import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.UserRepository;

@Component
@Order(2)
public class LoginCommand extends TelegramCommand {

	private static final String ASK_EMAIL = """
		Para usar el bot, vinculá este chat a tu cuenta PlanCast.

		Mandame tu email.
		""";

	private static final String ASK_PASSWORD = """
		Ahora mandame tu contraseña.
		No la guardamos ni la mostramos en el chat.
		""";

	private static final String INVALID = """
		No pude iniciar sesión. Revisá el email y la contraseña e intentá de nuevo con /login.
		""";

	private final TelegramLoginSessionStore loginSessions;
	private final AuthService authService;

	public LoginCommand(
		TelegramBotGateway telegramBotGateway,
		UserRepository userRepository,
		TelegramLoginSessionStore loginSessions,
		AuthService authService
	) {
		super(telegramBotGateway, userRepository);
		this.loginSessions = loginSessions;
		this.authService = authService;
	}

	@Override
	public String name() {
		return "login";
	}

	@Override
	public String menuDescription() {
		return "Vincular tu cuenta PlanCast";
	}

	@Override
	public void execute(long chatId, String argument) {
		loginSessions.put(chatId, new Draft(Step.AWAITING_EMAIL, null));
		reply(chatId, ASK_EMAIL);
	}

	public boolean continueDraft(long chatId, String text) {
		var draft = loginSessions.get(chatId);
		if (draft.isEmpty()) {
			return false;
		}
		continueLogin(chatId, draft.get(), text);
		return true;
	}

	private void continueLogin(long chatId, Draft draft, String text) {
		if (draft.step() == Step.AWAITING_PASSWORD) {
			loginSessions.clear(chatId);
			try {
				AuthService.AuthResult result = authService.login(new LoginUserCommand(draft.email(), text));
				linkChat(chatId, result.user());
				reply(chatId, loginOk(result.user().getUsername(), result.user().getEmail()));
			}
			catch (DomainException ex) {
				reply(chatId, INVALID);
			}
			return;
		}
		loginSessions.put(chatId, new Draft(Step.AWAITING_PASSWORD, text.trim()));
		reply(chatId, ASK_PASSWORD);
	}

	private static String loginOk(String username, String email) {
		return """
			Listo, %s. Este chat quedó vinculado a %s.

			Ya podés usar /buscar, /join, /clima y /mis. También te van a llegar avisos acá.
			""".formatted(TelegramHtml.escape(username), TelegramHtml.escape(email));
	}

	private void linkChat(long chatId, User user) {
		userRepository.findByTelegramChatId(chatId).ifPresent(previous -> {
			if (!previous.getId().equals(user.getId())) {
				previous.setTelegramChatId(null);
				userRepository.save(previous);
			}
		});
		user.setTelegramChatId(chatId);
		userRepository.save(user);
	}
}
