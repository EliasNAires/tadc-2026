# Feature: Estadísticas de administración

- **ID:** F-017
- **Entrega:** 3
- **Estado:** Done
- **Casos de uso:** `ObtenerEstadisticas` (HU-14)
- **ADR relacionados:** ADR-006, ADR-014, ADR-028, ADR-038, ADR-040, ADR-041, ADR-047

## Descripción

Panel restringido para usuarios con **`role: ADMIN`** en base de datos. Expone métricas agregadas de uso de la plataforma (consigna §3.15): actividades creadas y por estado, actividades activas hoy, usuarios registrados, reprogramaciones recientes, consultas al servicio de clima (`weatherObservations`) y notificaciones emitidas.

El guard de `/api/admin/**` ya existe (F-002); esta feature **reemplaza el stub** `{ "status": "ok" }` por agregaciones reales y agrega la pantalla React alineada al wireframe `admin-stats.html` (FED-008, FED-027).

## Alcance

### Incluye
- `GET /api/admin/statistics` — JWT + authority `ROLE_ADMIN` (rol resuelto desde repositorio en cada request, ADR-041; no se confía en el claim `role` del token)
- Servicio de aplicación + DTO de respuesta camelCase
- Agregaciones read-only sobre `activities`, `users`, `notifications`, `weatherObservations`
- En MongoDB: preferir **Aggregation Framework** (`$match`, `$group`, `$count`) en el adaptador (ADR-028)
- Pantalla React **`/admin`** — enlace **Admin** en navbar solo si `user.role === 'ADMIN'` (ya en `Header.tsx`; falta ruta y página)
- Wireframe de referencia: `docs/frontend/design/admin-stats.html` — resumen, desglose por estado, clima y notificaciones

### No incluye
- Gestión de roles de administrador (F-019)
- Dashboards en tiempo real, websockets ni auto-refresh
- Export CSV / PDF
- Métrica separada “canceladas por clima” (no hay flag dedicado en el modelo; quedan en `byStatus.CANCELADA` y en el historial de votaciones/monitor)
- Gráficos interactivos (solo cards y listas como el wireframe)

## Criterios de aceptación

