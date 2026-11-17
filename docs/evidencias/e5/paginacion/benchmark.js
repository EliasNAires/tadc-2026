import http from 'k6/http'
import { check, sleep } from 'k6'
import exec from 'k6/execution'
import { Trend, Counter, Rate } from 'k6/metrics'
const measuredLatency = new Trend('measured_latency', true)
const measuredRequests = new Counter('measured_requests')
const measuredFailures = new Rate('measured_failures')

const base = __ENV.BASE_URL || 'http://127.0.0.1:8088'
if (!/^http:\/\/(localhost|127\.0\.0\.1|nginx)(:\d+)?$/.test(base)) {
  throw new Error('BASE_URL debe apuntar al entorno local')
}

// F-039: calentamiento separado de la ventana medida. La JVM compila en caliente y el
// primer pedido llega a ser 10x mas lento, asi que los primeros 30 s se excluyen del
// analisis en lugar de promediarse con el resto.
const WARMUP = __ENV.SEARCH_WARMUP || '30s'
const DURATION = __ENV.SEARCH_DURATION || '3m'
const VUS = Number(__ENV.SEARCH_VUS || '1')
const SCENARIO = __ENV.SEARCH_SCENARIO || `vus-${VUS}`

export const options = {
  scenarios: {
    warmup: {
      executor: 'constant-vus',
      vus: VUS,
      duration: WARMUP,
      tags: { fase: 'calentamiento' },
    },
    search: {
      executor: 'constant-vus',
      vus: VUS,
      duration: DURATION,
      startTime: WARMUP,
      tags: { fase: 'medicion' },
    },
  },
  thresholds: { checks: ['rate==1'] },
}

export function setup() {
  const response = http.post(
    `${base}/api/auth/login`,
    JSON.stringify({ email: __ENV.SEARCH_EMAIL, password: __ENV.SEARCH_PASSWORD }),
    { headers: { 'Content-Type': 'application/json' }, redirects: 0 },
  )
  if (response.status !== 200 || !response.json('token')) {
    throw new Error(`No se pudo iniciar sesión (HTTP ${response.status})`)
  }
  return { token: response.json('token') }
}

export default function ({ token }) {
  const response = http.get(`${base}/api/activities?page=0&size=20`, {
    headers: { Authorization: `Bearer ${token}` },
    redirects: 0,
  })
  check(response, {
    'búsqueda devuelve una página': (r) => r.status === 200 && Array.isArray(r.json('items')),
  })
  if (exec.scenario.name === 'search') {
    measuredLatency.add(response.timings.duration)
    measuredRequests.add(1)
    measuredFailures.add(response.status !== 200 || !Array.isArray(response.json('items')))
  }
  sleep(0.1)
}

// Las ventanas en UTC son lo que despues permite recortar el dashboard al intervalo exacto
// de cada escenario. Sin eso, comparar las dos corridas es adivinar.
export function handleSummary(data) {
  const fin = new Date()
  const medicionDesde = new Date(fin.getTime() - duracionMs(DURATION))
  const resumen = [
    '',
    `Escenario            ${SCENARIO}`,
    `VUs                  ${VUS}`,
    `Calentamiento        ${WARMUP} (excluido del analisis)`,
    `Ventana medida       ${DURATION}`,
    `Medicion desde (UTC) ${medicionDesde.toISOString()}`,
    `Medicion hasta (UTC) ${fin.toISOString()}`,
    `Iteraciones          ${data.metrics.iterations ? data.metrics.iterations.values.count : 0}`,
    `Checks OK            ${data.metrics.checks ? (data.metrics.checks.values.rate * 100).toFixed(1) + '%' : 'sin datos'}`,
    `Duracion p(95)       ${data.metrics.http_req_duration.values['p(95)'].toFixed(0)} ms`,
    `Duracion maxima      ${data.metrics.http_req_duration.values.max.toFixed(0)} ms`,
    '',
  ].join('\n')

  return {
    stdout: resumen + JSON.stringify({scenario: SCENARIO, start: medicionDesde.toISOString(), end: fin.toISOString(), measured: data.metrics.measured_requests.values, latency: data.metrics.measured_latency.values, failures: data.metrics.measured_failures.values}),
    [`k6-busqueda-${SCENARIO}.json`]: JSON.stringify(data, null, 2),
  }
}

function duracionMs(texto) {
  const match = /^(\d+)(s|m)$/.exec(texto)
  if (!match) return 0
  return Number(match[1]) * (match[2] === 'm' ? 60000 : 1000)
}
