# Feature: Resiliencia del proveedor legacy

- **ID:** F-031
- **Entrega:** 4
- **Estado:** Draft
- **Casos de uso:** `ConsultarPronosticoActividad` (HU-07) y, cuando el ADR de F-030 lo habilite, el monitor (HU-08) para usuarios legacy
- **ADR relacionados:** ADR-005, ADR-020. Umbrales, librería, TTL de la caché legacy y la forma del fallback son **pendientes de ADR**. No se fijan acá.

## Descripción

El consumo del binario legacy queda envuelto para que un proveedor inestable no cuelgue ni tumbe la aplicación. La consigna pide, como mínimo, estas técnicas, aplicadas al legacy (la cadena de F-008 no se reescribe):

- timeout en todas las llamadas
- reintentos con backoff exponencial y jitter
- circuit breaker
- caché de respuestas
- rate limit hacia el proveedor y por usuario
- validación de una respuesta "exitosa"
- fallback de la historia 3: o se usa el proveedor actual, o se degrada de forma explícita y el usuario se entera

Los números (timeout, cantidad de reintentos, umbral y ventana del breaker, TTL, cupos) salen del catálogo de fallas de F-028 y se justifican en un ADR. Esta feature queda en Draft hasta ese ADR. Los tests usan un stub, nunca el binario.

## Alcance

### Incluye
- Decoradores de infraestructura alrededor de `LegacyWeatherAdapter` (F-030), en el orden que el ADR fije. Librería de uso industrial; la candidata a nombrar en el ADR es Resilience4j. La feature no impone la librería.
- Caché de respuestas legacy cuya clave incluye el proveedor, para no mezclarse con la caché de F-008. No se cachea un error ni una respuesta que no pasó la validación.
- Rate limit global hacia el binario y rate limit por `userId` antes de llamarlo.
- Validación: el `id` de la response es el del request; `status` es `OK`; `temperature_c`, `precipitation_probability_pct` y `wind_kph` están presentes y son números. Una respuesta HTTP 200 que no cumple eso es un fallo.
- Fallback según el ADR de la historia 3.
- Tests de cada técnica con stub.
- Métricas que F-032 va a leer: estado del circuit breaker, hits y misses de la caché legacy, errores, y si la última interacción dejó al proveedor utilizable.

### No incluye
- Aplicar el mismo breaker a Open-Meteo, OpenWeatherMap o Visual Crossing.
- Elegir los números en este archivo.
- El load test (F-033), que usa esta feature ya integrada.
- Hosting del binario (F-028).

## Criterios de aceptación

- [ ] Toda llamada al legacy tiene timeout. Un stub que no responde no ocupa el hilo más que ese timeout, y `GET .../weather` igual termina.
- [ ] Ante fallos transitorios del stub hay reintentos con backoff exponencial y jitter. Un `status` `OK` válido no se reintenta.
- [ ] Con la cantidad de fallos que fije el ADR, el circuit breaker abre y las llamadas siguientes no llegan al stub hasta que corresponda un half-open.
- [ ] La segunda consulta a la misma clave de caché, dentro del TTL del ADR, no llama al stub. Un fallo no queda cacheado.
- [ ] Superado el cupo global, no hay más llamadas al stub. Superado el cupo del usuario, ese usuario no llama al stub y otro usuario todavía dentro de su cupo sí puede.
- [ ] HTTP 200 con `id` distinto, `status` distinto de `OK`, o sin los tres números, cuenta como fallo (entra a reintento / breaker / fallback) y no llega al `WeatherEvaluator` como pronóstico válido.
- [ ] El fallback implementado es exactamente el que diga el ADR (cadena actual, o `UNAVAILABLE` con la degradación visible de la historia 3).
- [ ] Los tests no levantan `tacs-*` ni abren un socket al puerto del binario.
- [ ] `docs/legacy-weather-provider.md` (F-028) suma, por cada falla reproducida, cómo la mitiga una de estas técnicas.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | Sin ruta nueva. Sigue `GET /api/activities/{externalId}/weather`. |
| Auth | JWT, igual que F-008 |
| Capa | infraestructura. El dominio sigue recibiendo `Forecast` o una excepción de proveedor. |
| Puertos | `WeatherProvider` (el legacy decorado), `WeatherCache` separada o clave con proveedor |
| Scheduler | no, salvo que el ADR de F-030 ya haya metido al monitor en el mismo camino |
| Colección(es) | `weatherObservations` solo cuando hay un `Forecast` válido (de legacy o del fallback, con el `source` de quien respondió) |

## Contratos API

Sin endpoints HTTP nuevos.

