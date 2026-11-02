# Feature: Estadísticas de los proveedores de clima

- **ID:** F-032
- **Entrega:** 4
- **Estado:** Done
- **Casos de uso:** estadísticas de plataforma (HU-14) extendidas con la historia 4 de la entrega 4
- **ADR relacionados:** ADR-041, ADR-046, ADR-049

## Descripción

El administrador ve, en las estadísticas, el circuit breaker de cada cliente HTTP saliente, el estado que se deriva de ese breaker, los errores desde el arranque del proceso y el hit ratio de las dos cachés de clima. También ve la serie de cambios de estado.

ADR-049 dejó un breaker por cliente (`open-meteo`, `openweathermap`, `visualcrossing`, `legacy-weather`, `telegram`). Esta feature lee esos cinco. No hay un breaker de `CURRENT` ni el valor `NOT_APPLICABLE`.

## Alcance

### Incluye
- Datos nuevos en `GET /api/admin/statistics`, sin sacar los campos de F-017.
- `GET /api/admin/weather-providers/history` con un punto por cada cambio de estado del breaker.
- Hit ratio de la caché de la cadena actual (ADR-020) y de la caché legacy (ADR-049).
- Bloque en `/admin` con los cinco clientes, las dos cachés y la serie.
- Lectura de las métricas que emite F-031.

### No incluye
- Definir los umbrales del breaker (F-031, ADR-049).
- Un gráfico distinto de una lista cronológica. No hay wireframe nuevo: se agrega al panel de F-017.
- Conteos de mensajes de Telegram. Sí se muestra el breaker del cliente `telegram`.
- Consultar `/readyz` del binario. El estado sale solo del breaker.

## Decisiones de esta feature

Quedaron cerradas al rearmar el contrato después de ADR-049:

- `status` se deriva del breaker de ese cliente: `CLOSED` → `OK`, `HALF_OPEN` → `DEGRADED`, `OPEN` → `DOWN`.
- `errors` son las llamadas que el breaker de ese cliente registró como falla desde el arranque del proceso. Un 4xx no cuenta. Un reinicio los vuelve a cero.
- `cacheHitRatio` es hits / (hits + misses) de esa caché. Sin muestras, el valor es 0. Una entrada vencida cuenta como miss. El ratio es de proceso y un reinicio lo vuelve a cero. No es por cliente: la cadena actual comparte una caché y el legacy tiene otra.
- La serie persiste en `httpClientStatusPoints`. Se escribe un punto cuando el breaker cambia de estado, no en un tick. Sobrevive al reinicio. Si falta `from` o `to`, la ventana es las últimas 24 horas hasta el instante de la consulta.

## Criterios de aceptación

- [x] Sin JWT → 401 `AUTHENTICATION_REQUIRED`. Con `role: USER` → 403 `ADMIN_REQUIRED`. Un JWT con claim admin y usuario `USER` en base → 403 (ADR-041).
- [x] Un admin recibe, para cada cliente HTTP (`open-meteo`, `openweathermap`, `visualcrossing`, `legacy-weather`, `telegram`): `circuitBreaker` (`CLOSED` | `OPEN` | `HALF_OPEN`), `status` (`OK` | `DEGRADED` | `DOWN`) y `errors` (entero ≥ 0).
- [x] `weatherCaches.current.cacheHitRatio` y `weatherCaches.legacy.cacheHitRatio` son hits / (hits + misses) de esa caché. Sin muestras, el valor es 0.
- [x] La serie devuelve puntos con `at`, `client`, `circuitBreaker` y `status`, ordenados por `at`, dentro del rango pedido.
- [x] `from` o `to` mal formado, o `from` posterior a `to`, → 400 `INVALID_QUERY_PARAMETER`.
- [x] Los campos de F-017 siguen presentes y con la misma definición, incluido `weatherObservationsCached` que ya resta `LEGACY` (F-030).
- [x] `/admin` muestra los cinco clientes, las dos cachés y la serie. Un 403 muestra el mismo mensaje que F-017.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/admin/statistics` (campos nuevos), `GET /api/admin/weather-providers/history` |
| Auth | JWT + `role: ADMIN` en base (ADR-041) |
| Capa | aplicación (lectura) + infraestructura (métricas de F-031 y la serie) |
| Puertos | `HttpClientMetrics`, `WeatherCacheStats`, `HttpClientStatusRepository`. El dominio no conoce Resilience4j. |
| Scheduler | no. El punto se escribe en la transición del breaker. |
| Colección(es) | `httpClientStatusPoints`. `weatherUsageCounters` no cambia. |

## Contratos API

### `GET /api/admin/statistics`

Se mantienen todos los campos de F-017. Se agregan `httpClients` y `weatherCaches`.

| | |
|--|--|
| **JWT** | sí — `role: ADMIN` en base |
| **Request** | sin query ni body |
| **Response 200** | el body de F-017 más el objeto de abajo |
| **Errores** | 401 `AUTHENTICATION_REQUIRED`; 403 `ADMIN_REQUIRED` |

```json
{
  "httpClients": [
    {
      "name": "open-meteo",
      "circuitBreaker": "CLOSED",
      "status": "OK",
      "errors": 0
    },
    {
      "name": "legacy-weather",
      "circuitBreaker": "OPEN",
      "status": "DOWN",
      "errors": 4
    }
  ],
  "weatherCaches": {
    "current": { "cacheHitRatio": 0.42 },
    "legacy": { "cacheHitRatio": 0.25 }
  }
}
```

`httpClients` trae los cinco nombres, en ese orden: `open-meteo`, `openweathermap`, `visualcrossing`, `legacy-weather`, `telegram`. `weatherByProvider` no cambia.

### `GET /api/admin/weather-providers/history`

| | |
|--|--|
| **JWT** | sí — `role: ADMIN` en base |
| **Request** | query opcional `from` y `to`, instantes ISO-8601. Si falta uno, `from` es ahora menos 24 h y `to` es ahora. |
| **Response 200** | `{ "points": [ { "at": "2026-10-20T18:00:00Z", "client": "legacy-weather", "circuitBreaker": "OPEN", "status": "DOWN" } ] }` |
| **Errores** | 401 `AUTHENTICATION_REQUIRED`; 403 `ADMIN_REQUIRED`; 400 `INVALID_QUERY_PARAMETER` |

`client` es el nombre del cliente HTTP. `status` es el derivado de `circuitBreaker` en ese punto. Los bordes del rango son inclusivos. El orden es `at` ascendente.

## Casos de uso (Given / When / Then)

### EstadisticasProveedor_sinJwt — error

**Given** sin header `Authorization`
**When** `GET /api/admin/statistics`
**Then** 401 `AUTHENTICATION_REQUIRED`

### EstadisticasProveedor_noAdmin — error

**Given** JWT de un usuario `USER`
**When** `GET /api/admin/weather-providers/history`
**Then** 403 `ADMIN_REQUIRED`

### EstadisticasProveedor_snapshot — happy

**Given** un admin; la caché legacy tuvo 1 hit y 3 misses; el breaker de `legacy-weather` está abierto y acumula 4 errores; `open-meteo` está cerrado
**When** `GET /api/admin/statistics`
**Then** 200; `weatherCaches.legacy.cacheHitRatio` es 0.25; el cliente `legacy-weather` tiene `circuitBreaker` `OPEN`, `status` `DOWN` y `errors` 4; `open-meteo` está presente; los campos de F-017 siguen en el body

### EstadisticasProveedor_historial — happy

**Given** un admin y dos puntos persistidos de `legacy-weather` dentro del rango, más uno fuera
**When** `GET /api/admin/weather-providers/history?from=...&to=...`
**Then** 200; `points` solo incluye ese rango, ordenado por `at`, cada uno con `client`, `circuitBreaker` y `status`

### EstadisticasProveedor_rangoInvalido — error

**Given** un admin
**When** `GET /api/admin/weather-providers/history?from=ayer`
**Then** 400 `INVALID_QUERY_PARAMETER`

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/admin` |
| Componentes | el panel de F-017 suma el bloque de clientes (estado, circuit breaker, errores), las dos cachés y la lista de cambios de las últimas 24 h |
| API consumida | `GET /api/admin/statistics` y `GET /api/admin/weather-providers/history` con `Authorization: Bearer` |

Textos de estado en español: OK, Degradado, Caído. Circuit breaker: Cerrado, Abierto, Semiabierto. Sin mostrar los nombres crudos de los campos (FED-018).

## Modelo de datos (desnormalizado)

Colección `httpClientStatusPoints`. No es recurso propio: la lee el historial de admin.

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `at` | datetime | Momento de la transición. |
| `client` | string | Nombre del cliente HTTP. |
| `circuitBreaker` | string | `CLOSED`, `OPEN` o `HALF_OPEN` después del cambio. |

El snapshot (`errors`, `cacheHitRatio` y el estado actual) vive en memoria del proceso.

## Dependencias

- **Features:** F-017, F-030, F-031
- **Pendientes arquitectura:** ninguno. La serie, el mapeo de estados y la ventana default quedaron cerrados arriba.

## Notas técnicas

- El puerto de métricas se puede sustituir en el test del snapshot. La serie se prueba contra Mongo.
- Un fallo al escribir el punto no falla la llamada HTTP que provocó la transición: se loguea y sigue.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-14 + historia 4 | `/admin` |
