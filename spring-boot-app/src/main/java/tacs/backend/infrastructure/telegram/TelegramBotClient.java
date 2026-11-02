package tacs.backend.infrastructure.telegram;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import tacs.backend.application.telegram.TelegramBotCommand;
import tacs.backend.application.telegram.TelegramBotGateway;
import tacs.backend.application.telegram.TelegramInlineButton;
import tacs.backend.config.TelegramProperties;
import tacs.backend.infrastructure.http.HttpClientPolicyRegistry;
import tacs.backend.infrastructure.http.OutboundHttp;
import tacs.backend.infrastructure.http.RestClientFactory;

@Component
public class TelegramBotClient implements TelegramBotGateway {

	private static final Logger log = LoggerFactory.getLogger(TelegramBotClient.class);
	private static final String BASE_URL = "https://api.telegram.org";

	private final TelegramProperties properties;
	private final OutboundHttp http;

	@Autowired
	public TelegramBotClient(TelegramProperties properties, RestClientFactory restClients) {
		this(properties, restClients.outbound(HttpClientPolicyRegistry.TELEGRAM, BASE_URL));
	}

	TelegramBotClient(TelegramProperties properties, RestClient restClient) {
		this(properties, OutboundHttp.direct(restClient));
	}

	private TelegramBotClient(TelegramProperties properties, OutboundHttp http) {
		this.properties = properties;
		this.http = http;
	}

	@Override
	public void sendMessage(long chatId, String htmlText, List<List<TelegramInlineButton>> inlineKeyboard) {
		if (!properties.hasToken()) {
			return;
		}
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("chat_id", chatId);
		body.put("text", htmlText);
		body.put("parse_mode", "HTML");
		if (inlineKeyboard != null && !inlineKeyboard.isEmpty()) {
			List<List<Map<String, String>>> rows = new ArrayList<>();
			for (List<TelegramInlineButton> row : inlineKeyboard) {
				List<Map<String, String>> mapped = new ArrayList<>();
				for (TelegramInlineButton button : row) {
					mapped.add(Map.of(
						"text", button.text(),
						"callback_data", button.callbackData()
					));
				}
				rows.add(mapped);
			}
			body.put("reply_markup", Map.of("inline_keyboard", rows));
		}
		post("sendMessage", body, Void.class);
	}

	@Override
	public void answerCallbackQuery(String callbackQueryId) {
		if (!properties.hasToken() || callbackQueryId == null || callbackQueryId.isBlank()) {
			return;
		}
		post("answerCallbackQuery", Map.of("callback_query_id", callbackQueryId), Void.class);
	}

	@Override
	public void setWebhook(String url, String secretToken) {
		if (!properties.hasToken()) {
			return;
		}
		post(
			"setWebhook",
			Map.of(
				"url", url,
				"secret_token", secretToken,
				"allowed_updates", List.of("message", "callback_query"),
				"drop_pending_updates", false
			),
			Void.class
		);
	}

	@Override
	public void setMyCommands(List<TelegramBotCommand> commands) {
		if (!properties.hasToken()) {
			return;
		}
		List<Map<String, String>> payload = commands.stream()
			.map(command -> Map.of("command", command.command(), "description", command.description()))
			.toList();
		post("setMyCommands", Map.of("commands", payload), Void.class);
	}

	private <T> T post(String method, Map<String, ?> body, Class<T> responseType) {
		try {
			return http.execute(client -> client.post()
				.uri("/bot{token}/{method}", properties.getBotToken(), method)
				.body(body)
				.retrieve()
				.body(responseType));
		}
		catch (RestClientException ex) {
			log.warn("Telegram Bot API {} failed: {}", method, ex.getMessage());
			throw ex;
		}
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record UpdateDto(
		@JsonProperty("update_id") long updateId,
		MessageDto message,
		@JsonProperty("callback_query") CallbackQueryDto callbackQuery
	) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record MessageDto(
		ChatDto chat,
		String text
	) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record ChatDto(long id, String type) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record CallbackQueryDto(
		String id,
		String data,
		MessageDto message
	) {
	}
}
