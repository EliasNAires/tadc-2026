package tacs.backend.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tacs.backend.domain.port.WeatherCache;
import tacs.backend.domain.port.WeatherProvider;
import tacs.backend.infrastructure.weather.CachingWeatherProvider;
import tacs.backend.infrastructure.weather.FailoverWeatherProvider;
import tacs.backend.infrastructure.weather.OpenMeteoWeatherAdapter;
import tacs.backend.infrastructure.weather.OpenWeatherMapWeatherAdapter;
import tacs.backend.infrastructure.weather.VisualCrossingWeatherAdapter;

@Configuration
public class WeatherConfig {

	@Bean
	WeatherProvider weatherProvider(
		WeatherCache weatherCache,
		@Value("${plancast.weather.openweathermap.api-key:}") String openWeatherMapApiKey,
		@Value("${plancast.weather.visualcrossing.api-key:}") String visualCrossingApiKey
	) {
		WeatherProvider failover = new FailoverWeatherProvider(List.of(
			new OpenMeteoWeatherAdapter(),
			new OpenWeatherMapWeatherAdapter(openWeatherMapApiKey),
			new VisualCrossingWeatherAdapter(visualCrossingApiKey)
		));
		return new CachingWeatherProvider(failover, weatherCache);
	}
}
