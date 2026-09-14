# Feature: Buscar actividades

- **ID:** F-006
- **Entrega:** 1
- **Estado:** Done
- **Casos de uso:** `BuscarActividades` (HU-05)
- **ADR relacionados:** ADR-008, ADR-013, ADR-036

## Descripción

Listado paginado y autenticado de actividades disponibles con filtros opcionales por tipo, ubicación y fecha.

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

- [x] Sin filtros devuelve actividades en estado `PROPUESTA`, `CONFIRMADA` o `REPROGRAMADA`; excluye `CANCELADA` y `FINALIZADA`
- [x] Filtro por `activityType` reduce resultados correctamente (comparación exacta sobre el catálogo cerrado `AIRE_LIBRE` \| `TECHADA` \| `MIXTA`, ADR-036)
- [x] Filtro por fecha compara el día calendario UTC de `scheduledAt`
- [x] Filtro por ubicación compara `locationName` por coincidencia parcial sin distinguir mayúsculas/minúsculas
- [x] Cada ítem expone `externalId` y badge-compatible `status`
- [x] Respuesta vacía → 200 con array vacío, no 404
- [ ] `ActivitySummaryResponse` expone `activityType` y `organizerUsername` (hoy no vienen; `ActivityCard` ya tiene las props listas pero quedan sin mostrar) — **coordinar con F-015**, que tiene el mismo hueco en `MyActivityItemResponse`; resolver los dos listados juntos para no dejarlos inconsistentes entre sí

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/activities` |
| Auth | JWT requerido |
| Capa | application (SearchActivitiesQuery), infra (ActivityRepository) |
| Puertos | `ActivityRepository.findByCriteria` |
| Scheduler | no |
| Colección(es) | `activities` — lectura |

## Contratos API

### `GET /api/activities`

| | |
|--|--|
| **JWT** | sí, requerido |
| **Request** | query opcional: `type` (uno de `AIRE_LIBRE` \| `TECHADA` \| `MIXTA`, ADR-036), `location`, `date` (día ISO interpretado en UTC sobre `scheduledAt`), `page` (default 0), `size` (default 20); header Bearer |
| **Response 200** | `{ "items": [ { "externalId", "title", "scheduledAt", "locationName", "status", "participantsCount", "maxParticipants" } ], "page", "size", "total" }` — `items` vacío si no hay resultados (no 404) |
| **Errores** | 401 si falta o es inválido el JWT; 400 query inválida |

Orden default: `scheduledAt` ascendente.

## Casos de uso (Given / When / Then)

### BuscarActividades — happy

**Given** actividades persistidas en estados activos y terminales
**When** `GET /api/activities` con JWT y sin filtros
**Then** 200; incluye solo `PROPUESTA`, `CONFIRMADA` y `REPROGRAMADA`; `items` paginado; orden `scheduledAt` asc; cada ítem tiene `externalId` y `status`

### BuscarActividades_filtroTipo — happy

**Given** actividades de distintos `activityType`
**When** `GET /api/activities?type=...`
**Then** 200 solo del tipo pedido

### BuscarActividades_vacio — happy

**Given** ningún resultado para los filtros
**When** `GET /api/activities?...`
**Then** 200 `{ "items": [], "page", "size", "total": 0 }` (no 404)

### BuscarActividades_sinJwt — error

**Given** una request sin `Authorization`
**When** `GET /api/activities`
**Then** 401

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/` |
| Componentes | Filtros por pills de tipo + ubicación/fecha (`ExplorePage`), lista de `ActivityCard`, paginación Anterior / Siguiente (FED-029); botón Buscar |
| API consumida | `GET /api/activities?...` |

### Pendiente UI (React)
- Estado vacío / sin resultados: resuelto, tanto en el mock como en `ExplorePage.tsx` (`"No hay actividades para esos filtros."`).

## Modelo de datos (desnormalizado)

Lectura de `activities`; conteo `participants.length` para cupo.

## Dependencias

- **Features:** F-005, F-004
- **Pendientes arquitectura:** —
- **Pendiente cross-feature:** agregar `activityType`/`organizerUsername` a `ActivitySummaryResponse` (F-006) y a `MyActivityItemResponse` (F-015) — a coordinar con quien tenga F-015, ver CA y Notas técnicas

## Notas técnicas

- Wireframe: `index.html` (FED-003, FED-004).
- `location` se normaliza con `trim` y se compara parcialmente contra `locationName` sin distinguir mayúsculas/minúsculas.
- `date` se compara con el día calendario UTC de `scheduledAt`.
- En MongoDB E2: índices en `activityType`, `scheduledAt`, `locationName`.
- `type` filtra sobre el catálogo cerrado de `activityType` (`AIRE_LIBRE` \| `TECHADA` \| `MIXTA`, ADR-036). Un valor fuera del catálogo no es un error de esta feature (F-006 es solo lectura/filtro): simplemente no matchea ninguna actividad y devuelve `items: []`, igual que cualquier otro filtro sin resultados — la validación del catálogo vive en la creación (F-005).
- 2026-08-29: agregados tests de `ActivityFeaturesControllerTest` que faltaban para los CA ya tildados: filtro `location`, filtro `date`, paginación real (`page`/`size`) y 400 por query inválida.
- 2026-09-14: implementada la paginación real en `ExplorePage.tsx` (FED-029) — botones Anterior/Siguiente cableados a `page`/`size`, ocultos si el resultado entra en una sola página, mismo patrón ya usado en Admin usuarios.
- 2026-09-14 (revisión): `ActivitySummaryResponse` no incluye `activityType` ni `organizerUsername` — `ActivityCard` (componente compartido con F-015) ya tiene las props listas para mostrarlos (pill de tipo, "Organizado por…") pero nunca los recibe en Explorar; no rompe nada, solo quedan sin mostrarse. `MyActivityItemResponse` (F-015) tiene el mismo hueco — quedó como CA sin tildar arriba, a resolver coordinado entre F-006 y F-015 (mismo mapper/criterio en los dos DTOs para no dejarlos inconsistentes).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-05 | `index.html` |
