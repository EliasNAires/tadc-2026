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
- Generación de `id` interno + `external_id` UUID al crear
- Índice en memoria para `activities.participants.user_id` (consulta HU-12)
- Perfil Spring `@Profile("memory")` activo por defecto en E1

### No incluye
- Adaptador MongoDB real (F-011, ADR-017)
- Transacciones distribuidas
- Persistencia entre reinicios

## Criterios de aceptación

- [ ] CRUD básico por puerto funciona en tests unitarios
- [ ] `findByExternalId` en todos los agregados expuestos por API
- [ ] `findActivitiesByParticipantUserId` retorna actividades donde el usuario está en `participants[]`
- [ ] Cambiar perfil a `nosql` no compila si falta bean — documentar con `@ConditionalOnProperty`
- [ ] FK internas usan `id`; tests verifican que API nunca expone `id` crudo salvo diseño explícito

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | — |
| Auth | — |
| Capa | infrastructure (adapters memory) |
| Puertos | ver lista arriba |
| Scheduler | no |
| Colección(es) | `users`, `activities`, `votings`, `votes`, `notifications`, `weather_observations` |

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

- Preparar mappers dominio ↔ documento desde E1 para facilitar F-012.
- Tests de concurrencia básica en join activity (optimistic o lock en application layer).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | — |
