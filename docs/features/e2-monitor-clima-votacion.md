# Feature: Monitor climático y apertura de votación

- **ID:** F-012
- **Entrega:** 2
- **Estado:** lista
- **Casos de uso:** `NotificarClimaDesfavorable`, `AbrirVotacion`, `AgregarAlternativaManual` (HU-08–09)
- **ADR relacionados:** ADR-003, ADR-004, ADR-011

## Descripción

Worker `@Scheduled` (Monitor) reevalúa actividades activas según reglas y anticipación, persiste `WeatherObservation`, detecta clima desfavorable, genera alternativas de reprogramación y abre documento `votings` con `options[]` embebidas. Idempotente: no duplicar votación por mismo evento.

## Alcance

### Incluye
- Componente `WeatherMonitorJob` con cron configurable
- Agrupación de consultas clima por clave de caché *(según §10 cuando se cierre)*
- Generador de alternativas automáticas según `ReschedulingPolicy` embebida
- `POST` interno / caso de uso `AbrirVotacion` → insert `votings`
- Endpoint organizador: `POST /api/activities/{external_id}/rescheduling-options` (alternativa manual)
- Marca actividad / crea evento para notificador (F-015)

### No incluye
- Registro de votos (F-014)
- Cierre automático votación (F-014)
- Canal Telegram de alertas (F-018)

## Criterios de aceptación

- [ ] Monitor no crea segunda votación OPEN para misma actividad y mismo ciclo
- [ ] Clima favorable → no abre votación
- [ ] Clima desfavorable → crea `voting` con ≥1 opción automática
- [ ] Organizador puede agregar alternativa manual mientras votación abierta
- [ ] Observaciones append en `weather_observations`
- [ ] Proveedor caído → log + reintento; no corrompe estado

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `POST .../rescheduling-options`, `GET /api/votings/open?activity=...` |
| Auth | JWT; alternativas manuales solo organizador |
| Capa | scheduler (Monitor), application, domain (AlternativesGenerator) |
| Puertos | `WeatherProvider`, `ActivityRepository`, `VotingRepository`, `NotificationPort` |
| Scheduler | **sí** — `WeatherMonitorJob` |
| Colección(es) | `activities`, `votings`, `weather_observations` |

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/:externalId` — banner votación abierta |
| Componentes | `VotingAlert`, link a `/votings/:externalId` |
| API consumida | GET votings open |

## Modelo de datos (desnormalizado)

Crea `votings` con `options[]` `{ option_external_id, scheduled_at, label }`; FK `activity_id` interno.

## Dependencias

- **Features:** F-008, F-005, F-011
- **Pendientes arquitectura:** frecuencia monitor, max alternativas, granularidad slots (§10 Monitoreo / Reprogramación)

## Notas técnicas

- Idempotencia: clave `(activity_id, weather_event_id)` o hash de observación.
- ADR-003: monitor desacoplado lógicamente, mismo JVM (ADR-011).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-08 | notificación pendiente F-015; alert en detalle |
| HU-09 | apertura votación → enlace `voting.html` |
