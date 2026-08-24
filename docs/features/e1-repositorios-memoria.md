# Feature: Repositorios en memoria

- **ID:** F-003
- **Entrega:** 1
- **Estado:** lista
- **Casos de uso:** *(infraestructura persistencia)*
- **ADR relacionados:** ADR-002, ADR-008, ADR-013

## Descripción

Implementar adaptadores en memoria para todas las colecciones del DER desnormalizado, detrás de puertos de dominio/aplicación intercambiables. Misma interfaz que usará el adaptador MongoDB en E2.

## Alcance

### Incluye
- Puertos: `UserRepository`, `ActivityRepository`, `VotingRepository`, `VoteRepository`, `NotificationRepository`, `WeatherObservationRepository`
- Implementaciones in-memory con `ConcurrentHashMap` o equivalente
- Generación de `id` interno + `externalId` UUID al crear
- Índice en memoria para `activities.participants.userId` (consulta HU-12)
- Adaptadores anotados con `@ConditionalOnProperty(name = "plancast.persistence", havingValue = "memory", matchIfMissing = true)`

### No incluye
- Adaptador MongoDB real (F-011, ADR-017)
- Transacciones distribuidas
- Persistencia entre reinicios

## Criterios de aceptación

- [ ] CRUD básico por puerto funciona en tests unitarios
- [ ] `findByExternalId` en todos los agregados expuestos por API
- [ ] `findActivitiesByParticipantUserId` retorna actividades donde el usuario está en `participants[]`
- [ ] Con `plancast.persistence=memory` (default) hay un bean por puerto; no hay beans Mongo
- [ ] Casos de uso dependen solo de puertos; no hay `if` memoria/Mongo en aplicación/dominio
- [ ] FK internas usan `id`; tests verifican que API nunca expone `id` crudo salvo diseño explícito

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | — |
| Auth | — |
| Capa | infrastructure (adapters memory) |
| Puertos | ver lista arriba |
| Scheduler | no |
| Colección(es) | `users`, `activities`, `votings`, `votes`, `notifications`, `weatherObservations` |

## Contratos API

Sin endpoints HTTP.

## Casos de uso (Given / When / Then)

### SaveAndFindByExternalId — happy

**Given** un `Activity` nuevo
**When** `ActivityRepository.save` y luego `findByExternalId`
**Then** se recupera el agregado; tiene `id` interno y `externalId` UUID distintos

### FindActivitiesByParticipantUserId — happy

**Given** una actividad con `participants[]` que incluye `userId` U
**When** `findActivitiesByParticipantUserId(U)`
**Then** esa actividad está en el resultado

### PersistenceSwitch_memory — happy

**Given** `plancast.persistence=memory` (default)
**When** arranca el contexto
**Then** hay exactamente un bean por puerto; no hay adaptadores Mongo

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — |
| API consumida | — |

## Modelo de datos (desnormalizado)

Según [`der-denormalized.md`](../arquitecture/diagrams/der-denormalized.md): reglas climáticas y `participants[]` embebidos en `activities`; `options[]` en `votings`.

## Dependencias

- **Features:** F-001
- **Pendientes arquitectura:** —

## Notas técnicas

- **Switch persistencia:** puertos/adaptadores (ADR-001) + Strategy. Un puerto (`ActivityRepository`, etc.); dos implementaciones. Spring inyecta **un** bean según `plancast.persistence` (`memory` | `mongodb`).
- No usar `@Profile("memory")` para esto: el perfil `dev` (F-001) es de entorno y debe poder combinarse con Mongo.
- `application.properties`: `plancast.persistence=memory` (E1).
- Preparar mappers dominio ↔ documento desde E1 para facilitar F-011.
- Tests de concurrencia básica en join activity (optimistic o lock en application layer).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | — |
