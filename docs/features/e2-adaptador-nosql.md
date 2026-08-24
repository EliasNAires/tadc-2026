# Feature: Adaptador MongoDB (DER desnormalizado)

- **ID:** F-011
- **Entrega:** 2
- **Estado:** lista
- **Casos de uso:** *(infraestructura persistencia)*
- **ADR relacionados:** ADR-002, ADR-013, ADR-017, ADR-021

## Descripción

Adaptador **MongoDB** de los mismos puertos que F-003. No borra la memoria: E2+ corre con Mongo; memoria queda para tests/E1. Colecciones según DER desnormalizado; índice multikey obligatorio en `activities.participants.userId`.

## Alcance

### Incluye
- Adaptadores `@ConditionalOnProperty(name = "plancast.persistence", havingValue = "mongodb")`; URI `MONGODB_URI` / `spring.data.mongodb`
- Mappers documento ↔ dominio para las 6 colecciones
- Índices: UK `externalId`, UK `phone`/`username`/`email` en `users`, multikey `participants.userId`
- Migración docker-compose: servicio `mongo` + variables de entorno
- Tests de integración con Testcontainers Mongo *(recomendado)*

### No incluye
- Cambios en casos de uso o API
- Sharding / réplicas / Atlas-specific features (salvo E3 si aplica)

## Criterios de aceptación

- [ ] Mismos tests de aplicación pasan con `plancast.persistence=mongodb`
- [ ] `findActivitiesByParticipantUserId` usa índice multikey
- [ ] Documentos `activities` incluyen arrays embebidos sin colecciones hijas
- [ ] Switch memoria ↔ Mongo **solo** por `plancast.persistence` (un bean por puerto; fallar el arranque si hay 0 o 2)
- [ ] Datos sobreviven reinicio del contenedor Mongo
- [ ] Adaptadores in-memory siguen compilando y usables en tests / `persistence=memory`

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | sin cambio |
| Auth | — |
| Capa | infrastructure (MongoDB adapters / Spring Data MongoDB) |
| Puertos | mismos que F-003 |
| Scheduler | no |
| Colección(es) | todas DER-B en MongoDB |

## Contratos API

Sin endpoints HTTP. Mismos puertos que F-003.

## Casos de uso (Given / When / Then)

### SaveFind_mongodb — happy

**Given** `plancast.persistence=mongodb` y Testcontainers
**When** save + `findByExternalId` de una actividad con `participants[]`
**Then** el documento sobrevive; campos camelCase; un bean por puerto

### FindByParticipant_multikey — happy

**Given** actividades con participantes embebidos
**When** `findActivitiesByParticipantUserId`
**Then** resultados correctos (índice `participants.userId`)

### Switch_unBean — error

**Given** 0 o 2 adaptadores activos para el mismo puerto
**When** arranca el contexto
**Then** falla el arranque

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — |
| API consumida | — |

## Modelo de datos (desnormalizado)

Implementación literal de [`der-denormalized.md`](../arquitecture/diagrams/der-denormalized.md) sobre MongoDB (ADR-017).

## Dependencias

- **Features:** F-003, F-001
- **Pendientes arquitectura:** —

## Notas técnicas

- **Switch:** mismo patrón que F-003 (`plancast.persistence`). E2 compose / prod: `mongodb`. Tests rápidos: `memory`.
- No acoplar dominio al driver Mongo; mappers en infraestructura.
- Validar tamaño documento `participants[]` acotado por `maxParticipants`.
- `id` interno: `ObjectId` (o string); API sigue usando `externalId` UUID.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-12 | soporte índice participantes |
