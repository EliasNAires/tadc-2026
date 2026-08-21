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
- Caso de uso `AbrirVotacion` → insert `votings`
- Endpoint organizador: `POST /api/activities/{external_id}/rescheduling-options` (alternativa manual)
- Emisión de eventos/notificaciones hacia F-014
- UI: banner “votación abierta” en detalle + link a votar (FED-007)

### No incluye
- Registro de votos (F-013)
- Cierre automático votación (F-013)
- Canal Telegram de alertas (F-018)

### Pendiente UI (wireframe)
- Formulario / control para que el **organizador agregue alternativa manual** mientras la votación está abierta

## Criterios de aceptación

- [ ] Monitor no crea segunda votación OPEN para misma actividad y mismo ciclo
- [ ] Clima favorable → no abre votación
- [ ] Clima desfavorable → crea `voting` con ≥1 opción automática
- [ ] Organizador puede agregar alternativa manual mientras votación abierta *(API + UI pendiente wireframe)*
- [ ] Observaciones append en `weather_observations`
- [ ] Proveedor caído → log + reintento; no corrompe estado
- [ ] Detalle muestra alert de votación abierta con enlace a `/votings/:id`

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
| Componentes | `VotingAlert`, link a `/votings/:externalId`; **pendiente:** UI alternativa manual organizador |
| API consumida | GET votings open; POST rescheduling-options *(cuando exista UI)* |

## Modelo de datos (desnormalizado)

Crea `votings` con `options[]` `{ option_external_id, scheduled_at, label }`; FK `activity_id` interno.

## Dependencias

- **Features:** F-008, F-005, F-011, F-014
- **Pendientes arquitectura:** frecuencia monitor, max alternativas, granularidad slots (§10 Monitoreo / Reprogramación)

## Notas técnicas

- Idempotencia: clave `(activity_id, weather_event_id)` o hash de observación.
- ADR-003: monitor desacoplado lógicamente, mismo JVM (ADR-011).
- Wireframe parcial: `activity-detail.html` (banner); falta bloque organizador.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-08 | F-014 + alert en detalle |
| HU-09 | apertura votación → `voting.html` |
