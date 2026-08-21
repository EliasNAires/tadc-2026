# Feature: Adaptador MongoDB (DER desnormalizado)

- **ID:** F-011
- **Entrega:** 2
- **Estado:** lista
- **Casos de uso:** *(infraestructura persistencia)*
- **ADR relacionados:** ADR-002, ADR-013, ADR-017

## Descripción

Reemplazar adaptadores en memoria por implementación **MongoDB** respetando los mismos puertos. Colecciones y documentos según DER desnormalizado; índice multikey obligatorio en `activities.participants.user_id`.

## Alcance

### Incluye
- Perfil Spring (p. ej. `@Profile("mongodb")`) con URI configurable (`MONGODB_URI` / spring.data.mongodb)
- Mappers documento ↔ dominio para las 6 colecciones
- Índices: UK `external_id`, UK `phone`/`username`/`email` en `users`, multikey `participants.user_id`
- Migración docker-compose: servicio `mongo` + variables de entorno
- Tests de integración con Testcontainers Mongo *(recomendado)*

### No incluye
- Cambios en casos de uso o API
- Sharding / réplicas / Atlas-specific features (salvo E3 si aplica)

## Criterios de aceptación

- [ ] Mismos tests de aplicación pasan con perfil `mongodb`
- [ ] `findActivitiesByParticipantUserId` usa índice multikey
- [ ] Documentos `activities` incluyen arrays embebidos sin colecciones hijas
- [ ] Switch memoria ↔ mongodb solo por configuración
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

- No acoplar dominio al driver Mongo; mappers en infraestructura.
- Validar tamaño documento `participants[]` acotado por `max_participants`.
- `id` interno: `ObjectId` (o string); API sigue usando `external_id` UUID.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-12 | soporte índice participantes |
