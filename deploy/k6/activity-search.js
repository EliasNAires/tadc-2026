import http from 'k6/http'
import { check, sleep } from 'k6'

const base = __ENV.BASE_URL || 'http://127.0.0.1:8088'
if (!/^http:\/\/(localhost|127\.0\.0\.1|nginx)(:\d+)?$/.test(base)) {
  throw new Error('BASE_URL debe apuntar al entorno local')
}

export const options = {
  scenarios: {
    search: {
      executor: 'constant-vus',
      vus: Number(__ENV.SEARCH_VUS || '1'),
      duration: __ENV.SEARCH_DURATION || '3m',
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
  sleep(0.1)
}
