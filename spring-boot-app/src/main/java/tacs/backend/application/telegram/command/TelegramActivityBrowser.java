package tacs.backend.application.telegram.command;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import tacs.backend.application.query.SearchActivitiesQuery;
import tacs.backend.application.service.ActivityService;
import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.application.telegram.TelegramHtml;
import tacs.backend.application.telegram.TelegramInlineButton;
import tacs.backend.domain.model.Activity;

@Component
public class TelegramActivityBrowser {

	static final int SEARCH_PAGE_SIZE = 10;

	private static final String EMPTY =
		"No hay actividades para mostrar ahora. Probá más tarde o creá una desde la web.";

	private final ActivityService activityService;
	private final TelegramBotGateway telegramBotGateway;

	public TelegramActivityBrowser(ActivityService activityService, TelegramBotGateway telegramBotGateway) {
		this.activityService = activityService;
		this.telegramBotGateway = telegramBotGateway;
	}

	void listOpen(long chatId, String header, boolean climaOnly) {
		List<Activity> all = activityService.search(new SearchActivitiesQuery(null, null, null, 0, SEARCH_PAGE_SIZE));
		List<Activity> page = all.size() <= SEARCH_PAGE_SIZE ? all : all.subList(0, SEARCH_PAGE_SIZE);
		if (page.isEmpty()) {
			telegramBotGateway.sendMessage(chatId, EMPTY, List.of());
			return;
		}
		StringBuilder body = new StringBuilder();
		if (header != null && !header.isBlank()) {
			body.append(header).append("\n\n");
		}
		List<List<TelegramInlineButton>> keyboard = new ArrayList<>();
		for (Activity activity : page) {
			body.append("<b>")
				.append(TelegramHtml.escape(activity.getTitle()))
				.append("</b>\n📅 ")
				.append(TelegramCommand.formatWhen(activity))
				.append(" · ")
				.append(TelegramHtml.escape(activity.getLocationName()))
				.append('\n')
				.append(activity.getStatus().name())
				.append(" · ")
				.append(activity.participantsCount())
				.append('/')
				.append(activity.getMaxParticipants())
				.append(" lugares\n\n");
			if (climaOnly) {
				keyboard.add(List.of(
					new TelegramInlineButton(
						ClimaCommand.climaButton(activity.getTitle()),
						"clima:" + activity.getExternalId()
					)
				));
			}
			else {
				keyboard.add(List.of(
					new TelegramInlineButton(
						JoinCommand.joinButton(activity.getTitle()),
						"join:" + activity.getExternalId()
					),
					new TelegramInlineButton(
						ClimaCommand.climaButton(activity.getTitle()),
						"clima:" + activity.getExternalId()
					)
				));
			}
		}
		telegramBotGateway.sendMessage(chatId, body.toString().trim(), keyboard);
	}
}
