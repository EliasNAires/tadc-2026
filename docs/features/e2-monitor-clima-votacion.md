# Feature: Monitor climático y apertura de votación

- **ID:** F-012
- **Entrega:** 2
- **Estado:** Done
- **Casos de uso:** `NotificarClimaDesfavorable`, `AbrirVotacion`, `AgregarAlternativaManual` (HU-08–09)
- **ADR relacionados:** ADR-003, ADR-004, ADR-011, ADR-019, ADR-020, ADR-032, ADR-044, ADR-046, ADR-047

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
- UI: el formulario de alternativa manual también está en la pantalla de votación `/votings/:externalId` (`VotingPage`, F-013), visible solo para el organizador (`organizerId` de la actividad == usuario logueado) y solo con la votación `OPEN` (FED-035)
- Interpretación de `allowedFrom`/`allowedTo` y del día de inicio en hora de Buenos Aires (ADR-047)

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
- [x] Con horario permitido 08:00–10:00, las alternativas automáticas caen entre las 08:00 y las 10:00 de Buenos Aires, y una alternativa manual a las 09:00 de Buenos Aires se acepta (ADR-047)
- [x] En `/votings/:externalId` el organizador ve el formulario "Agregar alternativa" mientras la votación está abierta; al agregarla, la opción aparece en la lista sin recargar. Un participante no organizador no ve el formulario, y con la votación cerrada no se muestra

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

### AlternativasEnHoraLocal — happy

**Given** actividad con `scheduledAt` = `2026-11-14T12:00:00Z` (09:00 de Buenos Aires), `allowedFrom` = `08:00`, `allowedTo` = `10:00`, `maxDaysAfter` = 3; pronóstico desfavorable
**When** `AlternativesGenerator.generate` arma las alternativas automáticas (vía `WeatherMonitorJob`)
**Then** cada `proposedAt` `AUTOMATIC`, llevado a `America/Argentina/Buenos_Aires`, tiene hora en `[08:00, 10:00]` (en UTC, entre `11:00Z` y `13:00Z`); los días se cuentan desde el día de Buenos Aires de `scheduledAt`. Ninguna cae a las 05, 06 o 07 de Buenos Aires

### AgregarOpcionManual_horaLocal — happy / error

**Given** JWT del organizador, votación OPEN, política `allowedFrom` = `08:00`, `allowedTo` = `10:00` y día dentro de `maxDaysAfter`
**When** `POST /api/activities/{externalId}/rescheduling-options` con `proposedAt` = `2026-11-15T12:00:00Z` (09:00 de Buenos Aires)
**Then** 201; opción `source` `MANUAL`
**When** `POST` con `proposedAt` = `2026-11-15T10:00:00Z` (07:00 de Buenos Aires)
**Then** 409 `RESCHEDULING_OPTION_OUTSIDE_POLICY`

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

### Casos de UI — alternativa manual en `VotingPage` (tests de frontend, API mockeada)

#### VotacionPagina_organizadorAgregaAlternativa — happy

**Given** votación `OPEN` y usuario logueado cuyo `id` coincide con `activity.organizerId` (sin distinguir mayúsculas, igual que `ActivityDetailPage`)
**When** abre `/votings/{externalId}`, elige una fecha en "Fecha y horario de la alternativa" y toca "Agregar alternativa"
**Then** ve "Agregar alternativa (Organizador)" con "Fechas permitidas: …"; se llama una vez a `POST /api/activities/{activityExternalId}/rescheduling-options` con `proposedAt` = la fecha local convertida con `localDateTimeToIso`; se vuelve a pedir `GET /api/votings/{externalId}` y la opción `MANUAL` aparece en la lista con el badge "Propuesta Organizador" sin recargar; el input queda vacío

#### VotacionPagina_noOrganizadorSinFormulario — happy

**Given** votación `OPEN` y usuario participante que no es el organizador
**When** abre `/votings/{externalId}`
**Then** no hay formulario "Agregar alternativa (Organizador)" ni botón "Agregar alternativa"; votar funciona igual que hoy

#### VotacionPagina_votacionCerradaSinFormulario — edge

**Given** votación `RESOLVED` y usuario organizador
**When** abre `/votings/{externalId}`
**Then** no se muestra el formulario de alternativa manual (solo el resultado)

#### VotacionPagina_errorFueraDePolitica — error

