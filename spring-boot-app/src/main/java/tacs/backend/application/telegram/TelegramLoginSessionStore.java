package tacs.backend.application.telegram;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

@Component
public class TelegramLoginSessionStore {

	public enum Step {
		AWAITING_EMAIL,
		AWAITING_PASSWORD
	}

	public record Draft(Step step, String email) {
	}

	private final Map<Long, Draft> byChatId = new ConcurrentHashMap<>();

	public void put(long chatId, Draft draft) {
		byChatId.put(chatId, draft);
	}

	public Optional<Draft> get(long chatId) {
		return Optional.ofNullable(byChatId.get(chatId));
	}

	public void clear(long chatId) {
		byChatId.remove(chatId);
	}
}
