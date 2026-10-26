# Proveedor de clima legacy (Humedad, Datos y Pronósticos S.A.)

Documentación del binario heredado de la Entrega 4, escrita **solo con lo que se reprodujo ejecutándolo**. Reemplaza a la documentación heredada (incompleta, ver `docs/sources/TP TACS 2026C2 – Entrega 4_ Proveedor de clima legacy.pdf`). Lo que no se reprodujo no se afirma como hecho.

- **Estado:** borrador de hallazgos (exploración local, 2026-10-26). Falta la columna de mitigación, que completa F-031.
- **Features relacionadas:** F-028 (hosting), F-030 (adaptador), F-031 (resiliencia), load test de la entrega.
- **Binario explorado:** `tacs-windows-amd64.exe` (15.386.112 bytes), corrido en Windows 11, fuera de contenedor.

> No incluir en este documento el token de API, `config.json`, `private.json` ni ningún refresh token.

## 1. Puesta en marcha

| Dato | Valor |
|------|-------|
| Ejecución | sin argumentos |
| Login | al iniciar pide sesión con una cuenta de Google institucional (`@frba.utn.edu.ar`) |
| Token | lo imprime tras el login; es de API y va en `Authorization: Bearer <token>` |
| Puerto | **9977** (respondió en `http://localhost:9977`) |

## 2. Endpoints (reproducidos)

| Método | Path | Auth | Respuesta observada |
|--------|------|------|---------------------|
| `GET` | `/healthz` | no | `200`, `text/plain`, cuerpo `ok`; en el estado "unresponsive" (F7) `503` con cuerpo `unresponsive` |
| `GET` | `/readyz` | no | `200`, `text/plain`, cuerpo `ok`; en el estado "not ready" (F7) `503` con cuerpo `not ready` |
| `GET` | `/ping` | sí | sin token: `401` `text/plain` `missing bearer token`; con token: `200` `pong` |
| `POST` | `/rpc` | sí | ver abajo |

### `POST /rpc`

Request:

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

Respuesta exitosa (la forma documentada, cuando llega bien formada):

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

Comportamiento confirmado del resultado:

- `location.lat` y `location.lon` vuelven **redondeados a 2 decimales**.
- `timestamp` vuelve **truncado a la hora** (`18:25:00Z` → `18:00:00Z`).
- El `id` del request vuelve tal cual en las respuestas bien formadas.
- Con las mismas coordenadas y hora, todas las respuestas válidas traen los mismos valores (28 °C, 15 %, 13,6 km/h).

### Errores del protocolo (cuerpo real)

Los errores lógicos viajan con **HTTP 200** y `status: "ERROR"`. Solo la autenticación usa HTTP 401.

```json
{ "id": "e5", "status": "ERROR", "error": { "code": "INVALID_PARAMS", "message": "params.location is off the map" } }
```

| Entrada | HTTP | `error.code` | `message` / nota |
|---------|------|--------------|------------------|
| Token inválido | 401 | `UNAUTHENTICATED` | `invalid token`, `id: null` |
| Sin token | 401 | `UNAUTHENTICATED` | `missing bearer token`, `id: null` |
| `method` distinto de `weather.forecast` | 200 | `METHOD_NOT_FOUND` | `the only method is "weather.forecast"` |
| `lat` fuera de rango (999) | 200 | `INVALID_PARAMS` | `params.location is off the map` |
| `lat` como string | 200 | `PARSE_ERROR` | `body is not a valid request envelope`, `id: null` |
| Sin `timestamp` | 200 | `INVALID_PARAMS` | `params.timestamp must be RFC 3339, like 2026-09-29T15:00:00Z` |
| `timestamp` sin `Z` | 200 | `INVALID_PARAMS` | mismo mensaje |
| `timestamp` no RFC 3339 (`manana`) | 200 | `INVALID_PARAMS` | a veces; ver intermitencia |
| Body vacío | 200 | `PARSE_ERROR` | a veces; ver intermitencia |
| JSON roto (`{"id":`) | 200 | `PARSE_ERROR` | a veces; ver intermitencia |
| Array `[]` | 200 | `PARSE_ERROR` | `body is not a valid request envelope` |
| Sin `id` | 200 | (ninguno) | responde `status: "OK"` con **`id: null`** |

