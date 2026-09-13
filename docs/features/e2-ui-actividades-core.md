# Feature: UI actividades — explorar, crear, detalle, join

- **ID:** F-010
- **Entrega:** 2
- **Estado:** Draft
- **Casos de uso:** `BuscarActividades`, `CrearActividad`, `ConfigurarReglasClimaticas`, `ConfigurarAnticipacionAlerta`, `ConfigurarPoliticaReprogramacion`, `SumarseAActividad`, `BajarseDeActividad`, `ConsultarPronosticoActividad`, `CancelarActividad` (HU-01–07)
- **ADR relacionados:** ADR-010, ADR-013, ADR-014, ADR-015, ADR-021, ADR-024, ADR-027, ADR-031, ADR-034

## Descripción

Implementar en React las pantallas core de actividades consumiendo API de E1: login, registro, explorar con filtros, creación unificada (mapa → lat/lng obligatorias), detalle con clima, join/leave con plazos y cancelación del organizador. Alineado a brandbook PlanCast y FEDs 012–015.

## Alcance

### Incluye
- `/login` — email + password → `POST /api/auth/login` (layout auth split; ADR-027)
- `/register` — email + password → `POST /api/auth/signup` (sin campo de rol; `role: USER`) — ADR-039
- `/` — explorar + filtros tipo/ubicación/fecha → `GET /api/activities`
- `/activities/new` — formulario: datos, ubicación/mapa Leaflet (click → Nominatim reverse → `locationName` + coords ocultas), clima, `warningAnticipation`, plazos `joinClosesHoursBefore`/`leaveClosesHoursBefore`, cierre votación y quórum → `POST /api/activities` (FED-015, FED-026, ADR-019, ADR-031)
- `/activities/:externalId` — detalle, pronóstico, join/leave, cancelar (organizador), link invitar, banner votación si aplica
- `/activities/:externalId/join` — landing invitación → login/register (FED-006)
- Badges de estado (FED-004)
- Navbar: Mis Actividades · Explorar · Notificaciones · Admin solo si el JWT trae `role: ADMIN` (ADR-040); username → popover Salir (FED-014). El menú completo se oculta sin sesión.
- Guarda de rutas (`RequireAuth`): las pantallas protegidas exigen sesión antes de renderizar y conservan el destino en `?redirect`. Pública: la landing de invitación.

### No incluye
- Mis actividades / listado (F-015)
- Pantalla de votación (F-013)
- Bandeja de notificaciones (F-014)
- Pantalla admin stats (F-017)

### Pendiente UI (wireframe)
- Estados loading / error / empty en explorar y flujos core *(React: carga básica; wireframe con datos mock estáticos)*
- Badges de veredicto climático 3 estados y `UNAVAILABLE` en detalle *(parcial en wireframe FED-020/FED-027)*
- Acción **cancelar actividad** (organizador) en detalle *(React: implementada; falta bloque en HTML wireframe)*
- Bandeja de notificaciones completa FED-016 *(wireframe y React: stub mínimo hasta UI F-014)*

## Criterios de aceptación

- [x] Flujo register/login → explorar → crear → detalle navegable con API E1
- [x] Registro nunca envía ni muestra opción admin
- [x] Header oculta enlace Admin si el `role` del JWT no es `ADMIN`
- [x] Join desde link ofrece login y registro
- [x] Crear actividad: ubicación solo por click en mapa Leaflet; reverse geocoding Nominatim para `locationName`; lat/lng no visibles (FED-026)
- [x] Crear envía `votingClosesHoursBefore` y `requiredQuorum` (ADR-019)
- [x] UI responsive mínimo (mobile-friendly)

## Observaciones de la revisión

Hallazgos de la revisión de F-010. Los tres primeros ya están corregidos en `tadc-2026-frontend`; los tres últimos quedan abiertos.

**Corregido**

