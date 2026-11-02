package tacs.backend.infrastructure.weather;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpServer;

/** Stub de {@code POST /rpc} para tests. No levanta el binario. */
public final class LegacyWeatherHttpStub {

	public static final String OK_BODY = """
		{"id":"other-id","status":"OK","result":{"location":{"lat":-34.6,"lon":-58.38},"timestamp":"2026-11-14T18:00:00Z","condition":"partly cloudy","temperature_c":28,"feels_like_c":30.7,"humidity_pct":67,"precipitation_probability_pct":15,"precipitation_mm":0,"wind_kph":13.6,"wind_direction":"S"}}
		""";

	private final HttpServer server;
	private final AtomicInteger calls = new AtomicInteger();
	private final AtomicInteger status = new AtomicInteger(200);
	private final AtomicReference<String> responseBody = new AtomicReference<>(OK_BODY);
	private final AtomicReference<String> lastAuthorization = new AtomicReference<>();
	private final AtomicReference<String> lastBody = new AtomicReference<>();

	private LegacyWeatherHttpStub(HttpServer server) {
		this.server = server;
	}

	public static LegacyWeatherHttpStub start() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
			LegacyWeatherHttpStub stub = new LegacyWeatherHttpStub(server);
			server.createContext("/rpc", exchange -> {
				byte[] request = exchange.getRequestBody().readAllBytes();
				stub.calls.incrementAndGet();
				stub.lastAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
				stub.lastBody.set(new String(request, StandardCharsets.UTF_8));
				byte[] payload = stub.responseBody.get().getBytes(StandardCharsets.UTF_8);
				exchange.getResponseHeaders().set("Content-Type", "application/json");
				exchange.sendResponseHeaders(stub.status.get(), payload.length);
				exchange.getResponseBody().write(payload);
				exchange.close();
			});
			server.start();
			return stub;
		}
		catch (IOException ex) {
			throw new IllegalStateException("No se pudo levantar el stub legacy", ex);
		}
	}

	public String baseUrl() {
		return "http://127.0.0.1:" + server.getAddress().getPort();
	}

	public int calls() {
		return calls.get();
	}

	public String lastAuthorization() {
		return lastAuthorization.get();
	}

	public String lastBody() {
		return lastBody.get();
	}

	public void reset() {
		calls.set(0);
		status.set(200);
		responseBody.set(OK_BODY);
		lastAuthorization.set(null);
		lastBody.set(null);
	}

	public void respond(int httpStatus, String body) {
		status.set(httpStatus);
		responseBody.set(body);
	}
}
