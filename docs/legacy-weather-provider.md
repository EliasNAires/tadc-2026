# Proveedor de clima legacy (Humedad, Datos y Pronósticos S.A.)

Contrato del binario de la Entrega 4, tomado de una reconstrucción del binario que hizo el grupo (`server.go`, `forecast.go` y `analytics.go`; no se versiona porque el binario es material de la cátedra). Esa reconstrucción sale del binario (`tacs-windows-amd64.exe`, Go 1.26); no es el fuente original. Los nombres internos pueden diferir. El comportamiento de rutas, estados, errores y pronóstico es el de ese código.

`authenticate` (el chequeo del token) y el login de Google no están en esos dos archivos. Donde el texto del 401 depende de esa función, se marca.

- **Features relacionadas:** F-028 (hosting), F-030 (adaptador), F-031 (resiliencia), load test de la entrega.
- **Mitigación:** sección 5, "Cómo se detectó y cómo se mitiga" (F-028, F-031, ADR-049 y ADR-050).

> No incluir en este documento el token de API, `config.json`, `private.json` ni ningún refresh token.

## 1. Escucha y rutas

El proceso abre `127.0.0.1:9977` y registra solo estas cuatro rutas, con método incluido. Si no puede escuchar, o si el servidor termina con error, imprime el error y sale con código 1.

| Método | Path | Auth | Para qué |
|--------|------|------|----------|
| `GET` | `/ping` | sí | liveness autenticado |
| `GET` | `/healthz` | no | liveness |
| `GET` | `/readyz` | no | readiness |
| `POST` | `/rpc` | sí | pronóstico (`weather.forecast`) |

No hay otras rutas. `/debug` y `/pprof` pueden aparecer en el binario por la biblioteca estándar; este servidor no las registra.

Con el estado distinto de `unresponsive`:

| Request | HTTP | Cuerpo |
|---------|------|--------|
| Path no registrado | 404 | `404 page not found` |
| Método distinto sobre un path registrado | 405 | `Method Not Allowed` |

El `http.Server` no configura `ReadTimeout`, `WriteTimeout` ni `IdleTimeout`.

El log de consola (método, path, status y un texto, o la frase de estado) no modifica la respuesta HTTP. `POST /rpc` no escribe esa línea de request. En `unresponsive`, la línea se escribe para todos los paths salvo `/rpc`.

## 2. Estados del proceso

Hay una variable de estado, atómica, que arranca en **ok**. Una goroutine la reevalúa con un ticker de un minuto. El primer sorteo ocurre a los **60 s** de arrancar el listen (el ticker no dispara al inicio). El resultado queda fijo hasta el tick siguiente. El sorteo no depende de la carga ni de las requests en curso: una request ya adentro del handler sigue con el estado que vio al entrar.

En cada tick, en este orden:

1. Con probabilidad **1/10** el proceso termina. Imprime una de estas frases, al azar y pareja, después `server crashed`, y sale con código 1:
   - `I don't feel too well...`
   - `I don't want to do this anymore`
   - `Tell my goroutines I love them`
   - `Is it hot in here, or is it just my CPU?`
   - `Goodbye, cruel localhost`
2. Si no terminó, sortea un entero de 0 a 99:

| Resultado | Probabilidad en el tick | Probabilidad conjunta | Log | Efecto hasta el tick siguiente |
|-----------|-------------------------|----------------------|-----|--------------------------------|
| Crash | 10 % (se evalúa antes) | 10 % | frase de despedida y `server crashed` | el proceso ya no existe; la conexión se rechaza |
| `unresponsive` (estado 2) | 15 % de los ticks que siguen vivos | 13,5 % | `Unresponsive - every endpoint answers 503` | **toda** request, registrada o no, responde 503 antes de llegar al handler |
| `not ready` (estado 1) | 15 % de los ticks que siguen vivos | 13,5 % | `Not ready - /readyz answers 503, /healthz still 200` | solo `/readyz` responde 503; el resto sigue |
| `ok` (estado 0) | 70 % de los ticks que siguen vivos | 63 % | `Everything is going well` | las cuatro rutas responden según sus propias reglas |

