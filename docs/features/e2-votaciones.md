# Feature: Votaciones — registrar voto y cierre

- **ID:** F-013
- **Entrega:** 2
- **Estado:** Done
- **Casos de uso:** `RegistrarVoto`, `ConsultarResultadoVotacion`, `CerrarVotacion`, `ReprogramarActividad`, `MantenerActividad`, `CancelarActividad` (HU-10–11)
- **ADR relacionados:** ADR-004, ADR-011, ADR-019, ADR-030

## Descripción

Participantes votan una opción (`optionExternalId` en `options[]`, incluida **mantener fecha original**). Un voto por usuario; **cambio permitido** (upsert). El job cierra en `closesAt`. Quórum **absoluto**. Resultado: reprogramar, mantener o cancelar (ADR-019). Empate entre opciones con quórum → cancelar sin ganador (ADR-030).

## Alcance

### Incluye
- `GET /api/votings/{externalId}` — detalle + opciones + resultados parciales
- `POST /api/votings/{externalId}/votes` — JWT; body `{ optionExternalId }`
- Unicidad voto por `(votingId, userId)`; cambio = update
- `VotingCloserJob` `@Scheduled` — `closesAt` (horas antes del inicio, F-005); quórum absoluto
- Resultado: `REPROGRAMADA`, se mantiene `scheduledAt`, o `CANCELADA` (sin quórum **o empate**, ADR-030)
- Opción `KEEP` siempre presente al abrir votación
- Idempotencia en cierre

### No incluye
- UI admin de votaciones

### Pendiente UI (React)
- **`VotingPage` no existe en el frontend React.** La tabla "Frontend" de más abajo documentaba componentes (`VotingPage`, `QuorumIndicator`) que nunca se construyeron — solo existe el wireframe estático `voting.html`. El link `/votings/:externalId` apunta a una ruta sin pantalla real detrás.
  - En `ActivityDetailPage` (F-012): el botón queda deshabilitado con "Disponible próximamente" (ver notas de F-012).
  - En `MyActivitiesPage` (calendario y lista mobile): el evento con votación abierta enlazaba directo a `/votings/:id` (ruta muerta → 404) — corregido para que enlace siempre a `/activities/:externalId`, que ya muestra el estado de la votación. Volver a linkear a `/votings/:id` cuando F-013 tenga su pantalla real.
- Radio / copy **mantener fecha original** en `voting.html` (mock, ya pendiente antes de este hallazgo)

## Criterios de aceptación

- [x] Solo participantes de la actividad pueden votar
- [x] Resultados parciales visibles tras cada voto
- [x] Cambio de voto del mismo usuario actualiza la opción (no 409)
- [x] Al cerrar: reprograma, mantiene o cancela según ADR-019; empate con quórum → `CANCELADA` (ADR-030)
- [x] Votación cerrada rechaza nuevos votos
- [x] No doble reprogramación por re-ejecución del job
- [ ] UI: opción “mantener fecha original” en `voting.html` (pendiente wireframe)
- [ ] `VotingPage` real en React consumiendo los 3 endpoints de este contrato (hoy no existe; el link a `/votings/:externalId` no lleva a ninguna pantalla funcional)

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/votings/{externalId}`, `POST /api/votings/{externalId}/votes`, `GET /api/votings/{externalId}/results` |
| Auth | JWT |
| Capa | application, domain (QuorumPolicy), scheduler (VotingCloserJob) |
| Puertos | `VotingRepository`, `VoteRepository`, `ActivityRepository` |
| Scheduler | **sí** — `VotingCloserJob` |
| Colección(es) | `votings`, `votes`, `activities` |

## Contratos API

### `GET /api/votings/{externalId}`

| | |
|--|--|
| **JWT** | sí |
| **Request** | path `externalId` |
| **Response 200** | `{ "externalId", "activityExternalId", "status", "openedAt", "closesAt", "requiredQuorum", "options": [ { "externalId", "proposedAt", "source", "votesCount" } ], "currentUserOptionExternalId": null }` |
| **Errores** | 401; 403 no participante; 404 |

### `POST /api/votings/{externalId}/votes`

| | |
|--|--|
| **JWT** | sí — solo participante |
| **Request** | path `externalId`; body `{ "optionExternalId": "uuid" }`; header Bearer |
| **Response 201** | primer voto: `{ "externalId", "votingExternalId", "optionExternalId", "createdAt" }` |
| **Response 200** | cambio de voto: mismo shape + `updatedAt` |
| **Errores** | 401; 403 no participante; 404; 409 votación cerrada |

### `GET /api/votings/{externalId}/results`

| | |
|--|--|
| **JWT** | sí |
| **Request** | path `externalId` |
| **Response 200** | `{ "votingExternalId", "status", "options": [ { "externalId", "proposedAt", "votesCount" } ], "winnerOptionExternalId": null }` |
| **Errores** | 401; 403; 404 |

Cierre por job: no es endpoint HTTP.

## Casos de uso (Given / When / Then)

### RegistrarVoto — happy

**Given** votación OPEN y JWT de un participante
**When** `POST /api/votings/{externalId}/votes` con `optionExternalId`
**Then** 201; un voto por `(votingId, userId)`

### CambiarVoto — happy

**Given** el usuario ya votó
**When** POST votes con otra opción
**Then** 200; se actualiza `optionExternalId` y `updatedAt` (no 409)

### CerrarVotacion_reprogramar — happy

**Given** `closesAt` vencido; una opción (no KEEP) alcanza `requiredQuorum`
**When** corre `VotingCloserJob`
**Then** actividad `REPROGRAMADA` a esa `proposedAt`; votación cerrada; re-ejecución idempotente

### CerrarVotacion_mantener — happy

**Given** la opción `KEEP` alcanza quórum (y gana según reglas)
**When** cierra el job
**Then** se mantiene `scheduledAt`; no cancela

### CerrarVotacion_sinQuorum — happy

**Given** ninguna opción alcanza quórum
**When** cierra el job
**Then** actividad `CANCELADA` (HU-11)

### CerrarVotacion_empateConQuorum — happy

**Given** dos o más opciones empatan en votos y todas alcanzan `requiredQuorum`
**When** cierra el job
**Then** sin ganador; actividad `CANCELADA`; `winnerOptionExternalId` null (ADR-030)

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/votings/:externalId` (ruteada, sin pantalla real) |
| Componentes | **No implementado en React.** Faltan: `VotingPage`, radios por opción (incl. mantener fecha), `QuorumIndicator` (entero absoluto) |
| API consumida | `GET /api/votings/{externalId}`, `POST /api/votings/{externalId}/votes`, `GET /api/votings/{externalId}/results` — backend listo, sin consumidor React todavía |

## Modelo de datos (desnormalizado)

`votes`: `votingId`, `userId`, `optionExternalId`, `createdAt`, `updatedAt`. Lee `options[]` de `votings` (incluye `KEEP`).

## Dependencias

- **Features:** F-012, F-007, F-011, F-005, F-014
- **Pendientes arquitectura:** —

## Notas técnicas

- Wireframe: `voting.html` (FED-007). Incluir opción “mantener fecha original”.
- Feedback post-cierre: reprogramada / se mantiene / cancelada.
- `requiredQuorum` entero absoluto (ADR-019); `closesAt` desde `votingClosesHoursBefore`.
- Tests dominio: quórum absoluto; upsert de voto.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-10 | `voting.html` |
| HU-11 | backend job + feedback en detalle actividad |
