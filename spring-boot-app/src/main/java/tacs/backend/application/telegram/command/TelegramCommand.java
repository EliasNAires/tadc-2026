package tacs.backend.application.telegram.command;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import tacs.backend.application.telegram.TelegramBotCommand;
import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.application.telegram.TelegramInlineButton;
import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.BusinessTime;
import tacs.backend.domain.model.User;
import tacs.backend.domain.port.UserRepository;

public abstract class TelegramCommand {

	public static final String UNLINKED = """
		Este chat no está vinculado a una cuenta PlanCast.
		Escribí /login. Tenés que haberte registrado antes en la web.
		""";

	protected static final DateTimeFormatter WHEN_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'hs'")
		.withZone(BusinessTime.ZONE);

	protected final TelegramBotGateway telegramBotGateway;
	protected final UserRepository userRepository;

	protected TelegramCommand(TelegramBotGateway telegramBotGateway, UserRepository userRepository) {
		this.telegramBotGateway = telegramBotGateway;
		this.userRepository = userRepository;
	}

	public abstract String name();

	public String menuDescription() {
		return null;
	}

	public boolean appearsInMenu() {
		return menuDescription() != null && !menuDescription().isBlank();
	}

	public TelegramBotCommand toMenuItem() {
		return new TelegramBotCommand(name(), menuDescription());
	}

	public void execute(long chatId, String argument) {
	}

	public boolean handlesCallback(String data) {
		return false;
	}

	public void executeCallback(long chatId, String data, User user) {
	}

	protected Optional<User> requireLinked(long chatId) {
		Optional<User> user = linkedUser(chatId);
		if (user.isEmpty()) {
			reply(chatId, UNLINKED);
		}
		return user;
	}

	protected Optional<User> linkedUser(long chatId) {
		return userRepository.findByTelegramChatId(chatId);
	}

	protected void reply(long chatId, String html) {
		reply(chatId, html, List.of());
	}

	protected void reply(long chatId, String html, List<List<TelegramInlineButton>> keyboard) {
		telegramBotGateway.sendMessage(chatId, html.trim(), keyboard);
	}

	protected static UUID parseUuid(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		try {
			return UUID.fromString(raw.trim());
		}
		catch (IllegalArgumentException ex) {
			return null;
		}
	}

	protected static String formatWhen(Activity activity) {
		return formatInstant(activity.getScheduledAt());
	}

	protected static String formatInstant(Instant instant) {
		return instant == null ? "" : WHEN_FMT.format(instant);
	}

	protected static String formatDecimal(BigDecimal value) {
		return value == null ? "—" : value.stripTrailingZeros().toPlainString();
	}

	protected static String domainMessage(RuntimeException ex) {
		if (ex instanceof DomainException domainException) {
			return domainException.getMessage();
		}
		return "No encontré esa actividad.";
	}
}
