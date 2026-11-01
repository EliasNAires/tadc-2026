package tacs.backend.domain.model;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import tacs.backend.domain.DomainException;

/**
 * Usuario del sistema.
 *
 * <p>Identidad única por {@code id} (UUID) generado en el dominio, no por la base (ADR-037):
 * el id viaja en el claim {@code sub} del JWT, así que debe ser estable frente a un cambio de
 * adaptador de persistencia.
 */
public class User {

	private UUID id = UUID.randomUUID();
	private String username;
	private String passwordHash;
	private String phone;
	private String email;
	private Role role = Role.USER;
	private Instant createdAt;
	/** Chat.id de Telegram Bot API; null si el usuario no vinculó el bot. */
	private Long telegramChatId;
	/** Proveedor de clima elegido por el usuario (F-029). CURRENT por defecto (ADR-048). */
	private WeatherProviderPreference weatherProvider = WeatherProviderPreference.DEFAULT;

	public User() {
	}

	public User(String email, String username, String passwordHash) {
		setEmail(email);
		setUsername(username);
		this.passwordHash = passwordHash;
	}

	public UUID getId() {
		return id;
	}

	/** Solo para rehidratar la entidad desde persistencia; el alta genera el id en el dominio. */
	public void setId(UUID id) {
		this.id = id;
	}

	public String getUsername() {
		return username;
	}

	/**
	 * Nombre visible. Obligatorio pero puramente estético: se deriva del email en el signup,
	 * no se valida el formato ni se chequea unicidad, y no identifica a nadie.
	 */
	public void setUsername(String username) {
		if (username == null || username.isBlank()) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		this.username = username.trim();
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	/** Opcional: el signup no lo pide (ADR-039). */
	public String getPhone() {
		return phone;
	}

	public void setPhone(String phone) {
		this.phone = phone;
	}

	public String getEmail() {
		return email;
	}

	/** Obligatorio y único; es la credencial de login. Se normaliza para que la unicidad no dependa del casing. */
	public void setEmail(String email) {
		if (email == null || email.isBlank()) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		this.email = normalizeEmail(email);
	}

	public Role getRole() {
		return role;
	}

	public boolean hasId(UUID otherId) {
		return Objects.equals(id, otherId);
	}

	public boolean hasRole(Role otherRole) {
		return role == otherRole;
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

	/**
	 * Un documento sin el campo se rehidrata como {@code CURRENT} (ADR-048): no se migran los
	 * usuarios existentes, la ausencia se resuelve acá.
	 */
	public void setWeatherProvider(WeatherProviderPreference weatherProvider) {
		this.weatherProvider = WeatherProviderPreference.orDefault(weatherProvider);
	}

	public static String normalizeEmail(String email) {
		return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
	}

	/**
	 * Username de display: parte del email anterior a la {@code @}. No es único ni identifica a nadie (ADR-039).
	 */
	public static String deriveUsername(String email) {
		if (email == null) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		int at = email.indexOf('@');
		String derived = at > 0 ? email.substring(0, at) : email;
		if (derived.isBlank()) {
			throw new DomainException("VALIDATION_ERROR", "La solicitud contiene datos inválidos.", 400);
		}
		return derived;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof User user)) {
			return false;
		}
		return Objects.equals(id, user.id);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id);
	}
}
