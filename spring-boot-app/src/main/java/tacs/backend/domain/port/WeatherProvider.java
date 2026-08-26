package tacs.backend.domain.port;

import java.time.Instant;

import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;

public interface WeatherProvider {

	Forecast getForecast(Location location, Instant forecastFor);
}
