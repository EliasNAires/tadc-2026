package tacs.backend.application.telegram.command;

import java.util.UUID;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import tacs.backend.application.service.ActivityService;
import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.application.telegram.TelegramHtml;
import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.UserRepository;

@Component
@Order(5)
public class JoinCommand extends TelegramCommand {

	private static final String USAGE = """
		Pasame el id de la actividad: /join &lt;id&gt;
		O buscá con /buscar y tocá Sumarme.
		""";

	private static final String INVALID_ID = """
		Ese id no es válido. Tiene que ser el UUID de la actividad.
		O buscá con /buscar y tocá Sumarme.
		""";

	private final ActivityService activityService;

	public JoinCommand(
		TelegramBotGateway telegramBotGateway,
		UserRepository userRepository,
		ActivityService activityService
	) {
		super(telegramBotGateway, userRepository);
		this.activityService = activityService;
	}

	@Override
	public String name() {
		return "join";
	}

	@Override
	public String menuDescription() {
		return "Sumarte a una actividad";
	}

	@Override
	public void execute(long chatId, String argument) {
		requireLinked(chatId).ifPresent(user -> join(chatId, user, argument));
	}

	static String joinButton(String title) {
		return "Sumarme a " + TelegramHtml.truncatedTitle(title);
	}

	void join(long chatId, User user, String rawId) {
		if (rawId == null || rawId.isBlank()) {
			reply(chatId, USAGE);
			return;
		}
		UUID externalId = parseUuid(rawId);
		if (externalId == null) {
			reply(chatId, INVALID_ID);
			return;
		}
		try {
			Activity activity = activityService.join(externalId, user.getId());
			reply(chatId, "Listo, te sumaste a <b>%s</b>. Ahora hay %d personas.".formatted(
				TelegramHtml.escape(activity.getTitle()),
				activity.participantsCount()
			));
		}
		catch (DomainException ex) {
			reply(chatId, ex.getMessage());
		}
	}
}