El JSON de `GET /api/activities/{externalId}/weather` sigue siendo el de F-008 **si** el ADR elige fallback silencioso a la cadena actual.

**Pendiente de ADR (historia 3):** si la decisión es degradación explícita, el usuario tiene que poder distinguir "el legacy no está disponible" de un `UNAVAILABLE` genérico. El badge actual de F-008 / F-010 dice "Sin datos disponibles" y no nombra al proveedor. El campo o el texto que informa la situación lo define el ADR junto con frontend-designer; esta feature no agrega un campo por su cuenta. Los GWT de abajo tienen las dos salidas y solo una va a quedar.

## Casos de uso (Given / When / Then)

### Resiliencia_timeout — happy

**Given** usuario `LEGACY`; el stub acepta la conexión y no responde; timeout del ADR = T
**When** `GET /api/activities/{externalId}/weather`
**Then** la llamada vuelve en un tiempo acotado por T (más el margen de los reintentos que el ADR permita); la respuesta de PlanCast es 200 y entra al fallback del ADR

### Resiliencia_reintento — happy

**Given** el stub falla las primeras N−1 veces y a la N responde `OK` válido; N es el máximo del ADR
**When** se consulta el pronóstico
**Then** 200 con `evaluation` distinta de `UNAVAILABLE`; el stub recibió N llamadas; las esperas entre llamadas crecen y no son idénticas (jitter)

### Resiliencia_circuitBreaker — happy

**Given** el breaker cerrado y el stub fallando siempre
**When** se supera el umbral del ADR y llega otra consulta
**Then** esa consulta no llama al stub; el estado observable del breaker es abierto

### Resiliencia_cache — happy

**Given** una respuesta `OK` válida ya guardada para la misma clave (proveedor + celda + instante) dentro del TTL
**When** otro request legacy pide esa clave
**Then** el stub no recibe la segunda llamada; `source` de la observación es `CACHE` o el valor que el ADR use para un hit legacy, sin pisar el hit de la cadena actual

### Resiliencia_rateLimitUsuario — happy

**Given** el usuario A agotó su cupo y el usuario B no
**When** A y B consultan pronóstico legacy
**Then** el stub no recibe la llamada de A; la de B sí, si el cupo global todavía da

### Resiliencia_respuestaInvalida — error del vendor

**Given** el stub responde HTTP 200, `status: OK`, y `temperature_c` ausente (o `id` que no es el enviado)
**When** se consulta el pronóstico
**Then** esa respuesta no se cachea y no se evalúa; cuenta como fallo del proveedor

### Resiliencia_fallback — happy

**Given** el legacy falla (breaker abierto, timeout o body inválido) y el ADR ya eligió una de las dos opciones
**When** `GET /api/activities/{externalId}/weather`
**Then** una sola de estas salidas, la del ADR:

- fallback al proveedor actual: 200 con pronóstico de la cadena F-008 y `source` de ese proveedor
- degradación explícita: 200 `evaluation: UNAVAILABLE` y la UI muestra la situación según el contrato que el ADR agregue

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/:externalId` |
| Componentes | el panel actual. Solo cambia si el ADR de degradación pide un texto o un badge distinto. |
| API consumida | `GET /api/activities/{externalId}/weather` |

## Modelo de datos (desnormalizado)

No agrega colección. Las métricas de breaker, ratio y errores viven en memoria de proceso salvo que el ADR de F-032 pida persistirlas. Una respuesta inválida no genera `weatherObservations`.

## Dependencias

- **Features:** F-028 (fallas reproducidas), F-030
- **Pendientes arquitectura** (todos bloquean pasar esta feature a Ready):
  - timeout, cantidad de reintentos, base y tope del backoff, umbral y tiempo de apertura del circuit breaker, con la justificación tomada de las fallas de F-028
  - TTL y clave de la caché legacy (la clave tiene que incluir el proveedor; el TTL no se copia de ADR-020 sin decirlo en el ADR)
  - cupo global y cupo por usuario, y qué ve el usuario cuando lo frena su propio cupo
  - historia 3: fallback a la cadena actual, o degradación explícita informada
  - librería

## Notas técnicas

- `PLANCAST_HTTP_TIMEOUT` (F-016) no reemplaza esta feature: no hay reintento, breaker, rate limit ni validación del body `OK`.
- Los tests de F-012 que mockean `WeatherProvider` siguen verdes: el monitor no entra a estos decoradores hasta el ADR de F-030.
- No cachear el fallo evita servir un `UNAVAILABLE` durante una hora cuando el binario ya volvió.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| Entrega 4, historia 3 | detalle de actividad; el texto de degradación queda pendiente del ADR |
| Entrega 4, NFR de consumo | sin pantalla; tests de infraestructura |
