# Feature: Consultar pronóstico bajo demanda

- **ID:** F-008
- **Entrega:** 1
- **Estado:** Draft
- **Casos de uso:** `ConsultarPronosticoActividad` (HU-07)
- **ADR relacionados:** ADR-005, ADR-001, ADR-020

## Descripción

Exponer clima/pronóstico de una actividad. El caso de uso habla solo con el puerto `WeatherProvider`. En infraestructura hay **un adaptador por proveedor** y un **adaptador compuesto** que encadena 3 proveedores: si uno falla, se usa el siguiente; si fallan los tres → `UNAVAILABLE`. El dominio (`WeatherEvaluator`) solo ve el DTO normalizado.

## Alcance

### Incluye
- `GET /api/activities/{externalId}/weather` — JWT
- Puerto `WeatherProvider` (`getForecast(location, instant)` → lluvia, temp, viento)
- Tres adaptadores HTTP, mismo puerto:
  1. `OpenMeteoWeatherAdapter`
  2. `OpenWeatherMapWeatherAdapter`
  3. `VisualCrossingWeatherAdapter`
- `FailoverWeatherProvider` (Chain of Responsibility): orden configurable; al fallar (timeout, 5xx, body inválido) llama al siguiente; no reintenta el mismo
- `WeatherEvaluator` en dominio (sin HTTP)
- Caché en memoria por geohash 5 + bucket horario, TTL 1 h (ADR-020)
- Stub/`FakeWeatherProvider` para tests sin red
- Opcional: persistir `WeatherObservation` en consulta bajo demanda

### No incluye
- Monitor periódico (F-012) — **reutiliza el mismo** `WeatherProvider` compuesto
- Elección definitiva de geocoder si no hay coords
- Geocodificación producción *(Activity ya trae lat/lng; stub si faltan)*

## Criterios de aceptación

- [ ] Endpoint devuelve pronóstico normalizado para `scheduledAt`
- [ ] Evaluación contra reglas embebidas (`ACCEPTABLE` / `UNFAVORABLE`)
- [ ] Casos de uso y dominio **no** referencian un proveedor concreto
- [ ] Fallo del 1.er adaptador → se consulta el 2.º; fallo del 2.º → el 3.º
- [ ] Fallo de los tres → 200 con `evaluation: UNAVAILABLE` (no tumba otras APIs)
- [ ] Si la fecha `scheduledAt` es lejana (fuera del horizonte de pronóstico de los proveedores, p. ej. mayor a 16 días en el futuro), responde directamente `200` con `evaluation: UNAVAILABLE` sin realizar llamadas a las APIs externas.
- [ ] Tests: cadena con fakes (1 falla / 2 OK; los 3 fallan)
- [ ] Segunda consulta a la misma celda geohash + bucket dentro de 1 h no llama al proveedor (caché)

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/activities/{externalId}/weather` |
| Auth | JWT |
| Capa | domain (`WeatherEvaluator`); infra (`*WeatherAdapter`, `FailoverWeatherProvider`, caché) |
| Puertos | `WeatherProvider` (bean inyectado = failover); `WeatherCache`; `WeatherObservationRepository` |
| Scheduler | no |
| Colección(es) | `activities` (lectura reglas), `weatherObservations` (opcional append) |

El bean `WeatherProvider` que inyectan F-008 y F-012 es el **failover**, no un proveedor suelto.

## Contratos API

### `GET /api/activities/{externalId}/weather`

| | |
|--|--|
| **JWT** | sí |
| **Request** | path `externalId`; sin body; header Bearer |
| **Response 200** | `{ "activityExternalId", "forecastFor", "rainProbability", "temperature", "windSpeed", "evaluation": "ACCEPTABLE" \| "UNFAVORABLE" \| "UNAVAILABLE" }` |
| **Errores** | 401; 404 |

No se expone el nombre del proveedor en el JSON (dominio agnóstico). Log de infra sí puede registrar cuál respondió o cuál falló.

## Casos de uso (Given / When / Then)

### ConsultarPronostico_aceptable — happy

**Given** actividad con lat/lng y reglas; el primer `WeatherProvider` responde
**When** `GET /api/activities/{externalId}/weather` con JWT
**Then** 200 camelCase; `evaluation` `ACCEPTABLE` o `UNFAVORABLE` según umbrales; **sin** nombre de proveedor

### ConsultarPronostico_failover — happy

**Given** el primer proveedor falla y el segundo responde
**When** GET weather
**Then** 200 con DTO normalizado del segundo; dominio no conoce el vendor

### ConsultarPronostico_unavailable — happy

**Given** fallan los tres proveedores
**When** GET weather
**Then** 200 `evaluation` `UNAVAILABLE`

### ConsultarPronostico_fechaLejana — happy

**Given** actividad con `scheduledAt` mayor a 16 días en el futuro
**When** `GET /api/activities/{externalId}/weather`
**Then** 200 `evaluation` `UNAVAILABLE` sin realizar peticiones HTTP externas

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/:externalId` — sección pronóstico |
| Componentes | `WeatherPanel`, badges aceptable/desfavorable, estado no disponible |
| API consumida | `GET /api/activities/{externalId}/weather` |

### Pendiente UI (wireframe)
- Badges de veredicto (aceptable / desfavorable)
- Mock / UI de `UNAVAILABLE` cuando fallan los tres proveedores

## Modelo de datos (desnormalizado)

Lee reglas de `activities`; bitácora opcional en `weatherObservations`.

## Dependencias

- **Features:** F-005, F-003
- **Pendientes arquitectura:** geocodificación si falta lat/lng (§10). Caché y TTL: **ADR-020** (cerrado).

## Notas técnicas

- Caché: geohash precisión 5, TTL 1 h (ADR-020).
- Orden default: Open-Meteo → OpenWeatherMap → Visual Crossing. Keys por env.
- Wireframe: `activity-detail.html`.
- Degradación graceful §8: app usable si el clima no responde.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-07 | `activity-detail.html` |
