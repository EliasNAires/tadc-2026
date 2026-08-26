# Feature: Monitor climático y apertura de votación

- **ID:** F-012
- **Entrega:** 2
- **Estado:** Done
- **Casos de uso:** `NotificarClimaDesfavorable`, `AbrirVotacion`, `AgregarAlternativaManual` (HU-08–09)
- **ADR relacionados:** ADR-003, ADR-004, ADR-011, ADR-019, ADR-020, ADR-032

## Descripción

Worker `@Scheduled` cada 10 min (ADR-020). Solo considera actividades `CONFIRMADA`/`REPROGRAMADA` dentro de la ventana `scheduledAt − warningAnticipation` (ADR-032). Si el clima es desfavorable, abre `votings` con alternativas automáticas **y** la opción `KEEP` (mantener fecha original, ADR-019). `closesAt` y `requiredQuorum` se copian de la actividad.

## Alcance

### Incluye
- Componente `WeatherMonitorJob` cada **10 minutos** (ADR-020)
- Filtro de candidatas: estado `CONFIRMADA` o `REPROGRAMADA` y `now ≥ scheduledAt − warningAnticipation` (ADR-032)
- Agrupación de consultas por geohash 5 + bucket horario; **mismo** `WeatherProvider` failover de F-008
- Generador de alternativas automáticas según `ReschedulingPolicy` + opción `KEEP` (`proposedAt` = `scheduledAt`, ADR-019)
- Caso de uso `AbrirVotacion` → insert `votings` con `closesAt` y `requiredQuorum` copiados de la actividad
- Endpoint organizador: `POST /api/activities/{externalId}/rescheduling-options` (alternativa manual)
- Emisión de eventos/notificaciones hacia F-014
- UI: banner “votación abierta” en detalle + link a votar (FED-007)

### No incluye
- Registro de votos (F-013)
- Cierre automático votación (F-013)
- Canal Telegram de alertas (F-018)
- Definición de cantidad máxima / granularidad de slots automáticos *(§10 pendiente)*

### Pendiente UI (wireframe)
- Formulario / control para que el **organizador agregue alternativa manual** mientras la votación está abierta

## Criterios de aceptación

- [x] Fuera de `warningAnticipation` el monitor no consulta clima ni abre votación para esa actividad (ADR-032)
- [x] Monitor no crea segunda votación OPEN para misma actividad y mismo ciclo
- [x] Clima favorable → no abre votación
- [x] Clima desfavorable → crea `voting` con ≥1 opción `AUTOMATIC` **y** una `KEEP`
- [x] `closesAt` = `scheduledAt − votingClosesHoursBefore`; `requiredQuorum` entero copiado de la actividad
- [x] Organizador puede agregar alternativa manual mientras votación abierta *(API + UI pendiente wireframe)*
- [x] Observaciones append en `weatherObservations`
- [x] Proveedor caído: failover F-008; si fallan los tres, no abre votación ni corrompe estado (log + reintento en el próximo ciclo)
- [ ] Detalle muestra alert de votación abierta con enlace a `/votings/:id`

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `POST /api/activities/{externalId}/rescheduling-options`, `GET /api/votings/open?activity=...` |
| Auth | JWT; alternativas manuales solo organizador |
| Capa | scheduler (Monitor), application, domain (AlternativesGenerator) |
| Puertos | `WeatherProvider` (failover F-008), `ActivityRepository`, `VotingRepository`, `NotificationPort` |
| Scheduler | **sí** — `WeatherMonitorJob` |
| Colección(es) | `activities`, `votings`, `weatherObservations` |

## Contratos API

Workers `@Scheduled` **no** usan JWT.

### `POST /api/activities/{externalId}/rescheduling-options`

| | |
|--|--|
| **JWT** | sí — solo organizador (`sub` = organizador) |
| **Request** | body `{ "proposedAt": "2026-08-30T09:00:00Z" }`; path `externalId`; JWT organizador |
| **Response 201** | `{ "votingExternalId", "option": { "externalId", "proposedAt", "source": "MANUAL" } }` |
| **Errores** | 401; 403 no organizador; 404; 409 votación no OPEN o opción fuera de política *(rangos: ReschedulingPolicy)* |

### `GET /api/votings/open`

| | |
|--|--|
| **JWT** | sí |
| **Request** | query `activity` = `externalId` de la actividad (requerido); header Bearer |
| **Response 200** | `{ "externalId", "activityExternalId", "status": "OPEN", "openedAt", "closesAt", "requiredQuorum", "options": [ { "externalId", "proposedAt", "source" } ] }` |
| **Errores** | 401; 404 `ACTIVITY_NOT_FOUND` o `OPEN_VOTING_NOT_FOUND` |

`requiredQuorum` es entero absoluto; `closesAt` = `scheduledAt` − `votingClosesHoursBefore` (ADR-019). `options[].source` incluye `KEEP`.

## Casos de uso (Given / When / Then)

### MonitorAbreVotacion — happy

**Given** actividad `CONFIRMADA` dentro de `warningAnticipation`; pronóstico desfavorable; no hay votación OPEN
**When** corre `WeatherMonitorJob` (tick 10 min)
**Then** se inserta `votings` con `KEEP` + automáticas; `closesAt` = `scheduledAt − votingClosesHoursBefore`; `requiredQuorum` copiado; no duplica si re-ejecuta

### MonitorFueraDeVentana — skip

**Given** actividad `CONFIRMADA` con `now < scheduledAt − warningAnticipation`
**When** corre `WeatherMonitorJob`
**Then** no consulta clima ni abre votación para esa actividad (ADR-032)

### AgregarOpcionManual — happy

**Given** JWT del organizador y votación OPEN
**When** `POST /api/activities/{externalId}/rescheduling-options` con `proposedAt`
**Then** 201; opción `source` `MANUAL`

### AgregarOpcionManual_noOrganizador — error

**Given** JWT de un participante no organizador
**When** POST rescheduling-options
**Then** 403

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/:externalId` — banner votación abierta |
| Componentes | `VotingAlert`, link a `/votings/:externalId`; **pendiente:** UI alternativa manual organizador |
| API consumida | `GET /api/votings/open?activity=...`, `POST /api/activities/{externalId}/rescheduling-options` *(cuando exista UI)* |

## Modelo de datos (desnormalizado)

Crea `votings` con `options[]` `{ externalId, proposedAt, source }` (`AUTOMATIC` | `KEEP`; luego `MANUAL`).

## Dependencias

- **Features:** F-008, F-005, F-011, F-014
- **Pendientes arquitectura:** cantidad / granularidad de alternativas automáticas (§10).

## Notas técnicas

- Idempotencia: clave `(activityId, weatherEventId)` o hash de observación.
- ADR-003: monitor desacoplado lógicamente, mismo JVM (ADR-011).
- Wireframe parcial: `activity-detail.html` (banner); falta bloque organizador.
- **§10 defaults E2 (implementación):** máx. 3 slots `AUTOMATIC`, granularidad horaria dentro de `[allowedFrom, allowedTo]`, acotados por `maxDaysAfter` (ver `AlternativesGenerator`).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-08 | F-014 + alert en detalle |
| HU-09 | apertura votación → `voting.html` |
