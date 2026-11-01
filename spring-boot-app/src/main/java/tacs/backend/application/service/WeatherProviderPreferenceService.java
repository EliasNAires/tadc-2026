package tacs.backend.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;

import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.User;
import tacs.backend.domain.model.WeatherProviderPreference;
import tacs.backend.domain.port.UserRepository;

/**
 * Preferencia de proveedor de clima por usuario (F-029).
 *
 * <p>La preferencia es del usuario autenticado: no hay id ajeno en el path, así que un usuario
 * no puede leer ni escribir la de otro. El valor inicial y la lectura de un documento sin el
 * campo están en ADR-048; esta clase no repite ese default.
 */
@Service
public class WeatherProviderPreferenceService {

	private final UserRepository userRepository;

	public WeatherProviderPreferenceService(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	public WeatherProviderPreference get(UUID userId) {
		return requireUser(userId).getWeatherProvider();
	}

	public WeatherProviderPreference update(UUID userId, String rawProvider) {
		WeatherProviderPreference next = WeatherProviderPreference.parse(rawProvider);
		User user = requireUser(userId);
		user.setWeatherProvider(next);
		return userRepository.save(user).getWeatherProvider();
	}

	private User requireUser(UUID userId) {
		return userRepository.findById(userId)
			.orElseThrow(() -> new DomainException(
				"USER_NOT_FOUND",
				"No se encontró el usuario solicitado.",
				404
			));
	}
}
