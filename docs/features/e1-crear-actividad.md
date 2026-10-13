# Feature: Crear actividad (reglas embebidas)

- **ID:** F-005
- **Entrega:** 1
- **Estado:** Done
- **ADR relacionados:** ADR-008, ADR-012, ADR-013, ADR-014, ADR-019, ADR-021, ADR-024, ADR-031, ADR-032, ADR-034, ADR-035, ADR-036, ADR-047

## Descripción

Endpoint para crear actividad con reglas climáticas, anticipación de alerta, plazos join/leave y política de reprogramación embebidas en un único documento `activities`. Organizador = `sub` del JWT. Estado inicial `PROPUESTA` o `CONFIRMADA` (si `minParticipants == 1`). `latitude`/`longitude` obligatorias (ADR-034).

## Alcance

### Incluye
- `POST /api/activities` con JWT
- Validaciones: título, `activityType` (catálogo cerrado `AIRE_LIBRE` \| `TECHADA` \| `MIXTA`, ADR-036), ubicación (`locationName` + **lat/lng obligatorias**), `scheduledAt`, min/max participantes
- Campos embebidos: `maxRainProbability`, temperaturas, viento, `warningAnticipation`, `joinClosesHoursBefore`, `leaveClosesHoursBefore`, `votingClosesHoursBefore`, `requiredQuorum`, `maxDaysAfter`, `allowedFrom`/`allowedTo`
- `organizerId` desde JWT; generación `externalId`
- `participants[]` se inicializa con el organizador; el organizador cuenta para capacidad, mínimo, quórum y votaciones
- Transición automática inicial: si `minParticipants == 1`, el estado inicial es `CONFIRMADA` (ya que el organizador es participante inicial); de lo contrario (`minParticipants > 1`), el estado inicial es `PROPUESTA` (ADR-024).
- `POST /api/activities/{externalId}/cancel` — solo organizador; solo si `now < scheduledAt − leaveClosesHoursBefore` (ADR-031)

### No incluye
- Edición parcial de reglas (`PUT .../weather-rules` — extensión E2)
- UI React (F-010)

## Criterios de aceptación

- [ ] POST autenticado crea actividad con status `PROPUESTA`, UUID, `votingClosesHoursBefore`, `requiredQuorum`, `joinClosesHoursBefore` y `leaveClosesHoursBefore` (enteros &gt; 0)
//- [ ] No debe permitir que se publique mas de 1 vez la misma Actividad. Debe comparar (...) → 403
- [ ] No permite crear multiples actividades el mismo día en lugares distintos con horarios pisandose → 403 
- [ ] No permite crear multiples actividades el mismo dia solapandose los horarios → 403 
- [x] El chequeo de conflicto de horario usa el día y la hora de Buenos Aires (`America/Argentina/Buenos_Aires`) de `scheduledAt`: dos actividades a las 22:00 y a las 23:00 de Buenos Aires del mismo día se comparan como del mismo día aunque en UTC caigan en días distintos (ADR-047)
- [ ] Si `minParticipants == 1`, se crea directamente con status `CONFIRMADA` (ADR-024)
- [ ] La actividad se crea con el organizador dentro de `participants[]` y `participantsCount: 1`
- [ ] Sin JWT → 401
- [ ] `maxParticipants` < `minParticipants` → 400
- [ ] Sin `latitude` o `longitude` → 400 (ADR-034)
- [ ] `scheduledAt` debe ser una fecha futura → 400 (error de validación)
- [x] `requiredQuorum` fuera del rango [`minParticipants`, `maxParticipants`] → 400 (ADR-035)
- [x] `activityType` fuera del catálogo cerrado (`AIRE_LIBRE` \| `TECHADA` \| `MIXTA`) → 400 (ADR-036)
- [ ] Reglas climáticas y política persistidas en el mismo documento (memoria)
- [ ] `GET /api/activities/{externalId}` devuelve actividad creada con reglas embebidas
- [x] `GET /api/activities/{externalId}` expone `organizerUsername` junto a `organizerId`
- [ ] Organizador cancela con `POST .../cancel` antes del plazo de leave → `CANCELADA` (ADR-031)
- [ ] Cancelación tras `leaveClosesHoursBefore` → 409
- [ ] OpenAPI actualizado (F-004)

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `POST /api/activities`, `GET /api/activities/{externalId}`, `POST /api/activities/{externalId}/cancel` |
| Auth | JWT requerido |
| Capa | application (CreateActivityUseCase), domain (Activity aggregate), infra (ActivityRepository) |
| Puertos | `ActivityRepository`, `Clock` |
| Scheduler | no |
| Colección(es) | `activities` — insert completo |

