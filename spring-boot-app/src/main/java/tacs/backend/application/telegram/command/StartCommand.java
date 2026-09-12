package tacs.backend.application.telegram.command;

import java.util.List;
import java.util.UUID;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import tacs.backend.application.service.ActivityService;
import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.application.telegram.TelegramHtml;
import tacs.backend.application.telegram.TelegramInlineButton;
import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.port.UserRepository;

@Component
@Order(1)
public class StartCommand extends TelegramCommand {

	static final String WELCOME = """
		Hola, soy el bot de PlanCast.

		Acá podés buscar actividades, sumarte, consultar el clima y ver las tuyas.

		/login — vincular tu cuenta (la de la web)
		/buscar — actividades abiertas
		/join — sumarte con el id de la actividad
		/clima — pronóstico de una actividad
		/mis — tus actividades
		/ayuda — esta lista
		/logout — desvincular este chat

		Para crear una actividad o votar una reprogramación, usá la web.
		""";

	private final ActivityService activityService;

	public StartCommand(
		TelegramBotGateway telegramBotGateway,
		UserRepository userRepository,
		ActivityService activityService
	) {
		super(telegramBotGateway, userRepository);
		this.activityService = activityService;
	}

	@Override
	public String name() {
		return "start";
	}

	@Override
	public String menuDescription() {
		return "Bienvenida y comandos";
	}

	@Override
	public void execute(long chatId, String argument) {
		if (argument != null && argument.startsWith("join_")) {
			String rawId = argument.substring("join_".length()).trim();
			try {
				UUID externalId = UUID.fromString(rawId);
				Activity activity = activityService.getJoinPreview(externalId);
				String body = """
					Te invitaron a <b>%s</b>.

					📅 %s
					📍 %s
					Estado: %s
					Cupos: %d/%d
					""".formatted(
					TelegramHtml.escape(activity.getTitle()),
					formatWhen(activity),
					TelegramHtml.escape(activity.getLocationName()),
					activity.getStatus().name(),
					activity.participantsCount(),
					activity.getMaxParticipants()
				);
				reply(chatId, body, List.of(List.of(
					new TelegramInlineButton("Sumarme", "join:" + activity.getExternalId())
				)));
				return;
			}
			catch (IllegalArgumentException | DomainException ex) {
				reply(chatId, domainMessage(ex));
				return;
			}
		}
		reply(chatId, WELCOME);
	}
}
