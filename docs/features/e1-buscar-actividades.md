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
- Respuesta con resumen: título, `external_id`, `scheduled_at`, `location_name`, status, conteo participantes
- Orden por fecha ascendente por defecto

### No incluye
- Búsqueda full-text avanzada
- Filtro por estado del clima
- Mapa geográfico

## Criterios de aceptación

- [ ] Sin filtros devuelve listado paginado de actividades no canceladas *(o todas — documentar)*
- [ ] Filtro por `activity_type` reduce resultados correctamente
- [ ] Filtro por fecha (día calendario de `scheduled_at`) funciona
- [ ] Cada ítem expone `external_id` y badge-compatible `status`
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
- En MongoDB E2: índices en `activity_type`, `scheduled_at`, `location_name`.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-05 | `index.html` |
