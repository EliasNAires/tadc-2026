# Feature: Editar actividad creada

- **ID:** F-020
- **Entrega:** 3
- **Estado:** Ready
- **Casos de uso:** `EditarActividad` (devolución del profesor; no está en el PDF)
- **ADR relacionados:** ADR-021, ADR-031, ADR-034, ADR-035, ADR-036, ADR-038, ADR-041

## Descripción

El organizador de una actividad, o un usuario con `role: ADMIN` resuelto desde base, puede modificar los datos con los que se creó. Un solo `PUT /api/activities/{externalId}` con el mismo cuerpo que el alta. El PDF no tiene esta historia: entra porque el profesor marcó que un admin no puede editar una actividad creada.

## Alcance

### Incluye
- `PUT /api/activities/{externalId}` con JWT
- Autorización: `organizerId` de la actividad igual al `sub`, o `User.role == ADMIN` leído del repositorio en el request (ADR-041). El claim `role` del token no autoriza
- Mismas validaciones que el alta (F-005): título, `activityType` (`AIRE_LIBRE` | `TECHADA` | `MIXTA`), `locationName` + lat/lng, `scheduledAt` futuro, min/max, `requiredQuorum` dentro de [min, max], plazos &gt; 0, reglas de clima y política de reprogramación
- Reglas de dominio que el alta no ve porque la actividad ya existe:
  - `maxParticipants` no puede quedar por debajo de `participantsCount`
  - si el `scheduledAt` nuevo pisa otra actividad activa del organizador o de alguien que ya está en `participants[]` → `403 SCHEDULE_CONFLICT` (la misma regla que join, F-007)
  - si hay una votación de reprogramación abierta → `409 VOTING_IN_PROGRESS` y no se persiste ningún campo. La fecha, las reglas de clima, la política y el quórum son lo que esa votación está decidiendo
- Respuesta 200 con el mismo shape que `GET /api/activities/{externalId}`
- UI: en el detalle, organizador o admin abren el formulario de alta precargado y guardan

### No incluye
- Cambiar `organizerId`, `participants[]`, `status` ni `externalId`
- Los `PUT` parciales `weather-rules` y `rescheduling-policy` de la especificación propia
- Editar una actividad `CANCELADA` o `FINALIZADA`
- Que un participante común edite

## Criterios de aceptación

- [ ] Organizador autenticado actualiza la actividad → 200 y el documento queda con los campos nuevos
- [ ] Usuario con `role: ADMIN` en base actualiza una actividad de otro organizador → 200
- [ ] JWT con claim `role: ADMIN` y usuario `USER` en base → 403 `ORGANIZER_REQUIRED` si no es el organizador (ADR-041)
- [ ] Usuario autenticado que no es organizador ni `ADMIN` → 403 `ORGANIZER_REQUIRED`
- [ ] Sin JWT → 401 `AUTHENTICATION_REQUIRED`
- [ ] `externalId` inexistente → 404 `ACTIVITY_NOT_FOUND`
- [ ] Estado `CANCELADA` o `FINALIZADA` → 409 `ACTIVITY_NOT_EDITABLE`
- [ ] Body inválido (`maxParticipants` &lt; `minParticipants`, sin lat/lng, `activityType` fuera de catálogo, `requiredQuorum` fuera de rango, `scheduledAt` pasado, `maxParticipants` &lt; `participantsCount`) → 400 `VALIDATION_ERROR`
- [ ] `scheduledAt` que pisa otra actividad activa del organizador o de un participante ya anotado → 403 `SCHEDULE_CONFLICT`
- [ ] Hay una votación de reprogramación abierta → 409 `VOTING_IN_PROGRESS` y la actividad queda igual
- [ ] `organizerId`, `status` y `participantsCount` no cambian por este PUT
- [ ] OpenAPI documenta el endpoint, el body y los errores

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `PUT /api/activities/{externalId}` |
| Auth | JWT obligatorio. Organizador de esa actividad, o `role: ADMIN` desde el repositorio (ADR-038, ADR-041) |
| Capa | api (controller + request, reutiliza el body de alta), application (`ActivityService`), domain (`Activity`) |
| Puertos | `ActivityRepository`, `UserRepository`, `VotingRepository` (`findOpenByActivityId`) |
| Scheduler | no |
| Colección(es) | `activities` — campos de datos del alta y `updatedAt`. No reescribe `participants[]`, `organizerId`, `status` ni `externalId` |

## Contratos API

Header autenticado: `Authorization: Bearer <JWT>`.

### `PUT /api/activities/{externalId}`

| | |
|--|--|
| **JWT** | sí — organizador de la actividad, o usuario con `role: ADMIN` en base |
| **Request** | path `externalId`; body igual al de `POST /api/activities` (F-005). `organizerId` no se envía |
| **Response 200** | mismo shape que `GET /api/activities/{externalId}` |
| **Errores** | 401 `AUTHENTICATION_REQUIRED`; 403 `ORGANIZER_REQUIRED`; 403 `SCHEDULE_CONFLICT`; 404 `ACTIVITY_NOT_FOUND`; 409 `ACTIVITY_NOT_EDITABLE`; 409 `VOTING_IN_PROGRESS`; 400 `VALIDATION_ERROR` |