Códigos vistos: `UNAUTHENTICATED`, `METHOD_NOT_FOUND`, `INVALID_PARAMS`, `PARSE_ERROR`.

## 3. Fallas descubiertas

Medición: llamadas secuenciales a `POST /rpc` con un request válido y timeout de cliente de 3 s, binario sano al arrancar.

| Corrida | Llamadas | OK | JSON inválido con HTTP 200 | Timeout |
|---------|----------|----|-----------------------------|---------|
| A (timeout 3 s) | 89 | ~51 | 19 (~21 %) | 18 (~20 %) |
| B (timeout 3 s) | 150 | 98 (65 %) | 25 (17 %), 7 de ellos HTML | 27 (18 %) |
| C (5 min, 2 workers, ~4 req/s, timeout 3 s) | 591 | 390 (66 %) | 103 (17 %), 27 de ellos HTML | 98 (17 %) |

En la corrida C, de unos 5 minutos de tráfico constante, la tasa de fallas fue estable (~34 %) en todas las ventanas de 10 s, `/healthz` respondió `200` en las 29 mediciones, el proceso no murió y no apareció ningún 503 (en esa ventana el log del binario registró solo minutos sanos y `not ready`, y `/healthz` no refleja `not ready`). Es decir: las fallas F1–F3 son un ruido de fondo permanente, y las caídas (F4) y el estado `unresponsive` (F7) son eventos aparte.

Cuando el binario contesta, lo hace rápido (mediana ≈ 3 ms). Las fallas se mezclan al azar con respuestas buenas: no hay una caída sostenida ni un patrón de ráfagas visible en la secuencia.

### F1. Timeouts intermitentes (el proceso no contesta)

- **Qué pasa:** ~1 de cada 5 requests válidos no recibe respuesta dentro de 3 s. En una corrida con timeout de 20 s también aparecieron esperas completas de 20 s, así que el cuelgue puede ser largo.
- **Cómo se detectó:** script de carga con timeout de cliente; se contó cada llamada que vencía.
- **Alcance:** no depende de la entrada. Se repitió cada caso 10 veces y los timeouts aparecieron también con el request de control válido (3 de 10) y con entradas válidas de todo tipo.
- **Mitigación:** _pendiente (F-031)_.

### F2. HTTP 200 con JSON inválido

- **Qué pasa:** ~1 de cada 6 respuestas llega con HTTP 200, `status` aparentemente `OK`, pero el cuerpo **no es JSON válido**. Variantes vistas:
  - `"result"=` en lugar de `"result":`
  - `"temperature_c"=28` en lugar de `"temperature_c":28`
  - comilla de apertura faltante: `...,temperature_c":28,...`
  - cuerpo cortado a mitad de la respuesta (`{"id":"p-4","status":"OK","res`)
- **Cómo se detectó:** el `JSON.parse` del script fallaba aun con HTTP 200.
- **Consecuencia:** el código HTTP y el prefijo `"status":"OK"` no alcanzan para confiar en la respuesta.
- **Mitigación:** _pendiente (F-031)_.

### F3. HTML con HTTP 200

- **Qué pasa:** algunas respuestas son una página `<html><head><title>502 Bad Gateway</title>...` con **HTTP 200**. Pasó 7 veces en 150 llamadas (corrida B) y también con entradas inválidas (JSON roto, timestamp 2099, `lat=999`).
- **Cómo se detectó:** el cuerpo no parseaba y empezaba con `<html`.
- **Mitigación:** _pendiente (F-031)_.

### F4. El proceso se cae solo (y lo avisa en su log)

- **Qué pasa:** el binario termina por su cuenta. Imprime `I don't want to do this anymore` seguido de `✗ server crashed` y el proceso desaparece. Ejemplo capturado (el binario arrancó a las 16:27:48):

  ```
  16:30:48  Everything is going well
  16:31:48  Everything is going well
  16:32:48  Everything is going well
  16:33:48  I don't want to do this anymore
  ✗ server crashed
  ```

