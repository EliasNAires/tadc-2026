# Feature: Monitor climático y apertura de votación

- **ID:** F-012
- **Entrega:** 2
- **Estado:** Done
- **Casos de uso:** `NotificarClimaDesfavorable`, `AbrirVotacion`, `AgregarAlternativaManual` (HU-08–09)
- **ADR relacionados:** ADR-003, ADR-004, ADR-011, ADR-019, ADR-020, ADR-032, ADR-044, ADR-046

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
- UI: banner “votación abierta” en detalle + link a votar (FED-007); bloque de alternativa manual del organizador (FED-025)

### No incluye
- Registro de votos (F-013)
- Cierre automático votación (F-013)
- Canal Telegram de alertas (F-018)
- Definición de cantidad máxima / granularidad de slots automáticos *(§10 pendiente)*

## Criterios de aceptación

- [x] Fuera de `warningAnticipation` el monitor no consulta clima ni abre votación para esa actividad (ADR-032)
- [x] Monitor no crea segunda votación OPEN para misma actividad y mismo ciclo
- [x] Clima favorable → no abre votación
- [x] Clima desfavorable → crea `voting` con ≥1 opción `AUTOMATIC` **y** una `KEEP`
- [x] `closesAt` = `scheduledAt − votingClosesHoursBefore`; `requiredQuorum` entero copiado de la actividad
- [x] Organizador puede agregar alternativa manual mientras votación abierta
- [x] Observaciones append en `weatherObservations` (vencen a los 90 días y suman a `weatherUsageCounters`, F-021)
- [x] Proveedor caído: failover F-008; si fallan los tres, no abre votación ni corrompe estado (log + reintento en el próximo ciclo)
- [x] Detalle muestra alert de votación abierta con enlace a `/votings/:id`
- [x] `WeatherMonitorJob` no se bloquea ni bloquea a otros `@Scheduled` (`VotingCloserJob`, `NotificationDeliveryJob`, `ActivityReminderJob`) aunque uno de ellos cuelgue (pool dedicado, ADR-044)
- [x] Tests de frontend de la card de votación abierta (`ActivityVotingCard`): banner, link a votar, visibilidad del formulario solo para el organizador, rango permitido, alta de alternativa exitosa, error y estado de envío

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

### Casos de UI — `ActivityVotingCard` (tests de frontend, `onAddManualOption` mockeado)

#### VotacionCard_bannerYLink — happy

**Given** una votación abierta (`openVoting` con `externalId` y `closesAt`)
**When** se renderiza `ActivityVotingCard`
**Then** se ve "Votación Abierta", el cierre formateado con `formatDateTime(closesAt)` y el link "Ver alternativas y votar" a `/votings/{externalId}`

#### VotacionCard_noOrganizador — happy

**Given** votación abierta e `isOrganizer` = `false`
**When** se renderiza la card
**Then** no hay formulario "Agregar alternativa (Organizador)" ni botón "Agregar alternativa"

#### VotacionCard_rangoPermitido — happy

**Given** votación abierta e `isOrganizer` = `true`
**When** se renderiza la card
**Then** se muestra "Fechas permitidas: …" con `scheduledAt`, `scheduledAt + maxDaysAfter` y `allowedFrom`–`allowedTo` (formateados con los helpers de `src/lib/datetime.ts`)

#### VotacionCard_agregarAlternativa — happy

**Given** organizador con la card renderizada
**When** elige una fecha en "Fecha y horario de la alternativa" y toca "Agregar alternativa"
**Then** `onAddManualOption` se llama una vez con esa fecha; mientras está en curso el botón está deshabilitado; al terminar el input queda vacío

#### VotacionCard_agregarAlternativaError — error

**Given** organizador y `onAddManualOption` que rechaza con un `Error`
**When** elige fecha y toca "Agregar alternativa"
**Then** se muestra el mensaje del error en `role="alert"`, la fecha se conserva y el botón vuelve a habilitarse

#### VotacionCard_errorSeLimpia — happy

**Given** organizador con un error visible de un envío anterior
**When** reintenta y `onAddManualOption` resuelve
**Then** desaparece el alert

#### VotacionCard_sinFecha — edge

