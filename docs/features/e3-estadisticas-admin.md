# Feature: Estadísticas de administración

- **ID:** F-017
- **Entrega:** 3
- **Estado:** Draft
- **Casos de uso:** `ObtenerEstadisticas` (HU-14)
- **ADR relacionados:** ADR-014, ADR-015

## Descripción

Panel admin con métricas agregadas: actividades por estado, usuarios, notificaciones, uso de API clima vía `weatherObservations`. Requiere un usuario con **`role: ADMIN`** (authority `ROLE_ADMIN`, resuelta desde base en cada request — ADR-038, ADR-041).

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
- ~~Cards / métricas de **consultas clima** y **notificaciones**~~ *(incluidas en wireframe 2026-08-31)*

### Pendiente implementación
- Pantalla React `/admin` consumiendo `GET /api/admin/statistics`

## Criterios de aceptación

- [ ] Usuario con `role: USER` → 403 `ADMIN_REQUIRED`
- [ ] Usuario con `role: ADMIN` → 200 con payload de métricas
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
| **JWT** | sí — usuario con **`role: ADMIN`** |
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

- Wireframe: `admin-stats.html` (FED-008) — resumen, por estado, clima y notificaciones.
- Seed dev: insertar un usuario con `role: "ADMIN"` directamente en BD.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-14 | `admin-stats.html` |
