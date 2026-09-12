package tacs.backend.application.telegram.command;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import tacs.backend.application.query.GetMyActivitiesQuery;
import tacs.backend.application.service.ActivityService;
import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.application.telegram.TelegramHtml;
import tacs.backend.domain.port.UserRepository;

@Component
@Order(7)
public class MisCommand extends TelegramCommand {

	private static final String EMPTY =
		"No organizás ni participás de ninguna actividad todavía. Buscá con /buscar.";

	private final ActivityService activityService;
	private final String spaBaseUrl;

	public MisCommand(
		TelegramBotGateway telegramBotGateway,
		UserRepository userRepository,
		ActivityService activityService,
		@Value("${plancast.public.spa-base-url:http://localhost:5173}") String spaBaseUrl
	) {
		super(telegramBotGateway, userRepository);
		this.activityService = activityService;
		this.spaBaseUrl = trimTrailingSlash(spaBaseUrl);
	}

	@Override
	public String name() {
		return "mis";
	}

	@Override
	public String menuDescription() {
		return "Tus actividades";
	}

	@Override
	public void execute(long chatId, String argument) {
		var user = requireLinked(chatId);
		if (user.isEmpty()) {
			return;
		}
		List<ActivityService.MyActivityItem> items = activityService.getMyActivities(
			new GetMyActivitiesQuery(user.get().getId(), "all")
		);
		if (items.isEmpty()) {
			reply(chatId, EMPTY);
			return;
		}
		StringBuilder body = new StringBuilder();
		for (ActivityService.MyActivityItem item : items) {
			body.append("<b>")
				.append(TelegramHtml.escape(item.title()))
				.append("</b>\n📅 ")
				.append(formatInstant(item.scheduledAt()))
				.append(" · ")
				.append(TelegramHtml.escape(item.locationName()))
				.append('\n')
				.append(roleLabel(item.role()))
				.append(" · ")
				.append(item.status())
				.append('\n');
			if (item.openVotingExternalId() != null) {
				body.append("Hay una votación abierta. Votá en la web:\n")
					.append(spaBaseUrl)
					.append("/votings/")
					.append(item.openVotingExternalId())
					.append('\n');
			}
			body.append('\n');
		}
		reply(chatId, body.toString().trim());
	}

	private static String roleLabel(String role) {
		if ("ORGANIZER".equals(role)) {
			return "Organizo";
		}
		return "Participo";
	}

	private static String trimTrailingSlash(String url) {
		if (url == null || url.isBlank()) {
			return "http://localhost:5173";
		}
		return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
	}
}
