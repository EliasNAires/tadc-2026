# Feature: Mis actividades

- **ID:** F-015
- **Entrega:** 2
- **Estado:** Done
- **Casos de uso:** `ObtenerMisActividades` (HU-12)
- **ADR relacionados:** ADR-013

## Descripción

Listar actividades donde el usuario participa u organiza. Backend usa índice `participants.userId` y filtro `organizerId`. UI: **listado** ordenado por fecha con cards, filtros de rol y estado, y señal de votación abierta (FED-027; antes calendario FED-017).

## Alcance

### Incluye
- `GET /api/users/me/activities` — JWT
- Query params: `filter=organizer|participant|all` *(capacidad contextual, no relacionado con `admin`)*
- Incluir actividades con votación abierta (link a votación)
- Pantalla React `/me/activities` — listado con `ActivityCard`; filtros rol (Todas / Organizo / Participo) y estado (Activas por defecto); cada ítem muestra rol, estado y link a detalle/votación si hay votación abierta

### No incluye
- Edición de actividad
- Historial completo de estados
- Tabs de secciones Organizo / Participo (reemplazadas por filtro + meta en el chip)

## Criterios de aceptación

- [x] Retorna actividades donde JWT `sub` es organizador
- [x] Retorna actividades donde usuario está en `participants[]`
- [x] Sin duplicados si organizador también participa
- [x] Performance: usa índice multikey en MongoDB (F-011) *(E1: índice invertido en memoria `byParticipantUserId`)*
- [x] UI muestra rol (Organizo/Participo), estado y enlace a votación si aplica

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/users/me/activities` |
| Auth | JWT |
| Capa | application (`GetMyActivitiesQuery` / `ActivityService.getMyActivities`) |
| Puertos | `ActivityRepository`, `VotingRepository` |
| Scheduler | no |
| Colección(es) | `activities` |

## Contratos API

### `GET /api/users/me/activities`

| | |
|--|--|
| **JWT** | sí — `me` = `sub` |
| **Request** | query `filter` = `all` (default) \| `organizer` \| `participant`; header Bearer |
| **Response 200** | `{ "items": [ { "externalId", "title", "scheduledAt", "locationName", "status", "role": "ORGANIZER" \| "PARTICIPANT", "openVotingExternalId": null } ] }` — sin duplicar si organiza y participa (`role`: `ORGANIZER`) |
| **Errores** | 401 |

## Casos de uso (Given / When / Then)

### ObtenerMisActividades — happy

**Given** JWT; el usuario organiza A y participa en B (y en A también)
**When** `GET /api/users/me/activities?filter=all`
**Then** 200; A y B sin duplicar A; en A `role` `ORGANIZER`

### ObtenerMisActividades_sinJwt — error

**Given** sin Bearer
**When** GET me/activities
**Then** 401

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/me/activities` |
| Componentes | `MyActivitiesPage` (listado), `ActivityCard`, filtros rol + estado, paginación (FED-029) |
| API consumida | `GET /api/users/me/activities?filter=...` |

## Modelo de datos (desnormalizado)

Consulta por `organizerId` + índice `participants.userId`.

## Dependencias

- **Features:** F-007, F-011, F-009, F-013 (votaciones abiertas)
- **Pendientes arquitectura:** —

## Notas técnicas

- Wireframe: `my-activities.html` (FED-027, paginación FED-029; auth/navbar FED-013). La API de F-015 hoy devuelve el listado completo; la paginación del mock es el contrato de UI a implementar.
- Implementado en backend E1 con repo memoria (`findActivitiesByOrganizerId` / `findActivitiesByParticipantUserId`) + `VotingRepository.findOpenByActivityId` para `openVotingExternalId`.
- UI: link a `/votings/{openVotingExternalId}` cuando hay votación abierta (pantalla F-013).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-12 | `my-activities.html` |
