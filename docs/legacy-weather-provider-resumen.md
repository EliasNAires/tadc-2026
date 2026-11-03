# Proveedor de clima legacy: resumen para diseño

Versión corta de [`legacy-weather-provider.md`](legacy-weather-provider.md), para F-030/F-031 (adaptador y resiliencia) y F-028 (despliegue). El contrato sale de `deploy/weather-provider-bins/recovered/server.go`, `forecast.go` y `analytics.go`. Ante cualquier duda, manda el documento completo.

## 1. Qué es y cómo se contacta

- Escucha solo en **`127.0.0.1:9977`**. Rutas registradas: `GET /ping`, `GET /healthz`, `GET /readyz`, `POST /rpc`. Otra ruta: 404. Otro método sobre esas rutas: 405. Las dos quedan tapadas por un 503 cuando el estado es `unresponsive`.
- Auth en `/ping` y en `POST /rpc`, vía `authenticate` (no está en esos archivos). Header `Authorization: Bearer <token>`.

| Método | Path | Auth | Respuesta con el proceso en `ok` |
|--------|------|------|-----------------------------------|
| `GET` | `/healthz` | no | `200`, cuerpo `ok` |
| `GET` | `/readyz` | no | `200`, cuerpo `ok` |
| `GET` | `/ping` | sí | `200`, cuerpo `pong`. Si falla la auth: `401` `text/plain` con el texto de `authenticate` |
| `POST` | `/rpc` | sí | JSON `application/json`. Ver abajo |

## 2. Estados, una vez por minuto

Arranca en **ok**. El primer sorteo es a los 60 s; después, cada 60 s. El estado queda fijo hasta el tick siguiente. En cada tick: **10 %** el proceso sale con código 1; si sigue, **15 %** `unresponsive`, **15 %** `not ready`, **70 %** `ok`. En conjunto: crash 10 %, `unresponsive` 13,5 %, `not ready` 13,5 %, `ok` 63 %. Vida media 10 minutos.

| Estado | Log | Efecto |
|--------|-----|--------|
| `ok` | `Everything is going well` | las cuatro rutas siguen sus reglas, con el sorteo de `/rpc` |
| `not ready` | `Not ready - /readyz answers 503, /healthz still 200` | solo `GET /readyz` → 503, cuerpo `not ready`. El resto igual que en `ok` |
| `unresponsive` | `Unresponsive - every endpoint answers 503` | toda request → 503, cuerpo `unresponsive`, sin ejecutar handlers |
| crash | una frase de despedida y `server crashed` | el proceso termina. Frases: `I don't feel too well...`, `I don't want to do this anymore`, `Tell my goroutines I love them`, `Is it hot in here, or is it just my CPU?`, `Goodbye, cruel localhost` |

Los 503 de los probes son `text/plain` y salen en el acto. `/healthz` solo ve `unresponsive`. `/readyz` ve `not ready` y `unresponsive`. Ninguno ve el 40 % de falla por request de `/rpc`.

## 3. `POST /rpc`

Único método: `weather.forecast`.

```json
{ "id": "req-42", "method": "weather.forecast",
  "params": { "location": { "lat": -34.6037, "lon": -58.3816 }, "timestamp": "2026-11-14T18:25:00Z" } }
```

```json
{ "id": "req-42", "status": "OK",
  "result": { "location": { "lat": -34.6, "lon": -58.38 }, "timestamp": "2026-11-14T18:00:00Z",
              "condition": "partly cloudy", "temperature_c": 28, "feels_like_c": 30.7, "humidity_pct": 67,
              "precipitation_probability_pct": 15, "precipitation_mm": 0, "wind_kph": 13.6, "wind_direction": "S" } }
```

Parámetros: `lat` en [-90, 90], `lon` en [-180, 180], los dos números presentes; `timestamp` en RFC 3339 con zona (`Z` o `±hh:mm`, sin fracción de segundo). `lat`/`lon` vuelven a 2 decimales y `timestamp` truncado a la hora. La misma clave (coordenadas redondeadas + hora truncada) siempre da el mismo `result`. Condiciones: `clear`, `partly cloudy`, `overcast`, `fog`, `rain`, `thunderstorm`, `snow`.

Orden de la respuesta lógica. El HTTP de todas estas filas, cuando el cuerpo sale entero, es **200**. El `id` se ecoa salvo en las dos primeras y en el 401.

| Condición | `error.code` | `message` |
|-----------|--------------|-----------|
| Token rechazado (sale siempre entero, HTTP **401**, `WWW-Authenticate: Bearer`, y no entra al sorteo de abajo) | `UNAUTHENTICATED` | el texto de `authenticate`. Vistos: `missing bearer token`, `invalid token`. `id` null |
| Body ilegible o de más de 64 KiB | `INVALID_REQUEST` | `request body unreadable or over 64 KiB` |
| JSON que no es el envelope | `PARSE_ERROR` | `body is not a valid request envelope` |
| Otro `method` | `METHOD_NOT_FOUND` | `the only method is "weather.forecast"` |
| Falta `lat` o `lon` | `INVALID_PARAMS` | `params.location needs both lat and lon` |
| Coordenada fuera de rango | `INVALID_PARAMS` | `params.location is off the map` |
| `timestamp` que no parsea | `INVALID_PARAMS` | `params.timestamp must be RFC 3339, like 2026-09-29T15:00:00Z` |

Cualquier `method` distinto de `weather.forecast`, en la rama del JSON entero:

```
HTTP/1.1 200 OK
Content-Type: application/json
Date: Wed, 28 Oct 2026 21:16:28 GMT
Content-Length: 120

{"id":"req-42","status":"ERROR","error":{"code":"METHOD_NOT_FOUND","message":"the only method is \"weather.forecast\""}}
```

Sobre esa respuesta lógica, cada `/rpc` ya autenticado sortea: **20 %** HTTP 200 con cuerpo roto (prefijo cortado, una comilla borrada, el cierre cambiado, un `:` reemplazado por `=`, o un HTML `502 Bad Gateway`), **20 %** no contesta hasta que el cliente cancela, **60 %** manda el JSON. El `Content-Type` es `application/json` en las tres ramas que escriben cuerpo, incluida la del HTML. Un request válido termina usable el 60 % de las veces.

## 4. Conclusiones para el diseño

**Resiliencia (F-030/F-031)**

- Validar parseo, `status == "OK"`, `id` igual al enviado, y tipo de `temperature_c`, `precipitation_probability_pct` y `wind_kph`. Un 200, y también `Content-Type: application/json`, conviven con cuerpo roto y con `status` `ERROR`.
- Timeout corto: el cuelgue no tiene duración propia; espera a que el cliente corte.
- Reintentar cuelgue y cuerpo roto. Un `ERROR` ya parseado depende de la entrada.
- Circuit breaker por encima del **40 %** de falla base de un request válido (20 % cuelgue + 20 % cuerpo roto), con el proceso vivo y fuera de `unresponsive`. El 503 inmediato y la conexión rechazada son el sorteo por minuto, no ese 40 %.
- Caché por lat/lon a 2 decimales + hora truncada. Solo respuestas validadas.
- Admin: `ok` (con fallas parciales), `not ready`, `unresponsive` y caído. Los probes en 200 no prueban `/rpc`.

**Despliegue (F-028)**

- Restart por fin del proceso: **10 % por minuto** desde el minuto 1. `/healthz` y `/readyz` en 503 son estados normales (13,5 % cada uno); reiniciar por ellos tumba un proceso vivo.
- El listen es loopback `127.0.0.1:9977`. Topología de red: [ADR-050](arquitecture/arquitecture_decisions.md) — sidecar `socat` por réplica (`:9978`) + `legacy-lb` (HAProxy) agrupando por nombre de servicio, sin puertos publicados.

```mermaid
graph LR
    CF["Cloudflare"] --> NGINX["nginx"] --> API["api"]
    API --> MONGO[("Mongo / Atlas")]
    API --> LB["legacy-lb<br/>HAProxy :9977"]
    LB --> L1["legacy-weather x3"]
    L1 -.->|telemetría| TACS["tacs.dale.ar"]
```

- Telemetría: no se llama ni se configura, y no hace falta un receptor propio. El binario manda solo `start`, `up` (cada `analytics_interval`), `request` y `stop` a `https://tacs.dale.ar/config` (servicio de la cátedra, embebido en el binario). Editar el `config.json` del volumen no redirige ese `POST`. Si el envío falla, la API de clima sigue igual. El contenedor necesita salida a internet. Detalle en la sección 7 del documento completo.