**Given** organizador con la votación `OPEN` y el POST responde 409 `RESCHEDULING_OPTION_OUTSIDE_POLICY`
**When** envía el formulario
**Then** se muestra el `message` del backend en `role="alert"` dentro del formulario, la fecha se conserva y el botón vuelve a habilitarse; la lista de opciones y el formulario de voto no cambian

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/:externalId` — banner votación abierta; `/votings/:externalId` — formulario de alternativa manual para el organizador |
| Componentes | Card "Votación abierta" `ActivityVotingCard` (`src/components/activity-detail/ActivityVotingCard.tsx`), renderizada por `ActivityDetailPage` cuando hay votación abierta (el handler de alternativa manual vive en el hook `useActivityDetail`), link a `/votings/:externalId` (pantalla real de F-013, `VotingPage`) y formulario de alternativa manual (solo organizador). El formulario se extrae a un componente reutilizable (p. ej. `ManualOptionForm`) usado por `ActivityVotingCard` y por `VotingPage`, con los mismos textos, rango permitido, validaciones y errores |
| API consumida | Sin cambios: `GET /api/votings/open?activity=...`, `POST /api/activities/{externalId}/rescheduling-options` (desde `VotingPage`, con `voting.activityExternalId`) |

## Modelo de datos (desnormalizado)

Crea `votings` con `options[]` `{ externalId, proposedAt, source }` (`AUTOMATIC` | `KEEP`; luego `MANUAL`).

## Dependencias

- **Features:** F-008, F-005, F-011, F-014
- **Pendientes arquitectura:** cantidad / granularidad de alternativas automáticas (§10).
- **Pantalla de otra feature:** `/votings/:externalId` (`VotingPage`) es de F-013, de otro integrante. El formulario de alternativa manual es un cambio aditivo: no cambia el voto, los resultados ni los contratos de F-013.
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
- 2026-10-13 (ADR-047, implementado): `AlternativesGenerator.generate` toma el día de inicio (fecha de `scheduledAt`) y arma cada slot `LocalDateTime.of(day, slot)` en `America/Argentina/Buenos_Aires`; `AlternativesGenerator.isWithinPolicy` compara la hora de `proposedAt` contra `allowedFrom`/`allowedTo` en esa misma zona. Hoy ambos usan `ZoneOffset.UTC`. La zona sale de la constante `BusinessTime.ZONE` (`domain/model/BusinessTime.java`; ADR-047 no fijaba nombre). `proposedAt` se sigue guardando y devolviendo en UTC: el contrato no cambia. Los tests de `AlternativesGeneratorTest` y `VotingFeaturesControllerTest` que asumían horas UTC se ajustan a hora de Buenos Aires. Tests nuevos: `AlternativesGeneratorTest.generate_alternativasEnHoraLocal` e `isWithinPolicy_interpretaHorarioEnHoraLocal`, y `VotingFeaturesControllerTest.agregarOpcionManual_horaLocal` (política del helper 09:00–20:00: 09:00 de Buenos Aires → 201, 07:00 → 409). También se ajustó `VotingConcurrencyTest`. 207 tests en verde (`./mvnw -B verify`).
- 2026-10-13 (implementado en `tadc-2026-frontend`): alternativa manual también desde `/votings/:externalId`. **Solo frontend: no cambian endpoints, contratos ni reglas** (el backend ya valida organizador, votación `OPEN` y política). Decisión de UI: FED-035; wireframe `voting.html` (bloque debajo de "Alternativas Disponibles", caso organizador con error de ejemplo).
  - Extraer el `<form>` de `ActivityVotingCard` a `ManualOptionForm` (input, `busy`, error y texto "Fechas permitidas"); la card lo usa sin cambiar textos ni comportamiento, así los 7 tests `VotacionCard_*` siguen valiendo.
  - `VotingPage` ya carga la actividad (`useActivity(voting.activityExternalId)`). Calcula `isOrganizer` con el usuario de `useAuth` igual que `ActivityDetailPage` y muestra el formulario solo si `isOrganizer && voting.status === 'OPEN'`, fuera del `<form>` de voto (no anidar forms).
  - Reusar `useAddReschedulingOption(voting.activityExternalId)` con `localDateTimeToIso` y `getApiErrorMessage`, igual que `useActivityDetail`. Hoy el hook solo invalida `queryKeys.openVoting(activityExternalId)`, así que la lista de `VotingPage` no se refrescaría: hay que invalidar también `queryKeys.voting(votingExternalId)` (viene en la respuesta 201).
  - El input se carga en la zona del navegador y se manda como instante UTC; con ADR-047 el backend valida contra `allowedFrom`/`allowedTo` en hora de Buenos Aires. ADR-047 ya está implementado en el backend.
  - Implementación: `src/components/ManualOptionForm.tsx` (props `activity`, `onAdd` y `className` opcional) usado por `ActivityVotingCard` y `VotingPage`; `useAddReschedulingOption` invalida `openVoting` y `voting(res.votingExternalId)`. Tests: 4 casos `VotacionPagina_*` en `src/test/VotingPage.test.tsx`; los 7 `VotacionCard_*` siguen sin cambios. El test de react-query de votación (`reactQuery.test.tsx`) ahora monta `AuthProvider`, porque `VotingPage` usa `useAuth`. 110 tests del front en verde; lint, format:check y build OK.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-08 | F-014 + alert en detalle |
| HU-09 | apertura votación → `voting.html` |