Cada tick es independiente. `unresponsive` y `not ready` pueden repetirse varios minutos. La vida media, con el primer crash posible al minuto 1 y probabilidad 1/10 por tick, es de 10 minutos. El primer minuto de vida está siempre en `ok`.

### Qué responde cada ruta en cada estado

`http.Error` manda `Content-Type: text/plain; charset=utf-8` y el texto seguido de un salto de línea. `ok` y `pong` se escriben sin salto de línea.

| Ruta | `ok` | `not ready` | `unresponsive` |
|------|------|-------------|----------------|
| `GET /healthz` | 200, cuerpo `ok` | 200, cuerpo `ok` | 503, cuerpo `unresponsive` |
| `GET /readyz` | 200, cuerpo `ok` | 503, cuerpo `not ready` | 503, cuerpo `unresponsive` |
| `GET /ping` | 200 `pong`, o 401 si falla la auth | igual que en `ok` | 503 `unresponsive`, sin chequear el token |
| `POST /rpc` | la sección 4 | igual que en `ok`, incluido el sorteo por request | 503 `unresponsive`, sin auth, sin leer el body y sin el sorteo por request |
| Cualquier otra | 404 o 405 | 404 o 405 | 503 `unresponsive` |

`/healthz` solo cambia en `unresponsive`. `/readyz` cambia en `not ready` y en `unresponsive`. Ninguno de los dos ve el sorteo por request de `/rpc` (sección 4): un 200 de los probes convive con cuelgues y cuerpos rotos en el pronóstico.

## 3. `GET /healthz`, `GET /readyz`, `GET /ping`

### `GET /healthz`

Sin auth. Si el proceso no está `unresponsive`, responde **200** con cuerpo `ok`.

### `GET /readyz`

Sin auth. En `not ready`, **503** con cuerpo `not ready`. En `ok`, **200** con cuerpo `ok`. En `unresponsive` ni llega a este handler (503 `unresponsive`).

### `GET /ping`

Llama a `authenticate`. Si falla, **401** `text/plain` con `err.Error()` como cuerpo. Si pasa, **200** con cuerpo `pong`.

Textos de `authenticate` vistos al ejecutar el binario (la función no está en los archivos recuperados): `missing bearer token` y `invalid token`.

## 4. `POST /rpc`

Único método JSON-RPC: `weather.forecast`. El handler primero autentica, después lee el body (tope **64 KiB**), arma la respuesta lógica y recién ahí aplica el sorteo de la sección 4.3.

### 4.1 Autenticación

Si `authenticate` falla, la respuesta sale en el momento, siempre entera, y **no** entra al sorteo de cuerpo ni al cuelgue:

- HTTP **401**
- `Content-Type: application/json`
- `WWW-Authenticate: Bearer`
- Cuerpo:

```json
{ "id": null, "status": "ERROR", "error": { "code": "UNAUTHENTICATED", "message": "<err.Error()>" } }
```

`message` es el texto de `authenticate`. En las corridas se vieron `missing bearer token` e `invalid token`.

### 4.2 Parámetros y errores lógicos

Body JSON. Tope de lectura: 65536 bytes. El `id` es JSON crudo: se devuelve tal cual (string, número u objeto). Si falta, la respuesta lleva `"id": null`.

```json
{
  "id": "req-42",
  "method": "weather.forecast",
  "params": {
    "location": { "lat": -34.6037, "lon": -58.3816 },
    "timestamp": "2026-11-14T18:25:00Z"
  }
}
```