- [x] `GET /api/admin/statistics` sin JWT → 401 `AUTHENTICATION_REQUIRED`
- [x] JWT de usuario con `role: USER` en BD → 403 `ADMIN_REQUIRED`
- [x] JWT de usuario con `role: ADMIN` en BD → 200 con payload completo camelCase
- [x] `activitiesTotal` = total de documentos en `activities`
- [x] `byStatus` incluye las cinco claves `PROPUESTA`, `CONFIRMADA`, `REPROGRAMADA`, `CANCELADA`, `FINALIZADA` (valor `0` si no hay)
- [x] `activitiesActiveToday` = actividades con `scheduledAt` en el **día calendario UTC actual** y `status` ∉ `{ CANCELADA, FINALIZADA }`
- [x] `activitiesActiveToday` usa el día calendario actual de Buenos Aires (`America/Argentina/Buenos_Aires`), no el día UTC: a las 22:00 de Buenos Aires cuenta las actividades de ese día, no las del día siguiente (ADR-047)
- [x] `rescheduledLast7d` = actividades con `status: REPROGRAMADA` y `updatedAt` ≥ instante UTC de hace 7 días
- [x] `usersTotal`, `weatherObservationsTotal`, `weatherObservationsCached`, `weatherByProvider`, `notificationsTotal` = conteos de sus colecciones (caché = total − suma de proveedores)
- [x] Conteos coherentes con datos de prueba (`scripts/seed-demo-data.ps1` + promoción admin en Mongo)
- [x] OpenAPI documenta el endpoint, el schema de respuesta y 401/403
- [x] Ruta `/admin` renderiza métricas; usuario no admin no ve enlace Admin y recibe 403 si accede por URL directa
- [x] Estados loading y error en la UI (mensaje amigable, sin detalles técnicos — FED-018)

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/admin/statistics` |
| Auth | JWT obligatorio; `SecurityConfig`: `/api/admin/**` → `hasRole("ADMIN")` (authority desde `User.role` en BD, ADR-038, ADR-041) |
| Capa | application (`AdminStatisticsService`), api (`AdminController` + `AdminStatisticsResponse`), infra (agregaciones Mongo) |
| Puertos | `ActivityRepository`, `UserRepository`, `NotificationRepository`, `WeatherObservationRepository` — métodos de conteo/agregación de solo lectura |
| Scheduler | no |
| Colección(es) | `activities`, `users`, `notifications`, `weatherObservations` |

**Estado actual (E2):** `AdminController.statistics()` devuelve stub `{ "status": "ok" }`. F-017 lo reemplaza.

## Contratos API

### `GET /api/admin/statistics`

| | |
|--|--|
| **JWT** | sí — usuario con **`role: ADMIN`** resuelto desde repositorio |
| **Request** | sin query ni body |
| **Response 200** | ver ejemplo abajo |
| **Errores** | 401 `AUTHENTICATION_REQUIRED`; 403 `ADMIN_REQUIRED` |

**Response 200 (ejemplo):**

```json
{
  "activitiesTotal": 142,
  "activitiesActiveToday": 38,
  "usersTotal": 891,
  "rescheduledLast7d": 12,
  "byStatus": {
    "PROPUESTA": 45,
    "CONFIRMADA": 67,
    "REPROGRAMADA": 18,
    "CANCELADA": 8,
    "FINALIZADA": 4
  },
  "weatherObservationsTotal": 2847,
  "weatherObservationsCached": 780,
  "weatherByProvider": {
    "OPEN_METEO": 1900,
    "OPENWEATHERMAP": 120,
    "VISUALCROSSING": 47
  },
  "notificationsTotal": 1203
}
```

| Campo | Tipo | Definición |
|-------|------|------------|
| `activitiesTotal` | number | `count(activities)` |
| `activitiesActiveToday` | number | `scheduledAt` en día UTC actual y `status` no cancelada ni finalizada |
| `usersTotal` | number | `count(users)` |
| `rescheduledLast7d` | number | `status = REPROGRAMADA` y `updatedAt` en ventana móvil de 7 días UTC |
| `byStatus` | object | Conteo por cada valor de `Activity.status` |
| `weatherObservationsTotal` | number | `count(weatherObservations)` — consultas persistidas por monitor y bajo demanda (F-012, F-008) |
| `weatherObservationsCached` | number | `weatherObservationsTotal − sum(weatherByProvider)` — hits de caché (y observaciones sin `source`) |
| `weatherByProvider` | object | Conteos `OPEN_METEO`, `OPENWEATHERMAP`, `VISUALCROSSING`, `LEGACY` (siempre presentes; 0 si no hay) |
| `notificationsTotal` | number | `count(notifications)` — avisos generados (F-014) |

## Casos de uso (Given / When / Then)

### ObtenerEstadisticas_sinJwt — error

**Given** sin header `Authorization`  
**When** `GET /api/admin/statistics`  
**Then** 401 `AUTHENTICATION_REQUIRED`

### ObtenerEstadisticas_noAdmin — error

**Given** JWT válido de un usuario con `role: USER` en BD  
**When** `GET /api/admin/statistics`  
**Then** 403 `ADMIN_REQUIRED`; body `{ "code": "ADMIN_REQUIRED", "message": "Se requiere acceso de administrador." }`

### ObtenerEstadisticas_admin — happy

**Given** JWT válido de un usuario con `role: ADMIN` en BD; existen actividades en varios estados, usuarios, notificaciones y observaciones de clima  
**When** `GET /api/admin/statistics`  
**Then** 200; body con todos los campos del contrato; `byStatus` suma coherente con `activitiesTotal`; enteros ≥ 0

### ObtenerEstadisticas_coherenciaSeed — happy

**Given** datos cargados con `scripts/seed-demo-data.ps1` y admin promovido en Mongo  
**When** `GET /api/admin/statistics`  
**Then** `usersTotal` ≥ 4; `activitiesTotal` ≥ 8; demás conteos consistentes con el estado de la BD

### ObtenerEstadisticas_tokenAdminForged — error

**Given** JWT con claim `role: ADMIN` pero el usuario en BD tiene `role: USER` (ADR-041)  
**When** `GET /api/admin/statistics`  
**Then** 403 `ADMIN_REQUIRED`

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/admin` — registrar en `App.tsx` (ruta protegida; coherente con `Header.tsx`) |
| Componentes | `AdminStatsPage`; `AdminSubnav` compartido con F-019 (Estadísticas \| Usuarios); cards de resumen (4 métricas); lista `byStatus` con `StatusBadge`; columna derecha: notificaciones (1/3) y clima (2/3: total, caché, por proveedor) |
| API consumida | `GET /api/admin/statistics` — header `Authorization: Bearer` |
| Wireframe | `admin-stats.html` (FED-008, FED-027, FED-030) |

**Comportamiento UI:**

- Título “Administración”; aviso de panel restringido (como wireframe).
- Mapeo directo campo API → card (sin nombres de campo crudos en pantalla — FED-018).
- Si 403: mensaje “No tenés permisos para ver esta sección” y link a Mis actividades.
- Nav **Admin** visible solo si `isAdmin` (`AuthProvider`).

## Modelo de datos (desnormalizado)

Solo lectura; no modifica documentos.

| Colección | Uso en métricas |
|-----------|-----------------|
| `activities` | `activitiesTotal`, `activitiesActiveToday`, `rescheduledLast7d`, `byStatus` (`status`, `scheduledAt`, `updatedAt`) |
| `users` | `usersTotal`; acceso admin vía campo `role` (`USER` \| `ADMIN`) |
| `weatherObservations` | `weatherObservationsTotal`, `weatherObservationsCached`, `weatherByProvider` (`source`) |
| `notifications` | `notificationsTotal` |

El primer admin de un entorno vacío se crea por seed / `mongosh`. Los siguientes se asignan por F-019. No hay campo `admin` booleano (ADR-038).

## Dependencias

- **Features:** F-002 (guard admin), F-005/F-006 (actividades), F-011 (MongoDB / repos), F-012 (observaciones clima), F-014 (notificaciones), F-009 (shell React + navbar)
- **Pendientes arquitectura:** — (proveedor cloud sigue en F-016; no bloquea esta feature en local)

## Notas técnicas

- Tests: extender `AuthControllerTest` (guard admin) + test de integración con datos seed y assert de conteos.
- Repositorios: agregar métodos `count*()` o puerto `StatisticsRepository` si evita inflar cada repo; mantener agregaciones en infra (ADR-028).
- **Persistencia:** agregaciones Mongo (ADR-028); misma forma de respuesta en la API.
- Datos demo: `scripts/seed-demo-data.ps1` + promoción admin (`mongosh`); password por defecto `password123`.
- Wireframe y pantalla React alineados: clima total, caché y por proveedor (FED-030).
- 2026-10-13 (ADR-047, implementado): el "hoy" de `activitiesActiveToday` pasa a ser el día de Buenos Aires. En `AdminStatisticsService`, `now.atZone(ZoneOffset.UTC).toLocalDate()` pasa a `atZone` en `America/Argentina/Buenos_Aires`, con la constante `BusinessTime.ZONE` del dominio (ADR-047). El método del puerto `ActivityRepository` se renombró de `countActiveOnUtcDay` a `countActiveOnDay`, y `MongoActivityRepository` corta el día en esa zona. `rescheduledLast7d` no cambia: es una ventana de instantes, no un día de calendario. El contrato JSON no cambia. Tests: `AdminStatisticsServiceTest.activasHoyUsaElDiaDeBuenosAires` (02:00Z del 11/09 → cuenta el 10/09) y `MongoPersistenceSwitchTest.findByCriteriaYCountActiveOnDay_cortanElDiaEnBuenosAires`.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-14 | `admin-stats.html` → `/admin` (`AdminStatsPage`) |
