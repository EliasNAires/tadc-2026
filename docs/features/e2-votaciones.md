# Feature: Votaciones — registrar voto y cierre

- **ID:** F-013
- **Entrega:** 2
- **Estado:** lista
- **Casos de uso:** `RegistrarVoto`, `ConsultarResultadoVotacion`, `CerrarVotacion`, `ReprogramarActividad`, `CancelarActividad` (HU-10–11)
- **ADR relacionados:** ADR-004, ADR-011

## Descripción

Participantes votan alternativa (`option_external_id` en `options[]` embebidas). Scheduler cierra votación al cumplir quórum o timeout, reprograma actividad o cancela. Votes en colección separada `votes` por concurrencia.

## Alcance

### Incluye
- `GET /api/votings/{external_id}` — detalle + opciones + resultados parciales
- `POST /api/votings/{external_id}/votes` — JWT; body `{ option_external_id }`
- Unicidad voto por `(voting_id, user_id)` *(pendiente confirmar §10)*
- `VotingCloserJob` `@Scheduled` — evalúa `required_quorum`, cierra, aplica resultado
- Actualización `activities.scheduled_at` + status `REPROGRAMADA` o `CANCELADA`
- Idempotencia en cierre

### No incluye
- UI admin de votaciones
- Opción "mantener fecha original" *(conflicto PDF vs spec — §10)*

## Criterios de aceptación

- [ ] Solo participantes de la actividad pueden votar
- [ ] Resultados parciales visibles tras cada voto
- [ ] Segundo voto mismo usuario → 409 *(si §10 confirma un voto)*
- [ ] Al alcanzar quórum, job cierra y reprograma o cancela actividad
- [ ] Votación cerrada rechaza nuevos votos
- [ ] No doble reprogramación por re-ejecución del job

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET/POST /api/votings/{external_id}/votes`, `GET .../results` |
| Auth | JWT |
| Capa | application, domain (QuorumPolicy), scheduler (VotingCloserJob) |
| Puertos | `VotingRepository`, `VoteRepository`, `ActivityRepository` |
| Scheduler | **sí** — `VotingCloserJob` |
| Colección(es) | `votings`, `votes`, `activities` |

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/votings/:externalId` |
| Componentes | `VotingPage`, `VoteOptionList`, `QuorumIndicator`, `PartialResults`; enlace desde detalle y calendario (F-015) |
| API consumida | GET voting, POST vote, GET results |

## Modelo de datos (desnormalizado)

`votes`: `voting_id`, `user_id`, `option_external_id`, `cast_at`. Lee `options[]` de `votings`.

## Dependencias

- **Features:** F-012, F-007, F-011
- **Pendientes arquitectura:** quórum absoluto vs %, duración votación, desempate, cambio de voto (§10 Votaciones)

## Notas técnicas

- Wireframe: `voting.html` (FED-007) — opciones, confirmar voto, quórum y resultados parciales mock.
- Feedback post-cierre en detalle actividad (status REPROGRAMADA/CANCELADA).
- `required_quorum` en Voting — unidad pendiente §10.
- Tests dominio: cálculo quórum con participantes mock.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-10 | `voting.html` |
| HU-11 | backend job + feedback en detalle actividad |