| Campo | Regla |
|-------|--------|
| `id` | Opcional. Cualquier valor JSON. Se ecoa. Ausente → `null`. |
| `method` | Tiene que ser exactamente `weather.forecast`. |
| `params.location.lat` | Número en el intervalo cerrado **[-90, 90]**. `0` es válido. Ausente o `null` no. |
| `params.location.lon` | Número en el intervalo cerrado **[-180, 180]**. Misma regla de presencia. |
| `params.timestamp` | String en `time.RFC3339`: fecha y hora con zona `Z` o desfase numérico (`±hh:mm`). Sin zona, o con fracción de segundo, no parsea. |

La validación se corta en el primer fallo, en este orden. El `id` de las filas con "ecoa `id`" es el del request; en las otras es `null` porque el envelope no llegó a interpretarse.

| Orden | Condición | `error.code` | `message` | `id` |
|------:|-----------|--------------|-----------|------|
| 1 | El body no se pudo leer, o supera 64 KiB | `INVALID_REQUEST` | `request body unreadable or over 64 KiB` | `null` |
| 2 | El JSON no entra en el envelope (vacío, array, JSON roto, `lat` string, tipo distinto) | `PARSE_ERROR` | `body is not a valid request envelope` | `null` |
| 3 | `method` distinto de `weather.forecast`, o ausente | `METHOD_NOT_FOUND` | `the only method is "weather.forecast"` | ecoa `id` |
| 4 | Falta `lat`, falta `lon`, o alguno es `null` | `INVALID_PARAMS` | `params.location needs both lat and lon` | ecoa `id` |
| 5 | `lat` fuera de [-90, 90] o `lon` fuera de [-180, 180] | `INVALID_PARAMS` | `params.location is off the map` | ecoa `id` |
| 6 | `timestamp` ausente o no es RFC 3339 | `INVALID_PARAMS` | `params.timestamp must be RFC 3339, like 2026-09-29T15:00:00Z` | ecoa `id` |
| 7 | Todo válido | — | `status` `OK` y objeto `result` | ecoa `id` |

Cuando esta respuesta lógica se envía entera, el HTTP es **200** y el `Content-Type` es `application/json`, también para los `ERROR`. El objeto que no corresponde se omite: un error no trae `result`, un OK no trae `error`.

Captura de un `method` distinto, en la rama que manda el JSON entero (`id` `req-42`):

```
HTTP/1.1 200 OK
Content-Type: application/json
Date: Wed, 28 Oct 2026 21:16:28 GMT
Content-Length: 120

{"id":"req-42","status":"ERROR","error":{"code":"METHOD_NOT_FOUND","message":"the only method is \"weather.forecast\""}}
```

Ejemplo de `INVALID_PARAMS` entero:

```json
{ "id": "e5", "status": "ERROR", "error": { "code": "INVALID_PARAMS", "message": "params.location is off the map" } }
```

Códigos de `error.code`: `UNAUTHENTICATED`, `INVALID_REQUEST`, `PARSE_ERROR`, `METHOD_NOT_FOUND`, `INVALID_PARAMS`.

### 4.3 Sorteo por request

Después de armar la respuesta lógica —el OK y también cualquiera de los errores de la tabla anterior— cada `POST /rpc` ya autenticado sortea:

| Rama | Probabilidad | Qué recibe el cliente |
|------|--------------|------------------------|
| Cuerpo roto | 20 % | HTTP **200**, `Content-Type: application/json`, y un cuerpo que no es el JSON armado |
| Cuelgue | 20 % | Nada. El handler espera a que el cliente cancele el request y ahí aborta. Dura lo que tarde el timeout del cliente. |
| JSON entero | 60 % | HTTP **200**, `Content-Type: application/json`, y el JSON de la sección 4.2 |

El 401 de la sección 4.1 no entra a este sorteo. En `unresponsive` el handler no corre, así que tampoco.

El 20 % de cuerpo roto se reparte en cinco formas, parejas (4 % de las requests autenticadas cada una):

