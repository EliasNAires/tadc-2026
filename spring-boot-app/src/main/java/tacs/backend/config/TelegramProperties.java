package tacs.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "plancast.telegram")
public class TelegramProperties {

	private String botToken = "";
	private String webhookUrl = "";
	private String webhookSecret = "";

	public String getBotToken() {
		return botToken == null ? "" : botToken;
	}

	public void setBotToken(String botToken) {
		this.botToken = botToken;
	}

	public String getWebhookUrl() {
		return webhookUrl == null ? "" : webhookUrl;
	}

	public void setWebhookUrl(String webhookUrl) {
		this.webhookUrl = webhookUrl;
	}

	public String getWebhookSecret() {
		return webhookSecret == null ? "" : webhookSecret;
	}

	public void setWebhookSecret(String webhookSecret) {
		this.webhookSecret = webhookSecret;
	}

	public boolean hasToken() {
		return !getBotToken().isBlank();
	}

	public boolean isActive() {
		return hasToken() && !getWebhookUrl().isBlank() && !getWebhookSecret().isBlank();
	}
}