**Given** organizador con el input de fecha vacío
**When** envía el formulario
**Then** `onAddManualOption` no se llama

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/:externalId` — banner votación abierta |
| Componentes | Card "Votación abierta" `ActivityVotingCard` (`src/components/activity-detail/ActivityVotingCard.tsx`), renderizada por `ActivityDetailPage` cuando hay votación abierta (el handler de alternativa manual vive en el hook `useActivityDetail`), link a `/votings/:externalId` (pantalla real de F-013, `VotingPage`) y formulario de alternativa manual (solo organizador) |
| API consumida | `GET /api/votings/open?activity=...`, `POST /api/activities/{externalId}/rescheduling-options` |

## Modelo de datos (desnormalizado)

Crea `votings` con `options[]` `{ externalId, proposedAt, source }` (`AUTOMATIC` | `KEEP`; luego `MANUAL`).

## Dependencias

- **Features:** F-008, F-005, F-011, F-014
- **Pendientes arquitectura:** cantidad / granularidad de alternativas automáticas (§10).
- **Pendiente cross-feature:** `SchedulingConfig` pasa a tener un pool explícito de 4 hilos (ADR-044) — infraestructura compartida por los 4 `@Scheduled` del proyecto, no solo por `WeatherMonitorJob`. `VotingCloserJob` (F-013) y `NotificationDeliveryJob`/`ActivityReminderJob` (F-014) dejan de compartir hilo único como efecto colateral de este cambio; quien tenga esas features puede sumar una línea corta en su propio archivo referenciando ADR-044, sin que F-012 les edite el documento.

## Notas técnicas

- Idempotencia: no se usa una clave `(activityId, weatherEventId)` ni hash de observación. `WeatherMonitorJob` descarta como candidata cualquier actividad que ya tenga una votación `OPEN` (`votingRepository.findOpenByActivityId`) **antes** de consultar el clima — alcanza porque la regla real es "nunca dos votaciones abiertas para la misma actividad", no "no reaccionar dos veces al mismo evento climático". Suficiente en el alcance actual: servicio único, sin múltiples instancias del scheduler corriendo en paralelo (ADR-011).
- 2026-08-29: agregados tests que faltaban (`VotingFeaturesControllerTest`: clima favorable no abre, proveedor caído no abre ni rompe, observaciones persistidas; `AlternativesGeneratorTest` unitario: máx. 3 slots, `maxDaysAfter` chico, `allowedTo <= allowedFrom`).
- ADR-003: monitor desacoplado lógicamente, mismo JVM (ADR-011).
- 2026-08-29: implementado en React el banner de votación abierta y el bloque de alternativa manual del organizador en `ActivityDetailPage.tsx` (FED-025), consumiendo `GET /api/votings/open` y `POST .../rescheduling-options`. Wireframe: `activity-detail.html`. (Desde 2026-09-30 el bloque vive en `ActivityVotingCard.tsx`, extraído en el refactor de `ActivityDetailPage`.)
- 2026-08-31: `VotingPage` ya se implementó en React (F-013, commit `31a91a9`) — el botón "Ver alternativas y votar" es un link funcional a `/votings/:externalId`, ya no está deshabilitado. (Esta nota se había corregido antes y un merge la volvió a pisar con la versión vieja — si la ves desactualizada de nuevo, revisá `git log` de este archivo.)
- 2026-09-14 (revisión): repasado contra todo lo que cambió el resto del equipo desde entonces (refactor de auth, `WeatherSource`/caché en `WeatherObservation`, Telegram, admin stats). Nada de eso tocó la lógica de F-012 — `WeatherMonitorJob`, `AlternativesGenerator` y los contratos de `/api/votings/open` y `/rescheduling-options` siguen igual. 45 tests relacionados (`ActivityFeaturesControllerTest`, `VotingFeaturesControllerTest`, `AlternativesGeneratorTest`) en verde.
- El bloque de alternativa manual muestra el rango exacto de reprogramación (`scheduledAt` a `scheduledAt + maxDaysAfter` días, horario `allowedFrom`–`allowedTo`) calculado en el cliente, sin cambios de contrato backend — antes no se explicitaba en ningún lado de la UI.
- **§10 defaults E2 (implementación):** máx. 3 slots `AUTOMATIC`, granularidad horaria dentro de `[allowedFrom, allowedTo]`, acotados por `maxDaysAfter` (ver `AlternativesGenerator`).
- 2026-09-20 (ADR-044): `SchedulingConfig` pasa de hilo único (default de Spring Scheduling cuando no se declara un `TaskScheduler`) a un `ThreadPoolTaskScheduler` con **pool size = 4**, uno por cada `@Scheduled` existente (`WeatherMonitorJob`, `VotingCloserJob`, `NotificationDeliveryJob`, `ActivityReminderJob`). Motivo: dos de esos jobs corren cada 60 s, el solapamiento es frecuente, y si `WeatherMonitorJob` se cuelga esperando a un `WeatherProvider` sin timeout (F-008) bloqueaba también el cierre de votaciones y el envío de notificaciones/recordatorios. No cambia contratos, dominio ni modelo de datos — es config de infraestructura (`SchedulingConfig`). No resuelve la falta de timeouts en los adapters de clima (F-008), solo evita que un cuelgue se propague a los otros workers. Implementado; tests en `SchedulingConfigTest` (pool size y ejecución en paralelo sin bloqueo) — 164 tests del proyecto en verde tras el cambio.
- 2026-10-10 (implementado): la devolución de la Entrega 2 marcó faltante de tests de front de votación; la card de F-012 quedó sin tests tras el refactor de `ActivityDetailPage`. Se testea a nivel componente (`ActivityVotingCard`) con `onAddManualOption` mockeado, cubriendo los casos `VotacionCard_*`. El hook `useActivityDetail` y la conversión de fecha (`localDateTimeToIso`) quedan fuera de alcance de este cambio. Tests en `src/test/ActivityVotingCard.test.tsx` (7, uno por caso) — 88 tests del front en verde; verificado por mutaciones sobre el componente (sin chequeo `isOrganizer`, sin limpiar el input, sin `disabled`, sin limpiar el error, otra ruta en el link, sin guard de fecha vacía): todas detectadas.
- 2026-10-12 (F-021, ADR-046): las observaciones que escribe `WeatherMonitorJob` en `weatherObservations` expiran por índice TTL sobre `fetchedAt` (90 días, configurable con `plancast.weather.observation-retention`), y cada save incrementa `weatherUsageCounters`. No cambia la lógica del monitor ni sus tests.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-08 | F-014 + alert en detalle |
| HU-09 | apertura votación → `voting.html` |
