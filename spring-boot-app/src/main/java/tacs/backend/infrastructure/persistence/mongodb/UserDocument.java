package tacs.backend.infrastructure.persistence.mongodb;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.WeatherProviderPreference;

@Document(collection = "users")
public class UserDocument {

	/** UUID generado en el dominio (ADR-037); se persiste como UUID BSON estándar. */
	@Id
	private UUID id;
	private String username;
	private String passwordHash;
	private String phone;
	private String email;
	private Role role;
	private Instant createdAt;
	private Long telegramChatId;
	/** F-029. Ausente en los documentos anteriores a la entrega 4; se lee como CURRENT (ADR-048). */
	private WeatherProviderPreference weatherProvider;

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String phone) {
		this.phone = phone;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public Role getRole() {
		return role;
	}

	public void setRole(Role role) {
		this.role = role;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Long getTelegramChatId() {
		return telegramChatId;
	}

	public void setTelegramChatId(Long telegramChatId) {
		this.telegramChatId = telegramChatId;
	}

	public WeatherProviderPreference getWeatherProvider() {
		return weatherProvider;
	}

	public void setWeatherProvider(WeatherProviderPreference weatherProvider) {
		this.weatherProvider = weatherProvider;
	}
}