| Forma | Qué cambia |
|-------|------------|
| Prefijo | Se corta el cuerpo en un largo al azar, entre 1 y el largo total menos 1 |
| Comilla | Se borra una `"` que no sea el primer byte |
| Cierre | El último byte se reemplaza por `,}`. Si eso siguiera siendo JSON válido, se manda la primera mitad del original |
| Igual | Un `:` pegado a la comilla de una clave pasa a ser `=` (`"result":` → `"result"=`) |
| HTML | El cuerpo pasa a ser exactamente `<html><head><title>502 Bad Gateway</title></head><body><h1>502 Bad Gateway</h1></body></html>`, con HTTP 200 y `Content-Type: application/json` |

Ese `Content-Type` va también en el prefijo, en el `=` y en el HTML. El header no alcanza para dar la respuesta por buena.

### 4.4 `result` cuando `status` es `OK`

```json
{
  "id": "req-42",
  "status": "OK",
  "result": {
    "location": { "lat": -34.6, "lon": -58.38 },
    "timestamp": "2026-11-14T18:00:00Z",
    "condition": "partly cloudy",
    "temperature_c": 28,
    "feels_like_c": 30.7,
    "humidity_pct": 67,
    "precipitation_probability_pct": 15,
    "precipitation_mm": 0,
    "wind_kph": 13.6,
    "wind_direction": "S"
  }
}
```

| Campo | Tipo | Regla |
|-------|------|--------|
| `location.lat`, `location.lon` | número | Las coordenadas de entrada, redondeadas a **2 decimales** (mitad se aleja de cero). |
| `timestamp` | string RFC 3339 | El instante de entrada truncado **a la hora** en la línea de tiempo absoluta, formateado con el desfase horario del request. `2026-11-14T18:25:00Z` vuelve `2026-11-14T18:00:00Z`. |
| `condition` | string | `clear`, `partly cloudy`, `overcast`, `fog`, `rain`, `thunderstorm` o `snow`. |
| `temperature_c`, `feels_like_c` | número | Un decimal. |
| `humidity_pct` | entero | 35–94; con `fog`, 90–100. |
| `precipitation_probability_pct` | entero | Depende de `condition` (tabla de abajo). |
| `precipitation_mm` | número | Un decimal. 0 salvo `rain`, `thunderstorm` y `snow`. |
| `wind_kph` | número | Un decimal. Parte de 5 y queda en 110 como máximo; con `thunderstorm` se le suman 20 después de ese tope. |
| `wind_direction` | string | Una de `N`, `NE`, `E`, `SE`, `S`, `SW`, `W`, `NW`. |

El pronóstico es una función de la latitud redondeada, la longitud redondeada y el unix de la hora truncada. Dos requests con esa misma clave, aunque el `id` o los segundos cambien, producen el mismo `result`. La fórmula numérica (estación, hora solar, ruido) está en `forecastFor` dentro de `forecast.go`.

| `condition` | Peso en el sorteo del pronóstico | `precipitation_probability_pct` | `precipitation_mm` |
|-------------|----------------------------------|---------------------------------|--------------------|
| `clear` | 40 % | 0–9 | 0 |
| `partly cloudy` | 25 % | 10–24 | 0 |
| `overcast` | 15 % | 20–39 | 0 |
| `fog` | 5 % | 10–29 | 0. La humedad pasa a 90–100. |
| `rain` | 10 % | 60–89 | desde 0,2 inclusive hasta 4,2 exclusive, antes de redondear a un decimal |
| `thunderstorm` | 5 % | 80–100 | desde 5 inclusive hasta 25 exclusive, antes de redondear. El viento suma 20. |
| `snow` | reemplaza a `rain` o `thunderstorm` | el de la condición que reemplazó | el de esa condición, si la temperatura antes de redondear es ≤ 0,5 °C |

## 5. Fallas que este contrato impone

