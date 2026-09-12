package tacs.backend.infrastructure.telegram;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

import tacs.backend.config.TelegramProperties;

@Component
public class TelegramStartupValidator implements InitializingBean {

	private final TelegramProperties properties;

	public TelegramStartupValidator(TelegramProperties properties) {
		this.properties = properties;
	}

	@Override
	public void afterPropertiesSet() {
		TelegramWebhookInitializer.validateOrFail(properties);
	}
}
