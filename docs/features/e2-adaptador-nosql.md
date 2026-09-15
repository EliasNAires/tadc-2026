# Feature: Adaptador MongoDB (DER desnormalizado)

- **ID:** F-011
- **Entrega:** 2
- **Estado:** Done
- **Casos de uso:** *(infraestructura persistencia)*
- **ADR relacionados:** ADR-002, ADR-013, ADR-017, ADR-021

## Descripción

Adaptador **MongoDB** de los mismos puertos que F-003. Colecciones según DER desnormalizado; índice multikey obligatorio en `activities.participants.userId`.

**Estado actual:** MongoDB es la **única** persistencia. No hay switch `plancast.persistence` ni adaptadores in-memory.

## Alcance

### Incluye
- Adaptadores MongoDB siempre activos; URI `MONGODB_URI` / `spring.mongodb.uri`
- Mappers documento ↔ dominio para las 6 colecciones
- Índices: UK `externalId`, UK `phone`/`username`/`email` en `users`, multikey `participants.userId`
- Migración docker-compose: servicio `mongo` + variables de entorno
- Tests de integración obligatorios con Testcontainers Mongo

### No incluye
- Cambios en casos de uso o API
- Sharding / réplicas / Atlas-specific features (salvo E3 si aplica)

## Criterios de aceptación

- [x] Tests de aplicación e integración corren contra MongoDB (Testcontainers)
- [x] `findActivitiesByParticipantUserId` usa índice multikey
- [x] Documentos `activities` incluyen arrays embebidos sin colecciones hijas
- [x] Un bean Mongo por puerto de persistencia
- [ ] Datos sobreviven reinicio del contenedor Mongo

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

**Given** Testcontainers Mongo
**When** save + `findByExternalId` de una actividad con `participants[]`
**Then** el documento sobrevive; campos camelCase; un bean por puerto

### FindByParticipant_multikey — happy

**Given** actividades con participantes embebidos
**When** `findActivitiesByParticipantUserId`
**Then** resultados correctos (índice `participants.userId`)

### UnBeanPorPuerto — happy

**Given** el contexto de Spring
**When** arranca la aplicación
**Then** hay exactamente un adaptador Mongo por puerto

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

- Persistencia: solo MongoDB (F-011). Tests de integración con Testcontainers.
- No acoplar dominio al driver Mongo; mappers en infraestructura.
- Validar tamaño documento `participants[]` acotado por `maxParticipants`.
- `id` interno: `ObjectId`; API sigue usando `externalId` UUID.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-12 | soporte índice participantes |
