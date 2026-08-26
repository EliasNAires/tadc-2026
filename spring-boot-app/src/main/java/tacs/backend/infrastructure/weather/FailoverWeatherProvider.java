package tacs.backend.infrastructure.weather;

import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.port.WeatherProvider;

public class FailoverWeatherProvider implements WeatherProvider {

	private static final Logger log = LoggerFactory.getLogger(FailoverWeatherProvider.class);

	private final List<WeatherProvider> providers;

	public FailoverWeatherProvider(List<WeatherProvider> providers) {
		this.providers = List.copyOf(providers);
	}

	@Override
	public Forecast getForecast(Location location, Instant forecastFor) {
		WeatherProviderException lastFailure = null;
		for (WeatherProvider provider : providers) {
			try {
				Forecast forecast = provider.getForecast(location, forecastFor);
				if (forecast != null) {
					return forecast;
				}
				lastFailure = new WeatherProviderException(provider.getClass().getSimpleName() + " returned null");
			}
			catch (WeatherProviderException ex) {
				lastFailure = ex;
				log.warn("Weather provider {} failed: {}", provider.getClass().getSimpleName(), ex.getMessage());
			}
			catch (RuntimeException ex) {
				lastFailure = new WeatherProviderException(provider.getClass().getSimpleName() + " failed", ex);
				log.warn("Weather provider {} failed: {}", provider.getClass().getSimpleName(), ex.getMessage());
			}
		}
		throw lastFailure != null
			? lastFailure
			: new WeatherProviderException("No weather providers configured");
	}
}