## Contratos API

Header autenticado: `Authorization: Bearer <JWT>`.

### `POST /api/activities`

| | |
|--|--|
| **JWT** | sí |
| **Request** | body JSON abajo; `organizerId` **no** se envía (sale de `sub`); header `Authorization: Bearer` |
| **Response 201** | actividad creada (mismo shape que GET detalle); `status`: `PROPUESTA`; `externalId` UUID |
| **Errores** | 401 sin/invalid JWT; 400 validación (p. ej. `maxParticipants` &lt; `minParticipants`, lat/lng ausentes, `activityType` fuera de catálogo) |

`activityType` acepta únicamente `AIRE_LIBRE` \| `TECHADA` \| `MIXTA` (catálogo cerrado, ADR-036; consigna §3.1).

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

### `GET /api/activities/{externalId}`

| | |
|--|--|
| **JWT** | sí |
| **Request** | path `externalId`; sin body |
| **Response 200** | `{ "externalId", "title", "description", "activityType", "locationName", "latitude", "longitude", "scheduledAt", "minParticipants", "maxParticipants", "status", "warningAnticipation", "joinClosesHoursBefore", "leaveClosesHoursBefore", "votingClosesHoursBefore", "requiredQuorum", "maxRainProbability", "minTemperature", "maxTemperature", "maxWindSpeed", "maxDaysAfter", "allowedFrom", "allowedTo", "organizerId", "organizerUsername", "participantsCount", "createdAt", "updatedAt" }` |
| **Errores** | 401; 404 |

### `POST /api/activities/{externalId}/cancel`

| | |
|--|--|
| **JWT** | sí — solo organizador |
| **Request** | path `externalId`; body vacío |
| **Response 200** | `{ "externalId", "status": "CANCELADA" }` |
| **Errores** | 401; 403 no organizador; 404; 409 fuera del plazo de leave o ya cancelada (ADR-031) |

## Casos de uso (Given / When / Then)

### CrearActividad — happy

**Given** JWT válido; body con reglas, plazos, `votingClosesHoursBefore` y `requiredQuorum` &gt; 0; lat/lng presentes
**When** `POST /api/activities`
**Then** 201; `status` `PROPUESTA` (o `CONFIRMADA` si `minParticipants == 1`); `externalId` UUID; `organizerId` = `sub`; organizador incluido en `participants[]`; reglas y política en el mismo documento; body camelCase (contrato GET detalle) (ADR-024)

### CrearActividad_sinJwt — error

**Given** sin `Authorization`
**When** `POST /api/activities`
**Then** 401

### CrearActividad_cupoInvalido — error

**Given** JWT y `maxParticipants` &lt; `minParticipants`
**When** `POST /api/activities`
**Then** 400

### CrearActividad_sinCoords — error

**Given** JWT y body sin `latitude` o `longitude`
**When** `POST /api/activities`
**Then** 400 (ADR-034)

### CrearActividad_fechaPasada — error

**Given** JWT y `scheduledAt` con una fecha en el pasado
**When** `POST /api/activities`
**Then** 400 y código de error `VALIDATION_ERROR`

### CrearActividad_conflictoHorario — error

**Given** JWT del organizador que ya tiene actividad el 2026-09-15 de 10:00 a 12:00
**When** `POST /api/activities` con scheduledAt 2026-09-15 11:00 y allowedFrom/To que solapa
**Then** 403 y código de error `SCHEDULE_CONFLICT`
### CrearActividad_quorumFueraDeRango — error

**Given** JWT y `requiredQuorum` fuera del rango [`minParticipants`, `maxParticipants`]
**When** `POST /api/activities`
**Then** 400 y código de error `VALIDATION_ERROR`

### CrearActividad_tipoInvalido — error

