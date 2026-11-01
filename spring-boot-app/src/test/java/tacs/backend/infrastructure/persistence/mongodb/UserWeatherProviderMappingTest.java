package tacs.backend.infrastructure.persistence.mongodb;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import tacs.backend.domain.model.Role;
import tacs.backend.domain.model.User;
import tacs.backend.domain.model.WeatherProviderPreference;

/**
 * F-029 / ADR-048: los documentos anteriores a la entrega 4 no tienen {@code weatherProvider}.
 * No se migran: la ausencia se resuelve al mapear a dominio.
 */
class UserWeatherProviderMappingTest {

	@Test
	void documentoSinElCampo_seLeeComoCurrent() {
		UserDocument doc = documento();

		User user = DocumentMapper.toDomain(doc);

		assertThat(doc.getWeatherProvider()).isNull();
		assertThat(user.getWeatherProvider()).isEqualTo(WeatherProviderPreference.CURRENT);
	}

	@Test
	void documentoConLegacy_conservaLaPreferencia() {
		UserDocument doc = documento();
		doc.setWeatherProvider(WeatherProviderPreference.LEGACY);

		User user = DocumentMapper.toDomain(doc);

		assertThat(user.getWeatherProvider()).isEqualTo(WeatherProviderPreference.LEGACY);
	}

	@Test
	void idaYVuelta_persisteLaPreferencia() {
		User user = new User("coty@frba.utn.edu.ar", "coty", "hash");
		user.setWeatherProvider(WeatherProviderPreference.LEGACY);

		User roundTrip = DocumentMapper.toDomain(DocumentMapper.toDocument(user));

		assertThat(roundTrip.getWeatherProvider()).isEqualTo(WeatherProviderPreference.LEGACY);
	}

	@Test
	void altaNueva_sePersisteComoCurrent() {
		User user = new User("nuevo@frba.utn.edu.ar", "nuevo", "hash");

		UserDocument doc = DocumentMapper.toDocument(user);

		assertThat(doc.getWeatherProvider()).isEqualTo(WeatherProviderPreference.CURRENT);
	}

	private static UserDocument documento() {
		UserDocument doc = new UserDocument();
		doc.setId(UUID.randomUUID());
		doc.setUsername("viejo");
		doc.setEmail("viejo@frba.utn.edu.ar");
		doc.setPasswordHash("hash");
		doc.setRole(Role.USER);
		return doc;
	}
}