- **El mensaje de despedida cambia.** En otra ejecución (arrancó 16:36:34) murió a las 16:50:34 con `Goodbye, cruel localhost` y el mismo `✗ server crashed`. Se vieron tres frases distintas: `I don't want to do this anymore`, `Goodbye, cruel localhost` e `I don't feel too well...` (esta última dos veces: a las 16:53:05 y a las 17:21:41). No se debe depender del texto.
- **Es parte de la misma evaluación por minuto de F7:** la caída ocurre en el instante de una evaluación (:48 en esa ejecución, el mismo segundo en que arrancó el proceso; en la anterior fue :58). Es decir, el crash es un cuarto resultado posible de ese sorteo cada minuto, no un fallo del sistema operativo ni una consecuencia de la carga.
- **Frecuencia:** cinco ejecuciones, cinco caídas. Vida de cada ejecución: ~38 minutos (con cargas de hasta 100 requests en paralelo), 6, 14, 1-2 (la que murió a las 16:53:05, a los pocos segundos o un minuto de arrancar) y 25 minutos. Son unas 85 evaluaciones con 5 caídas: del orden de **~6 % por minuto**, con una vida media de unos 15-17 minutos y una variación grande (de 1 a 38 minutos). Es una estimación gruesa por la cantidad de muestras, no un valor confirmado.
- **Cómo se detectó:** `ECONNREFUSED` en todas las llamadas siguientes, ausencia del proceso `tacs-windows-amd64` y, finalmente, el mensaje del log. Nadie tocó el proceso.
- **Cuándo ocurrió antes:** se vio al menos cuatro veces durante la exploración (incluida una vez con 5 requests en paralelo). Como el crash es independiente de la carga, esa caída con concurrencia debe leerse como una caída más del sorteo y no como efecto de la concurrencia; 2, 3, 5 (dos veces), 10, 20, 50 y 100 en paralelo no la volvieron a provocar.
- **Mitigación esperada:** política `restart` del contenedor (F-028) basada en que el proceso termine, no en los probes (ver F7). _Pendiente confirmar el tiempo de recuperación, y que un reinicio recupera el servicio sin intervención._

### F5. Los errores lógicos viajan con HTTP 200

- **Qué pasa:** `METHOD_NOT_FOUND`, `INVALID_PARAMS` y `PARSE_ERROR` llegan con HTTP 200; el único 4xx es 401. Un cliente que solo mire el código HTTP los toma como éxito.
- **Cómo se detectó:** casos borde manuales.
- **Mitigación:** _pendiente (F-030/F-031: validar `status`, `error` y la forma del body)_.

### F6. Respuesta `OK` sin `id`

- **Qué pasa:** un request sin `id` obtiene `status: "OK"` con `id: null`. El emparejamiento pedido-respuesta que la consigna menciona no se puede verificar en ese caso.
- **Cómo se detectó:** caso borde manual.
- **Mitigación:** _pendiente_ (el cliente siempre manda `id` y valida que coincida).

### F7. El binario cambia de estado de salud solo, cada minuto

- **Qué pasa:** el binario reevalúa su estado **una vez por minuto, en el segundo :58**, y lo imprime en su log con una de tres frases (más una cuarta, el crash de F4). El segundo de la evaluación coincide con el segundo en que arrancó el proceso. El estado dura hasta la siguiente evaluación:

  | Mensaje del log | Efecto observado |
  |-----------------|------------------|
  | `Everything is going well` | `/healthz`, `/readyz`, `/ping` y `POST /rpc` responden normal |
  | `Not ready - /readyz answers 503, /healthz still 200` | `/readyz` responde `503 not ready`; `/healthz` sigue en `200` |
  | `Unresponsive - every endpoint answers 503` | **todos** los endpoints responden `503 Service Unavailable`, `text/plain`, cuerpo `unresponsive`, en milisegundos |

