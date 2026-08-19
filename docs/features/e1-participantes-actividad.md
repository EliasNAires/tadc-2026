# Feature: Sumarse y bajarse de actividad

- **ID:** F-007
- **Entrega:** 1
- **Estado:** lista
- **Casos de uso:** `SumarseAActividad`, `BajarseDeActividad` (HU-06)
- **ADR relacionados:** ADR-009, ADR-013, ADR-014

## Descripción

Gestionar inscripción en `activities.participants[]` con validación de capacidad y link de invitación. Preview público del join; acción de sumarse requiere JWT.

## Alcance

### Incluye
- `GET /api/activities/{external_id}/join` — preview público (título, fecha, cupos)
- `POST /api/activities/{external_id}/participants` — JWT; agrega `{ user_id, joined_at }` embebido
- `DELETE /api/activities/{external_id}/participants/me` — JWT; remueve participante
- Validación: no superar `max_participants`, no duplicar usuario
- Concurrencia: rechazar join si cupo lleno (409)

### No incluye
- Notificación al organizador al join *(E2 — F-015)*
- Plazo límite para sumarse *(pendiente §10)*

## Criterios de aceptación

- [ ] Join autenticado incrementa `participants[]` y respeta `max_participants`
- [ ] Segundo join del mismo usuario → 409
- [ ] Delete remueve al usuario del array
- [ ] GET join sin JWT devuelve datos mínimos para landing
- [ ] Actividad inexistente → 404
- [ ] Índice `participants.user_id` actualizado en repositorio (F-003)

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET .../join` *(público)*, `POST .../participants`, `DELETE .../participants/me` |
| Auth | JWT en POST/DELETE |
| Capa | application (JoinActivity, LeaveActivity), domain (capacidad) |
| Puertos | `ActivityRepository`, `UserRepository` |
| Scheduler | no |
| Colección(es) | `activities.participants[]` |

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/:externalId/join`, botones en `/activities/:externalId` |
| Componentes | `JoinLanding`, `JoinButton`, `LeaveButton` |
| API consumida | GET join, POST/DELETE participants |

## Modelo de datos (desnormalizado)

Actualización atómica del array embebido `participants[]` con `user_id` (interno) resuelto desde JWT `sub`.

## Dependencias

- **Features:** F-002, F-005, F-003
- **Pendientes arquitectura:** plazo sumarse/bajarse (§10 Actividades)

## Notas técnicas

- Wireframes: `activity-join.html`, `activity-detail.html` (FED-006).
- Tests concurrencia: N joins paralelos con cupo limitado.
- Link invitación usa `external_id` de actividad (UUID).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-06 | `activity-join.html`, `activity-detail.html` |
