package tacs.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import tacs.backend.domain.DomainException;

/** F-029 / ADR-048: valor inicial de la preferencia de proveedor de clima. */
class WeatherProviderPreferenceTest {

	@Test
	void usuarioNuevo_arrancaEnCurrent() {
		User user = new User("coty@frba.utn.edu.ar", "coty", "hash");

		assertThat(user.getWeatherProvider()).isEqualTo(WeatherProviderPreference.CURRENT);
	}

	@Test
	void preferenciaAusente_seLeeComoCurrent() {
		User user = new User();

		user.setWeatherProvider(null);

		assertThat(user.getWeatherProvider()).isEqualTo(WeatherProviderPreference.CURRENT);
	}

	@Test
	void preferenciaElegida_sePreserva() {
		User user = new User();

		user.setWeatherProvider(WeatherProviderPreference.LEGACY);

		assertThat(user.getWeatherProvider()).isEqualTo(WeatherProviderPreference.LEGACY);
	}

	@Test
	void parse_valorInvalido_esValidationError() {
		assertThatThrownBy(() -> WeatherProviderPreference.parse("OPEN_METEO"))
			.isInstanceOf(DomainException.class)
			.hasFieldOrPropertyWithValue("code", "VALIDATION_ERROR");
	}

	@Test
	void parse_valorValido_ignoraEspacios() {
		assertThat(WeatherProviderPreference.parse(" LEGACY ")).isEqualTo(WeatherProviderPreference.LEGACY);
	}
}
