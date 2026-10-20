# Feature: Adaptador del proveedor legacy y ruteo por usuario

- **ID:** F-030
- **Entrega:** 4
- **Estado:** Draft
- **Casos de uso:** `ConsultarPronosticoActividad` (HU-07) cuando el usuario eligió legacy; monitoreo (HU-08) **bloqueado** por el pendiente de abajo
- **ADR relacionados:** ADR-001, ADR-005, ADR-006, ADR-020, ADR-029, ADR-034. Quién define el proveedor del monitor es **pendiente de ADR**.

## Descripción

Un adaptador nuevo implementa `WeatherProvider` hablando `POST /rpc` con el binario (F-028). Traduce la respuesta al `Forecast` de dominio y no deja salir campos del vendor.

La consulta bajo demanda usa la preferencia de quien llama (F-029): la SPA en `GET /api/activities/{externalId}/weather` y Telegram en `/clima` (ADR-006, el mismo caso de uso). `CURRENT` sigue por `FailoverWeatherProvider` + caché de F-008. `LEGACY` usa este adaptador.

El monitor (F-012) no tiene un usuario llamador. La historia 2 pide que el monitoreo de "mis actividades" use el proveedor elegido, y no dice qué pasa si el organizador y los participantes eligieron distinto. Hasta ese ADR el job no cambia de proveedor.

## Alcance

### Incluye
- `LegacyWeatherAdapter`: `POST /rpc`, método `weather.forecast`, header `Authorization: Bearer` con el token de entorno.
- Mapeo al `Forecast` con los campos que el dominio ya evalúa.
- `WeatherSource.LEGACY`.
- `WeatherService.getForecast` recibe al usuario autenticado y elige el proveedor según `weatherProvider`.
- Telegram `/clima` y el callback `clima:` pasan el usuario vinculado; no hay comando nuevo.
- Stub del legacy para tests, sin levantar el binario.
- Ajuste de la fórmula de `weatherObservationsCached`: una observación `LEGACY` no cuenta como hit de caché (hoy ADR-046 resta solo los tres proveedores).

### No incluye
- Timeouts, reintentos, circuit breaker, rate limit, validación de rangos y fallback (F-031). Esta feature trata HTTP de error, body ilegible y `status` distinto de `OK` como fallo del proveedor (`WeatherProviderException`).
- Cambiar el JSON de `GET .../weather` (sigue sin nombre de proveedor, F-008).
- Cambiar el monitor hasta el ADR. Sigue inyectando el `WeatherProvider` de F-008.
- Geocodificar: la actividad ya tiene lat/lng (ADR-034).

## Criterios de aceptación

- [ ] Usuario con `LEGACY`: el caso de uso llama al adaptador legacy y no a Open-Meteo / OpenWeatherMap / Visual Crossing.
- [ ] Usuario con `CURRENT`: el camino es el de F-008, incluida la caché geohash 5 / TTL 1 h (ADR-020).
- [ ] El `Forecast` lleva `rainProbability` = `precipitation_probability_pct`, `temperature` = `temperature_c`, `windSpeed` = `wind_kph`, `source` = `LEGACY`. Esas escalas coinciden con Open-Meteo (probabilidad 0–100, °C, km/h).
- [ ] `condition`, `feels_like_c`, `humidity_pct`, `precipitation_mm` y `wind_direction` no salen del adaptador hacia dominio ni hacia el JSON público (ADR-005).
- [ ] `timestamp` del request es RFC 3339 en UTC (el binario lo exige así).
- [ ] `status` distinto de `OK`, HTTP de error o body que no trae los tres números → `WeatherProviderException`. El endpoint de PlanCast sigue respondiendo 200 `evaluation: UNAVAILABLE` (F-008).
- [ ] La observación persistida usa `source: LEGACY`. `weatherByProvider` del admin incluye la clave `LEGACY`. `weatherObservationsCached` resta también `LEGACY`.
- [ ] Tests del adaptador y del ruteo usan un stub HTTP. Ningún test abre el binario.
- [ ] El monitor, con esta feature sola, sigue consultando el proveedor de F-008.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | Reutiliza `GET /api/activities/{externalId}/weather`. Sin ruta nueva. |
| Auth | JWT, igual que F-008. Telegram usa el usuario vinculado. |
| Capa | infraestructura (`LegacyWeatherAdapter`); aplicación (`WeatherService` elige proveedor) |
| Puertos | `WeatherProvider`. El bean único de hoy se parte: la cadena actual sigue existiendo; el caso de uso elige según el usuario. |
| Scheduler | no (el monitor queda como está) |
| Colección(es) | `users` (lectura de `weatherProvider`); `weatherObservations.source`; `weatherUsageCounters.bySource.LEGACY` |

Base URL del binario y token por entorno, por ejemplo `PLANCAST_LEGACY_WEATHER_BASE_URL` y `PLANCAST_LEGACY_WEATHER_TOKEN`. Sin token o sin base URL, una preferencia `LEGACY` falla como proveedor caído y la API responde `UNAVAILABLE`. No se commitea el token (F-028).

## Contratos API

Reutiliza el contrato de F-008. El body de 200 no cambia.

### `GET /api/activities/{externalId}/weather`

| | |
|--|--|
| **JWT** | sí |
| **Request** | path `externalId`; sin body |
| **Response 200** | `{ "activityExternalId", "forecastFor", "rainProbability", "temperature", "windSpeed", "evaluation": "ACCEPTABLE" \| "UNFAVORABLE" \| "UNAVAILABLE" }` |
| **Errores** | 401 `AUTHENTICATION_REQUIRED`; 404 `ACTIVITY_NOT_FOUND` |

### `POST /rpc` (binario, no es API pública de PlanCast)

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

Response documentada como exitosa: `status` `OK` y `result` con `temperature_c`, `precipitation_probability_pct`, `wind_kph`. El `id` vuelve igual. El header es `Authorization: Bearer <token>`.

Los códigos `UNAUTHENTICATED`, `INVALID_REQUEST`, `INVALID_PARAMS` y `METHOD_NOT_FOUND` son indicios del binario (F-028). El adaptador los trata como fallo. El body exacto se completa cuando F-028 los reproduzca; no se inventa un parser para un JSON que todavía no se vio.

## Casos de uso (Given / When / Then)

### ConsultarPronostico_legacy — happy

**Given** actividad con lat/lng y `scheduledAt` dentro del horizonte; el usuario del JWT tiene `weatherProvider = LEGACY`; el stub responde `status: OK` con los tres números
**When** `GET /api/activities/{externalId}/weather`
**Then** 200; `evaluation` según `WeatherEvaluator`; la observación queda con `source` `LEGACY`; el stub de Open-Meteo no recibió llamadas

### ConsultarPronostico_actual — happy

**Given** el usuario tiene `weatherProvider = CURRENT` y el primer proveedor de F-008 responde
**When** `GET /api/activities/{externalId}/weather`
**Then** 200 con el mismo contrato de F-008; el stub legacy no recibió llamadas

### ConsultarPronostico_legacyCaido — happy

**Given** `weatherProvider = LEGACY` y el stub responde HTTP 500
**When** `GET /api/activities/{externalId}/weather`
**Then** 200 `evaluation: UNAVAILABLE` (el fallback que puede evitar este resultado es F-031, todavía no aplicado)

### ConsultarPronostico_telegram — happy

**Given** un chat de Telegram vinculado a un usuario `LEGACY` y el stub legacy en `OK`
**When** `/clima {externalId}`
**Then** el texto usa las mismas etiquetas de F-018 (`Acorde` / `No acorde` / `Sin datos disponibles`) y el stub legacy fue el único consultado

### ConsultarPronostico_statusNoOk — error del vendor

**Given** el stub responde HTTP 200 con `status` distinto de `OK`
**When** `GET .../weather` de un usuario `LEGACY`
**Then** 200 `evaluation: UNAVAILABLE`; no se persiste un `Forecast` con números ausentes

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/:externalId` — el panel de pronóstico no cambia de contrato |
| Componentes | `ActivityWeatherCard` (existente) |
| API consumida | `GET /api/activities/{externalId}/weather` |

El toggle que define la preferencia es F-029.

## Modelo de datos (desnormalizado)

- Lee `users.weatherProvider`.
- Append en `weatherObservations` con `source = LEGACY`.
- Incrementa `weatherUsageCounters.bySource.LEGACY` (F-021).

La fórmula admin pasa a: `weatherObservationsCached = total − (OPEN_METEO + OPENWEATHERMAP + VISUALCROSSING + LEGACY)`. Hay que reflejarla en ADR-046 y en `data_model.md` vía `architecture-designer`.

## Dependencias

- **Features:** F-008, F-018, F-021, F-028 (binario alcanzable y token), F-029
- **Pendientes arquitectura:**
  - De quién es la preferencia que usa `WeatherMonitorJob` (organizador, algún participante, mayoría, u otra regla). Con organizador y participantes en desacuerdo la historia 2 no alcanza para implementar. Hasta el ADR, el monitor no se toca.
  - Actualizar el enum `source` y la fórmula de caché de ADR-046 en `data_model.md`.

## Notas técnicas

- La caché de ADR-020 está delante del failover y no distingue proveedor. Una entrada compartida mezclaría el pronóstico legacy con el de la cadena actual para la misma celda. El camino `LEGACY` no lee ni escribe esa caché. La caché propia del legacy es F-031.
- El `id` del envelope lo genera el adaptador. Correlacionar request y response (y rechazar un `id` que no coincide) es validación de F-031.
- Tests: `LegacyWeatherAdapterTest` con `RestClient` contra un server embebido o un fake, más un caso en `ActivityFeaturesControllerTest` y uno en `TelegramFeaturesControllerTest` que fijan la preferencia del usuario.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-07 + historia 2 (consulta) | `activity-detail.html`, `/clima` |
| HU-08 + historia 2 (monitor) | bloqueado por ADR |
