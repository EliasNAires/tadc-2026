# Feature: Estadísticas de administración

- **ID:** F-017
- **Entrega:** 3
- **Estado:** Draft
- **Casos de uso:** `ObtenerEstadisticas` (HU-14)
- **ADR relacionados:** ADR-014, ADR-015

## Descripción

Panel admin con métricas agregadas: actividades por estado, usuarios, notificaciones, uso de API clima vía `weatherObservations`. Requiere JWT con claim **`admin: true`**.

## Alcance

### Incluye
- `GET /api/admin/statistics` — guard `admin == true` en JWT
- Agregaciones sobre colecciones existentes
- Pantalla React `/admin/stats` (nav visible solo si `admin`)
- Métricas: totales, por status, reprogramaciones recientes, observaciones clima, notificaciones *(consigna §3.15)*

### No incluye
- UI para promover usuarios a admin
- Dashboards tiempo real
- Export CSV

### Pendiente UI (wireframe)
- Cards / métricas de **consultas clima** (`weatherObservations`) y **notificaciones** en `admin-stats.html` (hoy solo totales, activas, usuarios, reprogramadas y breakdown por estado)

## Criterios de aceptación

- [ ] Usuario con `admin: false` en JWT → 403
- [ ] Usuario con `admin: true` en JWT → 200 con payload de métricas
- [ ] Conteos coherentes con datos seed/test (incluye clima y notificaciones)
- [ ] Nav Admin oculto para usuarios no admin
- [ ] OpenAPI documenta endpoint y requirement `admin`

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/admin/statistics` |
| Auth | JWT; validar claim booleano `admin` |
| Capa | application (StatisticsQuery), infra (aggregations) |
| Puertos | repositorios lectura |
| Scheduler | no |
| Colección(es) | `activities`, `users`, `notifications`, `weatherObservations` |

## Contratos API

### `GET /api/admin/statistics`

| | |
|--|--|
| **JWT** | sí — claim **`admin: true`** |
| **Request** | sin query/body |
| **Response 200** | `{ "activitiesTotal", "activitiesActiveToday", "usersTotal", "rescheduledLast7d", "byStatus": { "PROPUESTA", "CONFIRMADA", "REPROGRAMADA", "CANCELADA", "FINALIZADA" }, "weatherObservationsTotal", "notificationsTotal" }` |
| **Errores** | 401; 403 si `admin` es false |

## Casos de uso (Given / When / Then)

### ObtenerEstadisticas_admin — happy

**Given** JWT con `admin` `true` y datos seed
**When** `GET /api/admin/statistics`
**Then** 200 camelCase (`activitiesTotal`, `byStatus`, `weatherObservationsTotal`, …)

### ObtenerEstadisticas_noAdmin — error

**Given** JWT con `admin` `false`
**When** GET admin/statistics
**Then** 403

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/admin/stats` |
| Componentes | `AdminStatsPage`, `StatCard`, grids |
| API consumida | `GET /api/admin/statistics` |

## Modelo de datos (desnormalizado)

Agregaciones read-only; `users.admin` fuente de verdad para acceso.

## Dependencias

- **Features:** F-002, F-011, F-012, F-014, F-009
- **Pendientes arquitectura:** —

## Notas técnicas

- Wireframe parcial: `admin-stats.html` (FED-008); completar métricas clima y notificaciones.
- Seed dev: insertar un usuario con `admin: true` directamente en BD.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-14 | `admin-stats.html` |