**Given** JWT y `activityType` fuera del catálogo `AIRE_LIBRE` \| `TECHADA` \| `MIXTA`
**When** `POST /api/activities`
**Then** 400 y código de error `VALIDATION_ERROR` (ADR-036)

### ConsultarActividad — happy

**Given** una actividad persistida
**When** `GET /api/activities/{externalId}` con JWT
**Then** 200 con reglas embebidas y plazos; incluye `organizerId` y `organizerUsername`; no incluye `id` interno

### CancelarActividad — happy

**Given** JWT del organizador; `now` antes de `scheduledAt − leaveClosesHoursBefore`
**When** `POST /api/activities/{externalId}/cancel`
**Then** 200; `status` `CANCELADA` (ADR-031)

### CancelarActividad_fueraDePlazo — error

**Given** JWT del organizador; `now` en o después de `scheduledAt − leaveClosesHoursBefore`
**When** `POST /api/activities/{externalId}/cancel`
**Then** 409 (ADR-031)

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/new` |
| Componentes | Formulario en grupos (FED-015): datos, ubicación (mapa Leaflet/CARTO o equivalente React), clima, plazos join/leave, reprogramación; lat/lng ocultos; validación cliente de `requiredQuorum` ∈ [minParticipants, maxParticipants] (ADR-035) antes de enviar, además de la del backend |
| API consumida | `POST /api/activities`, `POST /api/activities/{externalId}/cancel` — Bearer |

## Modelo de datos (desnormalizado)

Documento `activities` según DER-B: campos de WeatherRule y ReschedulingPolicy a nivel raíz; `participants[]` como JSON embebido; plazos ADR-031.

## Dependencias

- **Features:** F-002, F-003
- **Pendientes arquitectura:** —

## Notas técnicas

- Alinear formulario con `activity-create.html` (FED-005, FED-015).
- Tests dominio: validación rangos climáticos sin infraestructura.
- `scheduledAt` en UTC o zona configurable; documentar en API.
- `requiredQuorum` debe validarse contra `minParticipants`/`maxParticipants` (inclusive en ambos extremos) al crear la actividad — regla cerrada por ADR-035 (extiende ADR-019); no se revalida en tiempo de votación.
- `activityType` es catálogo cerrado (`AIRE_LIBRE` \| `TECHADA` \| `MIXTA`, ADR-036) — string plano en persistencia, sin migración si se agrega un valor nuevo a la whitelist más adelante. Reemplaza el string libre documentado antes en `data_model.md`.
- `organizerUsername` en la respuesta: expone el `username` del organizador (ya público — se usa en JWT, navbar, login) junto al `organizerId` existente. No es dato sensible bajo el NFR de seguridad de la consigna (§11.4, "no exponer información sensible innecesariamente") — a diferencia de `phone`/`email`, que nunca se exponen. No es cambio de modelo de datos ni de persistencia: el mapper de la API resuelve el `User` organizador (ya se hace hoy para el mismo propósito) y agrega el campo al DTO de respuesta.
- 2026-10-13 (ADR-047, implementado; acordado con el grupo): en `ActivityService.validateScheduleConflicts`, el día (`scheduledDate`) y las horas de la actividad nueva y de las existentes pasan de `atZone(ZoneOffset.UTC)` a `atZone` en `America/Argentina/Buenos_Aires`, con la constante `BusinessTime.ZONE` del dominio (ADR-047). La búsqueda de actividades del organizador por día (`MongoActivityRepository.findByOrganizerIdAndScheduledDate`) corta el día en esa misma zona. `scheduledAt` sigue en UTC en persistencia y API: el contrato no cambia. Test: `ActivityFeaturesControllerTest.crearActividad_conflictoHorarioMismoDiaLocal` (12:00 y 22:00 de Buenos Aires del mismo día → 403 `SCHEDULE_CONFLICT`).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-01 | `activity-create.html` — datos generales |
| HU-02 | `activity-create.html` — reglas climáticas |
| HU-03 | `activity-create.html` — anticipación alerta |
| HU-04 | `activity-create.html` — política reprogramación |

## Tema consultar (no implementar)

- No permitir que un usuario cree una actividad muy lejos de su ubicacion actual/donde vive (A DEBATIR)
