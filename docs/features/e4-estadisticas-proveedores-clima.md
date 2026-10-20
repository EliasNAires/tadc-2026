# Feature: Estadísticas de los proveedores de clima

- **ID:** F-032
- **Entrega:** 4
- **Estado:** Draft
- **Casos de uso:** estadísticas de plataforma (HU-14) extendidas con la historia 4 de la entrega 4
- **ADR relacionados:** ADR-041, ADR-046. Granularidad de la serie temporal y si el ratio sobrevive un reinicio son **pendientes de ADR**.

## Descripción

El administrador ve, en las estadísticas, el estado y el uso de cada proveedor (el actual y el legacy): hit ratio de la caché, estado del circuit breaker, errores y el estado del proveedor (`OK`, `DEGRADED`, `DOWN`) en el tiempo.

Los tres estados los nombra la consigna. Cómo se derivan de `/readyz`, del breaker y de los errores lo cierra el ADR cuando F-028 haya reproducido los modos del binario (`readyz` 503 con `healthz` 200, "unresponsive", `main.degraded`).

## Alcance

### Incluye
- Datos nuevos en `GET /api/admin/statistics`, sin sacar los campos de F-017.
- `GET /api/admin/weather-providers/history` con la serie de estados.
- Clave `LEGACY` en `weatherByProvider` (la fórmula de caché ya la ajusta F-030).
- Bloque en `/admin` para los dos proveedores.
- Lectura de las métricas que emite F-031.

### No incluye
- Definir los umbrales del breaker (F-031).
- Un gráfico distinto del que alcance para leer la serie. No hay wireframe nuevo: se agrega al panel de F-017.
- Métricas de Telegram o de actividades.

## Criterios de aceptación

- [ ] Sin JWT → 401 `AUTHENTICATION_REQUIRED`. Con `role: USER` → 403 `ADMIN_REQUIRED`. Un JWT con claim admin y usuario `USER` en base → 403 (ADR-041).
- [ ] Un admin recibe, para `CURRENT` y para `LEGACY`: `status` (`OK` | `DEGRADED` | `DOWN`), `circuitBreaker` (`CLOSED` | `OPEN` | `HALF_OPEN` | `NOT_APPLICABLE`), `cacheHitRatio` (0 a 1) y `errors` (entero ≥ 0).
- [ ] `cacheHitRatio` es hits / (hits + misses) de la caché de ese proveedor. Sin muestras, el valor es 0.
- [ ] `CURRENT` puede ir con `circuitBreaker: NOT_APPLICABLE` porque F-031 no envuelve esa cadena.
- [ ] La serie devuelve puntos con `at`, `provider` y `status`, ordenados por `at`, dentro del rango pedido.
- [ ] Los campos de F-017 siguen presentes y con la misma definición, salvo `weatherObservationsCached`, que ya resta `LEGACY` (F-030).
- [ ] `/admin` muestra los dos proveedores y la serie. Un 403 muestra el mismo mensaje que F-017.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/admin/statistics` (campos nuevos), `GET /api/admin/weather-providers/history` |
| Auth | JWT + `role: ADMIN` en base (ADR-041) |
| Capa | aplicación (lectura) + infraestructura (métricas de F-031 y la serie) |
| Puertos | un puerto de métricas de clima, implementado en infra. El dominio no conoce al breaker. |
| Scheduler | no, salvo que el ADR persista la serie con un tick |
| Colección(es) | `weatherUsageCounters` (conteo `LEGACY`, ya en F-030). La serie: ver pendiente. |

## Contratos API

### `GET /api/admin/statistics`

Se mantienen todos los campos de F-017. Se agrega `weatherProviders`.

| | |
|--|--|
| **JWT** | sí — `role: ADMIN` en base |
| **Request** | sin query ni body |
| **Response 200** | el body de F-017 más el objeto de abajo |
| **Errores** | 401 `AUTHENTICATION_REQUIRED`; 403 `ADMIN_REQUIRED` |

```json
{
  "weatherProviders": {
    "current": {
      "status": "OK",
      "circuitBreaker": "NOT_APPLICABLE",
      "cacheHitRatio": 0.42,
      "errors": 3
    },
    "legacy": {
      "status": "DEGRADED",
      "circuitBreaker": "HALF_OPEN",
      "cacheHitRatio": 0.15,
      "errors": 28
    }
  }
}
```

`weatherByProvider` incluye `LEGACY` junto a `OPEN_METEO`, `OPENWEATHERMAP` y `VISUALCROSSING` (0 si no hay observaciones).

### `GET /api/admin/weather-providers/history`

| | |
|--|--|
| **JWT** | sí — `role: ADMIN` en base |
| **Request** | query opcional `from` y `to`, instantes ISO-8601. Si faltan, el ADR fija la ventana por defecto. Un valor mal formado → 400 `INVALID_QUERY_PARAMETER`. |
| **Response 200** | `{ "points": [ { "at": "2026-10-20T18:00:00Z", "provider": "CURRENT" \| "LEGACY", "status": "OK" \| "DEGRADED" \| "DOWN" } ] }` |
| **Errores** | 401 `AUTHENTICATION_REQUIRED`; 403 `ADMIN_REQUIRED`; 400 `INVALID_QUERY_PARAMETER` |

El tamaño de cada punto (minuto, hora, cada cambio de estado) es pendiente de ADR. El contrato de un punto no cambia con esa decisión.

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

**Given** un admin; la caché legacy tuvo 1 hit y 3 misses; el breaker legacy está abierto; el stub de métricas reporta 4 errores legacy
**When** `GET /api/admin/statistics`
**Then** 200; `weatherProviders.legacy.cacheHitRatio` es 0.25; `circuitBreaker` es `OPEN`; `errors` es 4; `weatherProviders.current` está presente; los campos de F-017 siguen en el body

### EstadisticasProveedor_historial — happy

**Given** un admin y dos puntos persistidos o registrados para `LEGACY` dentro del rango
**When** `GET /api/admin/weather-providers/history?from=...&to=...`
**Then** 200; `points` solo incluye ese rango, ordenado por `at`, cada uno con `provider` y `status` del enum

### EstadisticasProveedor_rangoInvalido — error

**Given** un admin
**When** `GET /api/admin/weather-providers/history?from=ayer`
**Then** 400 `INVALID_QUERY_PARAMETER`

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/admin` |
| Componentes | el panel de F-017 suma dos bloques (proveedor actual y legacy) con estado, breaker, hit ratio y errores, y la serie de estados |
| API consumida | `GET /api/admin/statistics` y `GET /api/admin/weather-providers/history` con `Authorization: Bearer` |

Textos de estado en español: OK, degradado, caído. Sin nombres de campos crudos (FED-018).

### Pendiente UI

No hay wireframe para este bloque. Se apoya en `admin-stats.html` / `/admin` hasta que frontend-designer lo incorpore.

## Modelo de datos (desnormalizado)

El snapshot del breaker y el ratio son estado de proceso (F-031) salvo que el ADR pida persistirlos: un reinicio los vuelve a cero, y la historia 4 pide ver el estado en el tiempo, así que la serie no puede vivir solo en memoria.

**Pendiente de ADR:** colección (o serie equivalente) de los puntos `{ at, provider, status }`, retención, y si `cacheHitRatio` / `errors` son de proceso o acumulados como `weatherUsageCounters`.

## Dependencias

- **Features:** F-017, F-030, F-031
- **Pendientes arquitectura:** granularidad y persistencia de la serie; mapeo `OK` / `DEGRADED` / `DOWN` a partir de los modos reales del binario; ventana default de `from`/`to`. Vía `architecture-designer`. Actualizar el contrato de estadísticas en arquitectura cuando se cierre.

## Notas técnicas

- Tests de controller con métricas falsas, sin binario y sin breaker real.
- `NOT_APPLICABLE` deja explícito que la cadena actual no tiene breaker. Si un ADR posterior le pone uno, el enum ya tiene los otros tres estados.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-14 + historia 4 | `/admin` |