El mecanismo ya no es una hipótesis de las corridas: es el código de las secciones 2 y 4. La mitigación de cada falla está en la tabla de abajo.

| Falla | Cuándo | Cómo se ve |
|-------|--------|------------|
| Cuelgue | 20 % de cada `POST /rpc` autenticado, con el proceso fuera de `unresponsive` | el cliente no recibe bytes; se libera cuando él cancela |
| Cuerpo inválido con HTTP 200 | 20 % de esas mismas requests (prefijo, comilla, cierre, `=`, o HTML) | HTTP 200 y `Content-Type: application/json`, y el cuerpo no parsea al `result` esperado |
| Error lógico con HTTP 200 | entrada que cae en la tabla de la sección 4.2, y además sale en la rama del 60 % | `status` `ERROR` y objeto `error`. Las otras dos ramas lo tapan con un cuelgue o un cuerpo roto |
| `id` null | request sin `id`, o error de las filas 1 y 2 | `"id": null` con `status` `OK` o `ERROR` |
| `not ready` | 13,5 % de los ticks | `GET /readyz` en 503 `not ready`; `/healthz`, `/ping` y `/rpc` siguen |
| `unresponsive` | 13,5 % de los ticks | toda request en 503 `unresponsive`, en el acto |
| Crash | 10 % de los ticks, desde el minuto 1 | el proceso sale con código 1; las conexiones siguientes se rechazan |

Para un request **válido** y autenticado, con el proceso en `ok` o en `not ready`: 60 % JSON `OK` usable, 20 % cuerpo inusable, 20 % cuelgue. Un 200 no dice que el pronóstico sirva.

Además, dos fallas de hosting, porque el binario no fue pensado para correr en contenedores:

| Falla | Cuándo | Cómo se ve |
|-------|--------|------------|
| Escucha solo en loopback | siempre (sección 1) | abre `127.0.0.1:9977`; otro contenedor de la red de Compose no lo alcanza |
| Login interactivo de Google | en cada arranque sin sesión guardada | el proceso pide iniciar sesión antes de atender; un contenedor que reinicia solo no tiene quién lo complete |

### Cómo se detectó y cómo se mitiga

La detección sale de la reconstrucción del binario y de la línea de log o la respuesta HTTP que deja cada falla. La mitigación es la configuración de ADR-049 (API) y de ADR-050 (`legacy-lb`).

| Falla | Cómo se detectó | Cómo se mitiga |
|-------|-----------------|----------------|
| Cuelgue | Sección 4.3. El `http.Server` no tiene `WriteTimeout` (sección 1): sin timeout propio, el cliente espera para siempre | `legacy-lb` corta a los 600 ms (`timeout server`) y reintenta en otra réplica. La API corta a los 2 s y reintenta, hasta 3 intentos con backoff exponencial de 200 a 500 ms y jitter. El cuelgue cuenta para el circuit breaker |
| Cuerpo inválido con HTTP 200 | Sección 4.3: cinco formas, todas con `Content-Type: application/json`, incluido un HTML de `502 Bad Gateway` | `LegacyWeatherAdapter` no da por bueno el 200: exige que parsee, `status` `OK`, el mismo `id` enviado y los tres números que evalúa el dominio. Si no, es una falla: se reintenta y cuenta para el breaker. Solo se cachea una respuesta que pasó esa validación |
| Error lógico con HTTP 200 | Tabla de la sección 4.2 | No se reintenta: la misma entrada repite el mismo error. La consulta sigue por la cadena actual (fallback) |
| `id` null | Sección 4.2: el `id` se ecoa y, si falta, vuelve `null` | El adaptador manda siempre un `id` propio (`req-<uuid>`) y exige que vuelva igual. Un `OK` con otro `id` se trata como cuerpo roto y se reintenta |
| `not ready` | Log `Not ready - /readyz answers 503, /healthz still 200`; `GET /readyz` en 503 | Ninguna, a propósito: `/rpc` sigue respondiendo. `legacy-lb` chequea `/healthz` y no `/readyz`, para no sacar una réplica que atiende bien. No hay reinicio por health |
| `unresponsive` | Log `Unresponsive - every endpoint answers 503`; toda request en 503 | `legacy-lb` chequea `/healthz` cada 2 s y saca la réplica a la primera falla (`fall 1`). Un 503 se reintenta en otra réplica (`retry-on 503`, `option redispatch`). Si están todas así, la API reintenta, el breaker se abre y la consulta sigue por la cadena actual |
| Crash | Log con la frase de despedida y `server crashed`; el contenedor sale con código 1 | `restart: always` lo levanta solo. Mientras tanto atienden las otras réplicas: `legacy-lb` reintenta la conexión rechazada en otra (`conn-failure`). La réplica que vuelve copia la sesión de `/seed` y no pide login |
| Escucha solo en loopback | Sección 1 | Sidecar `socat` en cada contenedor, que reexpone `127.0.0.1:9977` en `:9978` dentro del mismo network namespace. `legacy-lb` agrupa las réplicas y es lo único que ve la API. Ningún servicio legacy publica puertos (ADR-050) |
| Login interactivo de Google | Al levantar el binario por primera vez | Login una sola vez con `deploy/legacy-up.sh` (relay de OAuth). La sesión queda en `deploy/legacy-weather-session`, que no se versiona (`.gitignore`). Cada réplica la copia al arrancar desde `/seed`, montado de solo lectura |

