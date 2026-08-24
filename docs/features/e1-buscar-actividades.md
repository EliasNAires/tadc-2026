# Feature: Buscar actividades

- **ID:** F-006
- **Entrega:** 1
- **Estado:** lista
- **Casos de uso:** `BuscarActividades` (HU-05)
- **ADR relacionados:** ADR-008, ADR-013

## Descripción

Listado paginado de actividades con filtros opcionales (tipo, ubicación, fecha). Endpoint público o autenticado según decisión de producto — **JWT recomendado** para consistencia; listado puede ser público con datos limitados.

## Alcance

### Incluye
- `GET /api/activities` con query params: `type`, `location`, `date`, `page`, `size`
- Respuesta con resumen: título, `externalId`, `scheduledAt`, `locationName`, status, conteo participantes
- Orden por fecha ascendente por defecto

### No incluye
- Búsqueda full-text avanzada
- Filtro por estado del clima
- Mapa geográfico

## Criterios de aceptación

- [ ] Sin filtros devuelve listado paginado de actividades no canceladas *(o todas — documentar)*
- [ ] Filtro por `activityType` reduce resultados correctamente
- [ ] Filtro por fecha (día calendario de `scheduledAt`) funciona
- [ ] Cada ítem expone `externalId` y badge-compatible `status`
- [ ] Respuesta vacía → 200 con array vacío, no 404

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/activities` |
| Auth | JWT *(recomendado)* o público — documentar en OpenAPI |
| Capa | application (SearchActivitiesQuery), infra (ActivityRepository) |
| Puertos | `ActivityRepository.findByCriteria` |
| Scheduler | no |
| Colección(es) | `activities` — lectura |

## Contratos API

### `GET /api/activities`

| | |
|--|--|
| **JWT** | sí (recomendado; listado público opcional — documentar en OpenAPI si se habilita) |
| **Request** | query opcional: `type`, `location`, `date` (día ISO de `scheduledAt`), `page` (default 0), `size` (default 20); header Bearer |
| **Response 200** | `{ "items": [ { "externalId", "title", "scheduledAt", "locationName", "status", "participantsCount", "maxParticipants" } ], "page", "size", "total" }` — `items` vacío si no hay resultados (no 404) |
| **Errores** | 401 si JWT requerido y falta; 400 query inválida |

Orden default: `scheduledAt` ascendente.

## Casos de uso (Given / When / Then)

### BuscarActividades — happy

**Given** actividades persistidas (algunas canceladas según regla documentada)
**When** `GET /api/activities` con JWT y sin filtros
**Then** 200; `items` paginado; orden `scheduledAt` asc; cada ítem tiene `externalId` y `status`

### BuscarActividades_filtroTipo — happy

**Given** actividades de distintos `activityType`
**When** `GET /api/activities?type=...`
**Then** 200 solo del tipo pedido

### BuscarActividades_vacio — happy

**Given** ningún resultado para los filtros
**When** `GET /api/activities?...`
**Then** 200 `{ "items": [], "page", "size", "total": 0 }` (no 404)

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/` |
| Componentes | Filtros + lista (`ActivityList`, badges estado); botón Buscar |
| API consumida | `GET /api/activities?...` |

### Pendiente UI (wireframe)
- Controles de paginación (`page`/`size`)
- Estado vacío / sin resultados

## Modelo de datos (desnormalizado)

Lectura de `activities`; conteo `participants.length` para cupo.

## Dependencias

- **Features:** F-005, F-004
- **Pendientes arquitectura:** —

## Notas técnicas

- Wireframe: `index.html` (FED-003, FED-004).
- En MongoDB E2: índices en `activityType`, `scheduledAt`, `locationName`.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-05 | `index.html` |