- **Frecuencia (78 evaluaciones registradas en cuatro ejecuciones, sin contar las que terminaron en crash):** sano 55 (~70 %), `not ready` 14 (~18 %), `unresponsive` 9 (~12 %). Hubo hasta dos minutos `unresponsive` consecutivos (16:12–16:13 y 16:40–16:41), o sea ≥ 2 minutos con todo en 503. El log solo imprime los requests a `/healthz` y los cambios de estado; no imprime los `POST /rpc`.
- **Cómo se detectó:** primero como 503 inesperados durante las pruebas de carga y en reposo; después se confirmó con el log que imprimió el binario durante la sesión.
- **Independiente de la carga:** el estado cambia con o sin tráfico (apareció durante cargas y también en minutos sin requests). Las fallas por llamada de F1–F3 tampoco mostraron una diferencia visible entre minutos `not ready` y sanos en la corrida C. Estos dos puntos son observaciones, no una prueba.
- **Cómo se relaciona con el resto:** el estado de salud es un mecanismo distinto de las fallas por llamada de F1–F3. Con estado sano, `/rpc` igual falla ~34 % de las veces.
- **Consecuencias:**
  - `/healthz` solo detecta `unresponsive`; `/readyz` detecta `not ready` y `unresponsive`. Ninguno de los dos detecta las fallas parciales de F1–F3.
  - Un healthcheck con reinicio automático sobre `/healthz` o `/readyz` reiniciaría el contenedor cientos de veces por día aunque el proceso esté vivo: el 503 es un estado normal y transitorio de este binario, no una caída. Para F-028 el reinicio debe depender de que el proceso muera (política `restart`), no de estos probes, o tolerar al menos varios minutos consecutivos de 503.
  - Los 503 son rápidos (milisegundos), una señal clara para el circuit breaker y para distinguir "no disponible por estado" de "colgado" (timeout).

## 4. Implicancias para el diseño (para F-030 y F-031)

No son decisiones; son insumos para los ADR.

- Validar siempre: parseo JSON, `Content-Type`, `status == "OK"`, `id` igual al enviado, presencia y tipo de `temperature_c`, `precipitation_probability_pct`, `wind_kph`. Un 200 no es éxito.
- Con ~20 % de timeouts y ~17 % de cuerpos inválidos, **entre un tercio y 40 % de las llamadas individuales fallan**; los reintentos con backoff y jitter son útiles, pero hay que cuidar la cola de espera porque un timeout largo consume tiempo del request del usuario.
- El timeout de cliente debe ser corto: cuando el binario contesta lo hace en milisegundos.
- El circuit breaker no puede abrirse con un solo fallo: la tasa base de falla es alta incluso estando "sano". Los umbrales deben justificarse con estos números (~35-40 % de fallas por llamada) y no con 0 % de base.
- La caché de respuestas válidas es especialmente valiosa: el resultado es el mismo para las mismas coordenadas y hora (redondeadas a 2 decimales y a la hora), lo que sugiere una clave de caché de esa granularidad.
- No cachear errores ni respuestas que no pasaron la validación.
- Los probes sanos no sustituyen una verificación funcional del `POST /rpc` para el estado "degradado" del admin (historia 4).
- Concurrencia (60 llamadas por nivel): la tasa de fallas no cambia de forma notable al subir de 1 a 5 en paralelo (≈30-45 % de llamadas no OK en todos los niveles) y no se vio back pressure ni rate limit propio (no hubo 429 ni errores de rechazo). Se subió hasta 100 en paralelo (300 llamadas en ~5 s): 190 OK, 40 JSON inválido, 11 HTML, 59 timeout (~37 % de fallas), sin caída ni 503. El tiempo total baja porque los timeouts se solapan. Limitar la concurrencia (bulkhead) sigue siendo prudente por ser un servicio frágil, pero **no hay evidencia de que la concurrencia lo rompa**; el número se fija en el ADR con más pruebas.
- Distinguir cuatro estados del proveedor para las estadísticas de admin: sano (con fallas parciales por llamada), `not ready` (`/readyz` 503), `unresponsive` (todo 503 rápido) y caído (conexión rechazada).

## 5. Diagrama de despliegue

_Pendiente de ADR de topología (F-028)._ Debe mostrar API, Nginx, Mongo/Atlas y `legacy-weather` en red interna, sin puerto publicado.

## 6. Cómo se reprodujo

- El log que imprime el binario por consola (requests a `/healthz` y el estado de salud evaluado una vez por minuto, y el mensaje de cierre) fue la fuente de F7 y F4.
- Binario corrido a mano desde una carpeta fuera del repo.
- Pruebas con `curl` y con un script Node de llamadas secuenciales (timeout 3 s) que clasifica cada respuesta en OK, error del protocolo, JSON inválido, HTML, timeout o conexión rechazada. El script no se versiona acá; si se necesita para F-031 se rehace como stub o load test.