Para todas las filas vale el último recurso de ADR-049: si el legacy falla, el breaker está abierto o el usuario agotó su cupo de 10 consultas por minuto, `WeatherService` pide el pronóstico a la cadena actual (Open-Meteo → OpenWeatherMap → Visual Crossing). La app sigue respondiendo; el load test de F-033 lo midió con el legacy sano y caído (`deploy/README.md`).

Lo que no queda cubierto del todo: con fallas lentas (cuelgues de 2 s y 3 intentos) el breaker tarda casi 30 s en juntar sus 20 llamadas mínimas, y mientras tanto una consulta puede tardar hasta 8 s. Está medido en el hallazgo del load test del 02/11 (`deploy/README.md`).

## 6. Implicancias para el diseño (para F-030 y F-031)

No son decisiones; son insumos para los ADR. Los números y el fallback quedaron cerrados en ADR-049.

- Validar siempre el cuerpo: que parsee, que `status` sea `OK`, que `id` sea el enviado, y que `temperature_c`, `precipitation_probability_pct` y `wind_kph` estén y tengan tipo. El `Content-Type: application/json` va también en el HTML y en el JSON roto.
- El cuelgue dura lo que el cliente espere. Un timeout corto alcanza: la rama que responde lo hace sin espera propia del servidor.
- Reintentar cuelgue y cuerpo roto. Si el JSON parseó y `status` es `ERROR`, el reintento con la misma entrada repite el mismo error lógico (cuando sale entero).
- La tasa base de falla de un request válido, con el proceso vivo y fuera de `unresponsive`, es **40 %**. El circuit breaker tiene que quedar por encima de eso. El 503 de `unresponsive` y la conexión rechazada son otra señal: el proceso está en el otro sorteo, el de cada minuto.
- Caché por `lat`/`lon` a 2 decimales y timestamp truncado a la hora. Es la misma clave que usa el pronóstico. Guardar solo respuestas que pasaron la validación.
- `/healthz` y `/readyz` en 503 son estados normales del minuto (13,5 % cada uno). Un healthcheck que reinicie el contenedor los tomaría por caída. El reinicio corresponde al exit del proceso (10 % por minuto).
- Cuatro estados útiles para el admin: `ok` (con el 40 % de falla por request), `not ready`, `unresponsive` y caído. Los probes en 200 no dicen que `/rpc` esté contestando bien.

## 7. Telemetría

