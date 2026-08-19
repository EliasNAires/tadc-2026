# Feature: Adaptador NoSQL desnormalizado

- **ID:** F-011
- **Entrega:** 2
- **Estado:** lista
- **Casos de uso:** *(infraestructura persistencia)*
- **ADR relacionados:** ADR-002, ADR-013

## Descripción

Reemplazar adaptadores en memoria por implementación NoSQL (MongoDB u otro document store) respetando mismos puertos. Colecciones y documentos según DER desnormalizado; índice multikey obligatorio en `activities.participants.user_id`.

## Alcance

### Incluye
- Perfil `@Profile("nosql")` con conexión configurable
- Mappers documento ↔ dominio para las 6 colecciones
- Índices: UK `external_id`, UK `phone`/`username`/`email` en users, multikey `participants.user_id`
- Migración docker-compose: servicio DB + variables entorno
- Tests de integración con Testcontainers *(recomendado)*

### No incluye
- Cambios en casos de uso o API
- Sharding / réplicas

## Criterios de aceptación

- [ ] Mismos tests de aplicación pasan con perfil `nosql`
- [ ] `findActivitiesByParticipantUserId` usa índice multikey
- [ ] Documentos `activities` incluyen arrays embebidos sin colecciones hijas
- [ ] Switch memoria ↔ nosql solo por configuración
- [ ] Datos sobreviven reinicio del contenedor

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | sin cambio |
| Auth | — |
| Capa | infrastructure (nosql adapters) |
| Puertos | mismos que F-003 |
| Scheduler | no |
| Colección(es) | todas DER-B |

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — |
| API consumida | — |

## Modelo de datos (desnormalizado)

Implementación literal de [`der-denormalized.md`](../arquitecture/diagrams/der-denormalized.md).

## Dependencias

- **Features:** F-003, F-001
- **Pendientes arquitectura:** elección motor NoSQL concreto *(MongoDB asumido salvo ADR)*

## Notas técnicas

- No acoplar dominio al driver; mappers en infraestructura.
- Validar tamaño documento `participants[]` acotado por `max_participants`.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-12 | soporte índice participantes |
