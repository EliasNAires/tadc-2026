package tacs.backend.infrastructure.weather;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
	private final AtomicBoolean echoRequestId = new AtomicBoolean(true);
	private static final Pattern REQUEST_ID = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]*)\"");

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
				String requestText = new String(request, StandardCharsets.UTF_8);
				stub.lastBody.set(requestText);
				String responseText = stub.responseBody.get();
				if (stub.echoRequestId.get()) {
					Matcher id = REQUEST_ID.matcher(requestText);
					if (id.find()) {
						responseText = responseText.replaceFirst(
							"\"id\"\\s*:\\s*\"[^\"]*\"",
							"\"id\":\"" + id.group(1) + "\""
						);
					}
				}
				byte[] payload = responseText.getBytes(StandardCharsets.UTF_8);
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
		echoRequestId.set(true);
	}

	public void echoRequestId(boolean echo) {
		echoRequestId.set(echo);
	}

	public void respond(int httpStatus, String body) {
		status.set(httpStatus);
		responseBody.set(body);
	}
}