No se usa desde PlanCast. No hay ruta para consultarla ni un panel nuestro. El binario, al arrancar, reporta solo uso y disponibilidad a la URL que ya trae adentro (`analytics_url`, en la config embebida `config.json`). El adaptador no la configura y no la apaga.

Si esa URL está vacía, no acumula nada y no hay envío. Con la config del binario, el reporte sale solo. Un fallo de ese POST no cambia `/healthz`, `/readyz`, `/ping` ni `/rpc`, y no tira el proceso.

| Momento | Evento | Qué informa |
|---------|--------|-------------|
| Arranque | `start` | el proceso levantó |
| Cada `analytics_interval` | `up` | sigue vivo. El primero espera un tick; `start` sale en ese mismo envío |
| Cada request HTTP, al terminar | `request` | que hubo una llamada, con el resultado de la auth, el User-Agent y el status. El 401 queda marcado aparte |
| Salida por `fatal` (crash del minuto, o error de arranque) | `stop` | el proceso termina, y manda lo que haya quedado en el lote |

El intervalo es una duración (`30s` es el ejemplo del mensaje de error). Solo se exige si hay URL. `domain` es otro campo de esa config: si falta, el proceso imprime `config.json: no domain` y sale con código 1.

El envío es un `POST` del lote en JSON, cifrado con AES-GCM (la clave de 32 bytes de `private.json`, la misma que firma el token). El cuerpo va como `application/octet-stream`, con `Authorization: Bearer`. Los nombres de cada campo del JSON del evento no quedaron separados del tipo; los cuatro de arriba son los `kind` que arma el binario.

Para el despliegue: el contenedor necesita salida a internet para ese POST. No se publica junto con el puerto del pronóstico. `config.json` y `private.json` no se crean ni se editan: `main` no los abre del disco; hace `json.Unmarshal` de los bytes que ya trae el binario, y esos nombres solo aparecen en los mensajes de error. Lo que sí va al volumen, y no se versiona, es la sesión de Google del primer login.

Un receptor propio queda fuera de la entrega (F-028, F-030 y F-031). La `analytics_url` embebida apunta a `https://tacs.dale.ar/config`, un servicio de la cátedra. PlanCast no lo opera y no consulta esos eventos. Editar el `config.json` del volumen no redirige el `POST`. Un servidor que aceptara `application/octet-stream` y descifrara el lote con AES-GCM no recibiría ese tráfico. Los nombres de los campos del JSON del evento tampoco quedaron recuperados, así que el cuerpo descifrado no es un contrato cerrado. La única consecuencia de despliegue sigue siendo la salida a internet del contenedor.

## 8. Diagrama de despliegue

Topología decidida en [ADR-050](arquitecture/arquitecture_decisions.md) (`docs/arquitecture/arquitecture_decisions.md`). El binario escucha solo en `127.0.0.1:9977`; cada contenedor `legacy-weather` suma un sidecar `socat` que lo reexpone en `:9978` dentro del mismo contenedor, y `legacy-lb` (HAProxy) agrupa las réplicas por nombre de servicio. Nada del stack legacy publica puertos al host.

```mermaid
graph LR
    CF["Cloudflare"] --> NGINX["nginx"]
    NGINX --> API["api"]
    API --> MONGO[("Mongo / Atlas")]
    API --> LB["legacy-lb<br/>HAProxy :9977"]
    LB --> L1["legacy-weather #1<br/>socat :9978 -> 127.0.0.1:9977"]
    LB --> L2["legacy-weather #2"]
    LB --> L3["legacy-weather #3"]
    L1 -.->|telemetría| TACS["tacs.dale.ar"]
    L2 -.->|telemetría| TACS
    L3 -.->|telemetría| TACS
```

Red interna de Compose, sin `ports:` publicados en ningún servicio legacy. El detalle de cada decisión (chequeo activo, timeouts, reintentos, siembra de sesión) está en el ADR.
