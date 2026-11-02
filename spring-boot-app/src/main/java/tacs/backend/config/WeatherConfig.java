package tacs.backend.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import tacs.backend.domain.port.WeatherCache;
import tacs.backend.domain.port.WeatherProvider;
import tacs.backend.infrastructure.weather.InMemoryWeatherCache;
import tacs.backend.infrastructure.http.RestClientFactory;
import tacs.backend.infrastructure.weather.CachingWeatherProvider;
import tacs.backend.infrastructure.weather.FailoverWeatherProvider;
import tacs.backend.infrastructure.weather.LegacyWeatherAdapter;
import tacs.backend.infrastructure.weather.OpenMeteoWeatherAdapter;
import tacs.backend.infrastructure.weather.OpenWeatherMapWeatherAdapter;
import tacs.backend.infrastructure.weather.VisualCrossingWeatherAdapter;

@Configuration
public class WeatherConfig {

	@Bean
	@Primary
	WeatherProvider weatherProvider(
		WeatherCache weatherCache,
		RestClientFactory restClientFactory,
		@Value("${plancast.weather.openweathermap.api-key:}") String openWeatherMapApiKey,
		@Value("${plancast.weather.visualcrossing.api-key:}") String visualCrossingApiKey
	) {
		WeatherProvider failover = new FailoverWeatherProvider(List.of(
			new OpenMeteoWeatherAdapter(restClientFactory),
			new OpenWeatherMapWeatherAdapter(openWeatherMapApiKey, restClientFactory),
			new VisualCrossingWeatherAdapter(visualCrossingApiKey, restClientFactory)
		));
		return new CachingWeatherProvider(failover, weatherCache);
	}

	@Bean(name = "legacyWeatherCache")
	WeatherCache legacyWeatherCache() {
		return new InMemoryWeatherCache();
	}

	@Bean
	LegacyWeatherAdapter legacyWeatherAdapter(
		RestClientFactory restClientFactory,
		@Value("${plancast.weather.legacy.base-url:}") String baseUrl,
		@Value("${plancast.weather.legacy.token:}") String token
	) {
		return new LegacyWeatherAdapter(baseUrl, token, restClientFactory);
	}
}
