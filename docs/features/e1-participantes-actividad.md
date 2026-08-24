# Feature: Sumarse y bajarse de actividad

- **ID:** F-007
- **Entrega:** 1
- **Estado:** Draft
- **Casos de uso:** `SumarseAActividad`, `BajarseDeActividad` (HU-06)
- **ADR relacionados:** ADR-009, ADR-013, ADR-014, ADR-024

## Descripción

Gestionar inscripción en `activities.participants[]` con validación de capacidad y link de invitación. Preview público del join; acción de sumarse requiere JWT.

## Alcance

### Incluye
- `GET /api/activities/{externalId}/join` — preview público (título, fecha, cupos)
- `POST /api/activities/{externalId}/participants` — JWT; agrega `{ userId, joinedAt }` embebido
- `DELETE /api/activities/{externalId}/participants/me` — JWT; remueve participante
- Validación: no superar `maxParticipants`, no duplicar usuario
- Concurrencia: rechazar join si cupo lleno (409)
- Transición automática de estado: si el nuevo participante hace que `participantsCount >= minParticipants`, el estado de la actividad pasa automáticamente a `CONFIRMADA` (ADR-024). Si la baja de un participante hace que `participantsCount < minParticipants`, el estado de la actividad regresa automáticamente a `PROPUESTA` (ADR-024).

### No incluye
- Notificación al organizador al join *(E2 — F-014)*
- Plazo límite para sumarse *(pendiente §10)*

## Criterios de aceptación

- [ ] Join autenticado incrementa `participants[]` y respeta `maxParticipants`
- [ ] Al alcanzar `minParticipants` de la actividad, el estado cambia a `CONFIRMADA` (ADR-024)
- [ ] Segundo join del mismo usuario → 409
- [ ] Delete remueve al usuario del array
- [ ] Al descender de `minParticipants` tras un leave, el estado cambia a `PROPUESTA` (ADR-024)
- [ ] GET join sin JWT devuelve datos mínimos para landing
- [ ] Actividad inexistente → 404
- [ ] Índice `participants.userId` actualizado en repositorio (F-003)

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/activities/{externalId}/join` *(público)*, `POST /api/activities/{externalId}/participants`, `DELETE /api/activities/{externalId}/participants/me` |
| Auth | JWT en POST/DELETE |
| Capa | application (JoinActivity, LeaveActivity), domain (capacidad) |
| Puertos | `ActivityRepository`, `UserRepository` |
| Scheduler | no |
| Colección(es) | `activities.participants[]` |

## Contratos API

### `GET /api/activities/{externalId}/join`

| | |
|--|--|
| **JWT** | no (público) |
| **Request** | path `externalId` |
| **Response 200** | `{ "externalId", "title", "scheduledAt", "locationName", "status", "participantsCount", "maxParticipants" }` |
| **Errores** | 404 |

### `POST /api/activities/{externalId}/participants`

| | |
|--|--|
| **JWT** | sí — `userId` desde `sub` |
| **Request** | path `externalId`; body vacío |
| **Response 201** | `{ "activityExternalId", "participantsCount", "joinedAt" }` |
| **Errores** | 401; 404; 409 duplicado o cupo lleno |

### `DELETE /api/activities/{externalId}/participants/me`

| | |
|--|--|
| **JWT** | sí — baja al usuario del token |
| **Request** | path `externalId`; sin body |
| **Response 204** | sin body |
| **Errores** | 401; 404 actividad o no inscripto |

## Casos de uso (Given / When / Then)

### PreviewJoin_publico — happy

**Given** una actividad existente
**When** `GET /api/activities/{externalId}/join` sin JWT
**Then** 200 con título, fecha, cupos; sin datos internos

### SumarseAActividad — happy

**Given** JWT de un usuario no inscripto y cupo disponible
**When** `POST /api/activities/{externalId}/participants`
**Then** 201; `participantsCount` incrementado; elemento en `participants[]` con `userId` y `joinedAt`

### SumarseAActividad_alcanzaMinimo — happy

**Given** actividad en estado `PROPUESTA` con `minParticipants: 2` y `participantsCount: 1`
**When** `POST /api/activities/{externalId}/participants` con JWT de otro usuario
**Then** 201; `participantsCount` pasa a 2; la actividad cambia su estado a `CONFIRMADA` (ADR-024)

### SumarseAActividad_cupoLleno — error

**Given** `participantsCount` = `maxParticipants`
**When** `POST .../participants`
**Then** 409

### BajarseDeActividad — happy

**Given** el usuario del JWT está inscripto
**When** `DELETE /api/activities/{externalId}/participants/me`
**Then** 204; el usuario ya no figura en `participants[]`

### BajarseDeActividad_caeBajoMinimo — happy

**Given** actividad en estado `CONFIRMADA` con `minParticipants: 3` y `participantsCount: 3`
**When** `DELETE /api/activities/{externalId}/participants/me` por uno de los participantes (no el organizador)
**Then** 204; `participantsCount` pasa a 2; la actividad cambia su estado a `PROPUESTA` (ADR-024)

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/:externalId/join`, botones en `/activities/:externalId` |
| Componentes | `JoinLanding`, `JoinButton`, `LeaveButton` |
| API consumida | `GET /api/activities/{externalId}/join`, `POST /api/activities/{externalId}/participants`, `DELETE /api/activities/{externalId}/participants/me` |

## Modelo de datos (desnormalizado)

Actualización atómica del array embebido `participants[]` con `userId` (interno) resuelto desde JWT `sub`.

## Dependencias

- **Features:** F-002, F-005, F-003
- **Pendientes arquitectura:** plazo sumarse/bajarse (§10 Actividades)

## Notas técnicas

- Wireframes: `activity-join.html`, `activity-detail.html` (FED-006).
- Tests concurrencia: N joins paralelos con cupo limitado.
- Link invitación usa `externalId` de actividad (UUID).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-06 | `activity-join.html`, `activity-detail.html` |