- Las pantallas protegidas se renderizaban sin sesión; el rebote llegaba recién con el 401 de la API, vía `window.location`, perdiendo lo ya cargado (p. ej. el formulario de crear actividad). Se agregó `RequireAuth`.
- El navbar mostraba Mis Actividades, Explorar y Notificaciones a visitantes sin cuenta, que sólo podían rebotar al login. El logo apuntaba siempre a `/me/activities`.
- La landing de invitación mostraba copy técnico (`Join cierra Nh antes · Leave Nh antes`) en la primera pantalla que ve un invitado sin cuenta.

**Abierto**

- `/register` envía `phone`, pero `SignupRequest` sólo acepta `email` y `password`: el dato se descarta en silencio. El equipo decidió **no modificarlo en esta entrega**; revisar cuando exista endpoint de perfil.
- El frontend **no tiene tests** (sin Vitest ni script `test`), contra el RNF de testabilidad de la consigna. Excede el alcance de F-010: definir con el equipo.
- Existe `AdminUsersPage` bajo `/admin/users`, no contemplada en F-017 (sólo estadísticas). Confirmar alcance y documentarlo donde corresponda.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | F-002, F-005–F-008 |
| Auth | Bearer en pantallas autenticadas |
| Capa | — (consumidor) |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Contratos API

Reutiliza contratos de F-002 y F-005–F-008 (bodies camelCase).

## Casos de uso (Given / When / Then)

### UiLoginExplorarCrear — happy

**Given** API E1 arriba y usuario registrado
**When** login → explorar → crear actividad (mapa) → detalle
**Then** navegación completa; crear envía `votingClosesHoursBefore` y `requiredQuorum`; lat/lng no visibles

### UiRegister_sinAdmin — happy

**Given** pantalla `/register`
**When** el usuario completa el form
**Then** el body **no** incluye `admin`; no hay control admin en UI

### UiNavAdminOculto — happy

**Given** JWT con `role` distinto de `ADMIN`
**When** se renderiza el header
**Then** no se muestra el enlace Admin

### UiRutaProtegidaSinSesion — error

**Given** no hay sesión
**When** se navega a una ruta protegida (p. ej. `/activities/new`)
**Then** se redirige a `/login?redirect=…` **antes** de renderizar la pantalla; tras el login se vuelve al destino original

### UiJoinLink — happy

**Given** `/activities/:externalId/join` sin sesión
**When** el invitado quiere sumarse
**Then** se ofrece login y registro

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/login`, `/register`, `/`, `/activities/new`, `/activities/:externalId`, `/activities/:externalId/join` |
| Componentes | `LoginPage`, `RegisterPage`, `ExplorePage`, `CreateActivityPage` (`LocationMapPicker` + Nominatim), `ActivityDetailPage`, `JoinActivityPage`, `StatusBadge`, Weather panel en detalle, menú usuario en `Header` |
| API consumida | `/api/auth/**`, `/api/activities/**`, `/api/activities/{externalId}/participants/**`, `/api/activities/{externalId}/weather` |

## Modelo de datos (desnormalizado)

Formularios mapean a documento `activities` embebido (reglas + política); lat/lng derivados del mapa.

## Dependencias

- **Features:** F-009, F-002, F-005, F-006, F-007, F-008
- **Pendientes arquitectura:** —

## Notas técnicas

- Wireframes: `login.html`, `register.html`, `index.html`, `activity-create.html`, `activity-detail.html`, `activity-join.html`.
- FEDs: 004, 005, 006, 012–015.
- SPA: `tadc-2026-frontend` — pantallas core implementadas contra API E1; Pendiente UI wireframe permanece (polish empty/loading, badges clima). Paginación de explorar: wireframe FED-029; React sigue en `page=0`.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-01–04 | `activity-create.html` → `/activities/new` |
| HU-05 | `index.html` → `/` |
| HU-06 | `activity-detail.html`, `activity-join.html` |
| HU-07 | `activity-detail.html` — WeatherPanel |
