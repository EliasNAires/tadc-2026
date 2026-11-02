// Load test del proveedor de clima legacy (F-033, entrega 4, historia 3).
//
// Dos escenarios, el mismo script:
//   legacy-up    el servicio legacy-weather responde
//   legacy-down  el contenedor esta detenido (o la API no tiene su base-url)
//
// En los dos la aplicacion tiene que seguir respondiendo. El criterio de paso no es un
// tiempo maximo: la consigna no lo fija y poner un numero inventado haria fallar la prueba
// por algo que nadie pidio. Lo que se verifica es que el clima conteste 200 y que un
// endpoint que no es de clima siga contestando 200 mientras tanto.
//
// Uso (desde la raiz del repo):
//   k6 run -e BASE_URL=http://localhost -e TOKEN=... -e ACTIVITY_ID=... \
//          -e SCENARIO=legacy-down deploy/k6/legacy-weather.js
//
// El TOKEN es el JWT de un usuario con weatherProvider = LEGACY (F-029). No se commitea.

import http from "k6/http";
import { check, sleep } from "k6";
import { Counter, Rate, Trend } from "k6/metrics";

const BASE = __ENV.BASE_URL || "http://localhost";
const TOKEN = __ENV.TOKEN || "";
const ACTIVITY_ID = __ENV.ACTIVITY_ID || "";
const SCENARIO = __ENV.SCENARIO || "legacy-up";

if (!TOKEN || !ACTIVITY_ID) {
	throw new Error(
		"Faltan variables: -e TOKEN=<jwt de un usuario LEGACY> -e ACTIVITY_ID=<externalId de una actividad con lat/lng>"
	);
}

// Mismos valores que health.js. Se suben solo si hace falta que se note el breaker o el
// rate limit de F-031; el numero usado se anota en el README junto con el resultado.
export const options = {
	vus: Number(__ENV.VUS || 5),
	duration: __ENV.DURATION || "30s",
};

// Metricas propias: el resumen de k6 solo informa latencia y errores HTTP, y acá lo que
// interesa es *como* degrada el clima, no cuanto tarda.
const weatherDuration = new Trend("clima_duracion", true);
const weatherOk = new Rate("clima_responde_200");
const evaluationUnavailable = new Counter("clima_unavailable");
const evaluationUsable = new Counter("clima_con_pronostico");
const healthOk = new Rate("no_clima_responde_200");

const authHeaders = {
	headers: {
		Authorization: `Bearer ${TOKEN}`,
		Accept: "application/json",
	},
};

export default function () {
	// 1. El pedido de clima de una actividad, que es el que pasa por el proveedor legacy.
	const weather = http.get(`${BASE}/api/activities/${ACTIVITY_ID}/weather`, {
		...authHeaders,
		tags: { endpoint: "clima" },
	});

	weatherDuration.add(weather.timings.duration);
	weatherOk.add(weather.status === 200);

	const body = safeJson(weather);
	const evaluation = body && body.evaluation;
	if (evaluation === "UNAVAILABLE") {
		evaluationUnavailable.add(1);
	} else if (evaluation) {
		evaluationUsable.add(1);
	}

	check(weather, {
		"clima responde 200": (r) => r.status === 200,
		"clima trae evaluation": () => Boolean(evaluation),
		"clima no devuelve 5xx": (r) => r.status < 500,
	});

	// 2. Un endpoint que no es de clima, pedido en la misma vuelta. Es el que demuestra la
	// historia 3: aunque el legacy este caido, el resto de la aplicacion sigue en pie.
	const health = http.get(`${BASE}/actuator/health`, { tags: { endpoint: "salud" } });
	healthOk.add(health.status === 200);
	check(health, { "salud responde 200 con el legacy en cualquier estado": (r) => r.status === 200 });

	sleep(1);
}

export function handleSummary(data) {
	const line = (label, value) => `  ${label.padEnd(34)} ${value}`;
	const metric = (name, field = "rate") => {
		const m = data.metrics[name];
		// Un contador sin muestras no aparece en data.metrics: para "cuantas veces paso X"
		// la respuesta correcta es 0, no "sin datos".
		if (!m) return field === "count" ? "0" : "sin datos";
		if (field === "rate") return `${(m.values.rate * 100).toFixed(1)}%`;
		if (field === "count") return String(m.values.count);
		return `${m.values[field].toFixed(0)} ms`;
	};

	const resumen = [
		"",
		`Escenario: ${SCENARIO}  (${options.vus} VUs, ${options.duration})`,
		line("clima responde 200", metric("clima_responde_200")),
		line("clima p(95)", metric("clima_duracion", "p(95)")),
		line("clima maximo", metric("clima_duracion", "max")),
		line("respuestas UNAVAILABLE", metric("clima_unavailable", "count")),
		line("respuestas con pronostico", metric("clima_con_pronostico", "count")),
		line("endpoint no climatico 200", metric("no_clima_responde_200")),
		"",
	].join("\n");

	return {
		stdout: resumen,
		[`k6-${SCENARIO}.json`]: JSON.stringify(data, null, 2),
	};
}

function safeJson(response) {
	try {
		return response.json();
	} catch (_error) {
		return null;
	}
}
