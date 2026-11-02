package tacs.backend.infrastructure.weather;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import tacs.backend.domain.model.Forecast;
import tacs.backend.domain.model.Location;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.infrastructure.http.RestClientFactory;

class LegacyWeatherAdapterTest {

	private static final Location BUENOS_AIRES = new Location("Buenos Aires", new BigDecimal("-34.6037"), new BigDecimal("-58.3816"));
	private static final Instant WHEN = Instant.parse("2026-11-14T18:25:07.123Z");
	private static final ObjectMapper JSON = new ObjectMapper();

	private final LegacyWeatherHttpStub stub = LegacyWeatherHttpStub.start();
	private LegacyWeatherAdapter adapter;

	@BeforeEach
	void setUp() {
		stub.reset();
		adapter = new LegacyWeatherAdapter(RestClient.builder().baseUrl(stub.baseUrl()).build(), "test-token");
	}

	@Test
	void mapsOkResponseToForecast() throws Exception {
		Forecast forecast = adapter.getForecast(BUENOS_AIRES, WHEN);

		assertThat(forecast.forecastFor()).isEqualTo(WHEN.truncatedTo(ChronoUnit.HOURS));
		assertThat(forecast.rainProbability()).isEqualByComparingTo("15");
		assertThat(forecast.temperature()).isEqualByComparingTo("28");
		assertThat(forecast.windSpeed()).isEqualByComparingTo("13.6");
		assertThat(forecast.source()).isEqualTo(WeatherSource.LEGACY);

		assertThat(stub.calls()).isEqualTo(1);
		assertThat(stub.lastAuthorization()).isEqualTo("Bearer test-token");
		JsonNode request = JSON.readTree(stub.lastBody());
		assertThat(request.get("method").asText()).isEqualTo("weather.forecast");
		assertThat(request.get("id").asText()).startsWith("req-");
		assertThat(request.get("params").get("timestamp").asText()).isEqualTo("2026-11-14T18:25:07Z");
		assertThat(request.get("params").get("location").get("lat").decimalValue()).isEqualByComparingTo("-34.6037");
		assertThat(request.get("params").get("location").get("lon").decimalValue()).isEqualByComparingTo("-58.3816");
		assertThat(request.toString()).doesNotContain("condition", "feels_like_c", "humidity_pct", "wind_direction");
	}

	@Test
	void acceptsResponseWhoseIdDoesNotMatch() {
		Forecast forecast = adapter.getForecast(BUENOS_AIRES, WHEN);

		assertThat(forecast.source()).isEqualTo(WeatherSource.LEGACY);
		assertThat(stub.lastBody()).contains("req-");
	}

	@Test
	void statusNotOkIsProviderFailure() {
		stub.respond(200, """
			{"id":"req-1","status":"ERROR","error":{"code":"INVALID_PARAMS","message":"params.location is off the map"}}
			""");

		assertThatThrownBy(() -> adapter.getForecast(BUENOS_AIRES, WHEN))
			.isInstanceOf(WeatherProviderException.class);
	}

	@Test
	void httpErrorIsProviderFailure() {
		stub.respond(500, "nope");

		assertThatThrownBy(() -> adapter.getForecast(BUENOS_AIRES, WHEN))
			.isInstanceOf(WeatherProviderException.class);
	}

	@Test
	void unreadableBodyIsProviderFailure() {
		stub.respond(200, "<html><h1>502 Bad Gateway</h1></html>");

		assertThatThrownBy(() -> adapter.getForecast(BUENOS_AIRES, WHEN))
			.isInstanceOf(WeatherProviderException.class);
	}

	@Test
	void missingNumberIsProviderFailure() {
		stub.respond(200, """
			{"id":"req-1","status":"OK","result":{"temperature_c":28,"precipitation_probability_pct":15,"condition":"rain"}}
			""");

		assertThatThrownBy(() -> adapter.getForecast(BUENOS_AIRES, WHEN))
			.isInstanceOf(WeatherProviderException.class);
	}

	@Test
	void missingTokenDoesNotCall() {
		LegacyWeatherAdapter unconfigured = new LegacyWeatherAdapter(
			RestClient.builder().baseUrl(stub.baseUrl()).build(),
			""
		);

		assertThatThrownBy(() -> unconfigured.getForecast(BUENOS_AIRES, WHEN))
			.isInstanceOf(WeatherProviderException.class);
		assertThat(stub.calls()).isZero();
	}

	@Test
	void missingBaseUrlDoesNotCall() {
		LegacyWeatherAdapter unconfigured = new LegacyWeatherAdapter("", "test-token", new RestClientFactory(Duration.ofSeconds(2)));

		assertThatThrownBy(() -> unconfigured.getForecast(BUENOS_AIRES, WHEN))
			.isInstanceOf(WeatherProviderException.class);
		assertThat(stub.calls()).isZero();
	}
}
