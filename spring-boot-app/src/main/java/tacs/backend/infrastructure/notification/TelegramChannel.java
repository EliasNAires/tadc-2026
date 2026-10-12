package tacs.backend.infrastructure.notification;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.application.telegram.TelegramHtml;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.Notification;
import tacs.backend.domain.model.NotificationType;
import tacs.backend.domain.model.User;
import tacs.backend.domain.model.Voting;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.NotificationChannel;
import tacs.backend.domain.port.UserRepository;
import tacs.backend.domain.port.VotingRepository;

@Component
public class TelegramChannel implements NotificationChannel {

	private static final Logger log = LoggerFactory.getLogger(TelegramChannel.class);

	private final UserRepository userRepository;
	private final ActivityRepository activityRepository;
	private final VotingRepository votingRepository;
	private final TelegramBotGateway telegramBotGateway;
	private final String spaBaseUrl;

	public TelegramChannel(
		UserRepository userRepository,
		ActivityRepository activityRepository,
		VotingRepository votingRepository,
		TelegramBotGateway telegramBotGateway,
		@Value("${plancast.public.spa-base-url:http://localhost:5173}") String spaBaseUrl
	) {
		this.userRepository = userRepository;
		this.activityRepository = activityRepository;
		this.votingRepository = votingRepository;
		this.telegramBotGateway = telegramBotGateway;
		this.spaBaseUrl = spaBaseUrl == null || spaBaseUrl.isBlank()
			? "http://localhost:5173"
			: spaBaseUrl.replaceAll("/$", "");
	}

	@Override
	public void deliver(Notification notification) {
		User user = userRepository.findById(notification.getUserId()).orElse(null);
		if (user == null || user.getTelegramChatId() == null) {
			log.debug("TelegramChannel skip: no telegramChatId for user {}", notification.getUserId());
			return;
		}
		try {
			telegramBotGateway.sendMessage(user.getTelegramChatId(), format(notification), List.of());
		}
		catch (RuntimeException ex) {
			log.warn("Telegram sendMessage failed for notification {}: {}", notification.getExternalId(), ex.getMessage());
			throw ex;
		}
	}

	private String format(Notification notification) {
		String activityTitle = "";
		String activityExternalId = null;
		if (notification.getActivityId() != null) {
			Activity activity = activityRepository.findById(notification.getActivityId()).orElse(null);
			if (activity != null) {
				activityTitle = activity.getTitle();
				activityExternalId = activity.getExternalId().toString();
			}
		}
		String votingExternalId = null;
		if (notification.getVotingId() != null) {
			votingExternalId = votingRepository.findById(notification.getVotingId())
				.map(Voting::getExternalId)
				.map(Object::toString)
				.orElse(null);
		}
		String quoted = TelegramHtml.escape(activityTitle);
		String body = bodyFor(notification.getType(), quoted);
		if (notification.getType() == NotificationType.VOTING_OPENED && votingExternalId != null) {
			body += "\n" + spaBaseUrl + "/votings/" + votingExternalId;
		}
		else if (notification.getType() != NotificationType.CANCELLED && activityExternalId != null) {
			body += "\n" + spaBaseUrl + "/activities/" + activityExternalId;
		}
		return body;
	}

	private static String bodyFor(NotificationType type, String title) {
		return switch (type) {
			case STARTING_SOON -> "<b>Actividad por empezar</b>\n«" + title + "» empieza pronto.";
			case UNFAVORABLE_WEATHER -> "<b>Clima desfavorable</b>\nEl clima no da para «" + title + "».";
			case VOTING_OPENED -> "<b>Votación abierta</b>\nHay que elegir fecha para «" + title + "».";
			case RESCHEDULED -> "<b>Actividad reprogramada</b>\n«" + title + "» cambió de fecha.";
			case MAINTAINED -> "<b>Fecha mantenida</b>\n«" + title + "» se mantiene en la fecha original.";
			case CANCELLED -> "<b>Actividad cancelada</b>\n«" + title + "» fue cancelada.";
			case UPDATED -> "<b>Actividad modificada</b>\n«" + title + "» cambió sus datos. Revisá fecha, lugar y condiciones.";
		};
	}
}