```json
{
  "title": "string",
  "description": "string",
  "activityType": "AIRE_LIBRE",
  "locationName": "string",
  "latitude": 0,
  "longitude": 0,
  "scheduledAt": "2026-08-23T08:00:00Z",
  "minParticipants": 1,
  "maxParticipants": 20,
  "warningAnticipation": "PT24H",
  "joinClosesHoursBefore": 12,
  "leaveClosesHoursBefore": 6,
  "votingClosesHoursBefore": 6,
  "requiredQuorum": 3,
  "maxRainProbability": 40,
  "minTemperature": 10,
  "maxTemperature": 32,
  "maxWindSpeed": 30,
  "maxDaysAfter": 7,
  "allowedFrom": "08:00",
  "allowedTo": "20:00"
}
```

## Casos de uso (Given / When / Then)

### EditarActividad_organizador — happy

**Given** JWT del organizador; actividad en `CONFIRMADA`; body válido con un título distinto
**When** `PUT /api/activities/{externalId}`
**Then** 200; `title` nuevo; `organizerId`, `status` y `participantsCount` iguales a los de antes; `updatedAt` posterior

### EditarActividad_adminAjena — happy

**Given** JWT de un usuario con `role: ADMIN` en base que no es el organizador; actividad en `PROPUESTA`; body válido
**When** `PUT /api/activities/{externalId}`
**Then** 200; los campos del body quedan persistidos; `organizerId` no cambia

### EditarActividad_tokenAdminForged — error

**Given** JWT con claim `role: ADMIN` y el usuario en base tiene `role: USER` y no es el organizador (ADR-041)
**When** `PUT /api/activities/{externalId}`
**Then** 403 `ORGANIZER_REQUIRED`

### EditarActividad_noAutorizado — error

**Given** JWT de un participante que no es organizador ni `ADMIN`
**When** `PUT /api/activities/{externalId}`
**Then** 403; body `{ "code": "ORGANIZER_REQUIRED", "message": "La operación solo puede realizarla el organizador de la actividad." }`

### EditarActividad_sinJwt — error

**Given** sin header `Authorization`
**When** `PUT /api/activities/{externalId}`
**Then** 401 `AUTHENTICATION_REQUIRED`

### EditarActividad_inexistente — error

**Given** JWT de un `ADMIN`
**When** `PUT /api/activities/{externalId}` con un UUID que no existe
**Then** 404 `ACTIVITY_NOT_FOUND`

### EditarActividad_cerrada — error

**Given** JWT del organizador; actividad en `CANCELADA` (el mismo caso vale para `FINALIZADA`)
**When** `PUT /api/activities/{externalId}` con body válido
**Then** 409; body `{ "code": "ACTIVITY_NOT_EDITABLE", "message": "La actividad ya no se puede editar." }`

### EditarActividad_validacion — error

**Given** JWT del organizador; `maxParticipants` &lt; `minParticipants`, o sin lat/lng, o `activityType` fuera de catálogo, o `requiredQuorum` fuera de rango, o `scheduledAt` en el pasado, o `maxParticipants` &lt; `participantsCount`
**When** `PUT /api/activities/{externalId}`
**Then** 400 `VALIDATION_ERROR`

### EditarActividad_conflictoHorario — error

**Given** JWT del organizador; él u otro participante ya está en otra actividad activa que se solapa con el `scheduledAt` nuevo
**When** `PUT /api/activities/{externalId}`
**Then** 403 `SCHEDULE_CONFLICT`; esta actividad no cambia

### EditarActividad_votacionAbierta — error

**Given** JWT del organizador (el mismo caso vale para un `ADMIN`); la actividad tiene una votación de reprogramación `OPEN`
**When** `PUT /api/activities/{externalId}` con body válido, aunque solo cambie el título
**Then** 409; body `{ "code": "VOTING_IN_PROGRESS", "message": "No se permiten cambios en la actividad mientras hay una votación en curso." }`; ningún campo de la actividad cambia

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/:externalId` muestra la acción; el formulario es el de `/activities/new` precargado (o la misma página en modo edición) |
| Componentes | Botón “Editar actividad” en el detalle, visible si el usuario es el organizador o `isAdmin` y no hay votación abierta. Formulario de alta con los valores actuales. Guardar llama al PUT |
| API consumida | `GET /api/activities/{externalId}`, `PUT /api/activities/{externalId}` — header `Authorization: Bearer` |
| Wireframe | `activity-detail.html` (FED-032) |

Quien no es organizador ni admin no ve el botón. Con una votación abierta tampoco se muestra: el API igual rechaza el PUT.

## Modelo de datos (desnormalizado)

Documento `activities` (opción B): se actualizan los campos de datos del alta embebidos en la raíz y `updatedAt`. No se reescriben `participants[]`, `organizerId`, `status` ni `externalId`.

## Dependencias

- **Features:** F-002, F-005, F-007, F-010, F-012
- **Pendientes arquitectura:** —

## Notas técnicas

- El control de `ADMIN` usa el rol de base, igual que `/api/admin/**` (ADR-041).
- Bajar `maxParticipants` por debajo de quienes ya están anotados rompe el cupo: es `VALIDATION_ERROR`, no un 409 de cupo.
- Con votación abierta no se edita nada, ni un campo que la votación no usa. El PUT no abre, no cierra y no reescribe la votación.
- El conflicto de horario se evalúa contra el organizador y contra cada `participants[].userId`, igual que al sumarse (F-007). La propia actividad no cuenta como conflicto consigo misma.
- Tests: un escenario por cada bloque Given / When / Then.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| Devolución del profesor | `activity-detail.html` → formulario de alta precargado |
