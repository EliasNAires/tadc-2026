package tacs.backend.application.telegram.command;

import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import tacs.backend.application.service.ActivityService;
import tacs.backend.application.service.WeatherService;
import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.application.telegram.TelegramHtml;
import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.User;
import tacs.backend.domain.model.WeatherEvaluationResult;
import tacs.backend.domain.port.UserRepository;

@Component
@Order(6)
public class ClimaCommand extends TelegramCommand {

	private static final Logger log = LoggerFactory.getLogger(ClimaCommand.class);

	private static final String PICK = "Elegí una actividad para ver el pronóstico.";

	private static final String USAGE = """
		Pasame el id de la actividad: /clima &lt;id&gt;
		O buscá con /buscar y tocá Clima.
		""";

	private final ActivityService activityService;
	private final WeatherService weatherService;
	private final TelegramActivityBrowser activityBrowser;

	public ClimaCommand(
		TelegramBotGateway telegramBotGateway,
		UserRepository userRepository,
		ActivityService activityService,
		WeatherService weatherService,
		TelegramActivityBrowser activityBrowser
	) {
		super(telegramBotGateway, userRepository);
		this.activityService = activityService;
		this.weatherService = weatherService;
		this.activityBrowser = activityBrowser;
	}

	@Override
	public String name() {
		return "clima";
	}

	@Override
	public String menuDescription() {
		return "Ver el pronóstico";
	}

	@Override
	public void execute(long chatId, String argument) {
		Optional<User> user = requireLinked(chatId);
		if (user.isEmpty()) {
			return;
		}
		if (argument == null || argument.isBlank()) {
			activityBrowser.listOpen(chatId, PICK, true);
			return;
		}
		show(chatId, argument, user.get());
	}

	void show(long chatId, String rawId, User user) {
		UUID externalId = parseUuid(rawId);
		if (externalId == null) {
			reply(chatId, USAGE);
			return;
		}
		try {
			Activity activity = activityService.getByExternalId(externalId);
			WeatherService.WeatherResult weather = weatherService.getForecast(externalId, user);
			reply(chatId, """
				Clima para <b>%s</b> (%s):

				%s
				Lluvia: %s%% · Temp: %s°C · Viento: %s
				""".formatted(
				TelegramHtml.escape(activity.getTitle()),
				formatInstant(weather.forecastFor()),
				evaluationLabel(weather.evaluation()),
				formatDecimal(weather.rainProbability()),
				formatDecimal(weather.temperature()),
				formatDecimal(weather.windSpeed())
			));
		}
		catch (DomainException ex) {
			reply(chatId, ex.getMessage());
		}
		catch (RuntimeException ex) {
			log.warn("Telegram /clima failed for {}: {}", rawId, ex.getMessage());
			reply(chatId, "Sin datos disponibles");
		}
	}

	static String climaButton(String title) {
		return "Clima de " + TelegramHtml.truncatedTitle(title);
	}

	private static String evaluationLabel(WeatherEvaluationResult evaluation) {
		return switch (evaluation) {
			case ACCEPTABLE -> "Acorde · Condiciones óptimas";
			case UNFAVORABLE -> "No acorde · Clima desfavorable";
			case UNAVAILABLE -> "Sin datos disponibles";
		};
	}
}
