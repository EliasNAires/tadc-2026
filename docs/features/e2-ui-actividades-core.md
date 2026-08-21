# Feature: UI actividades — explorar, crear, detalle, join

- **ID:** F-010
- **Entrega:** 2
- **Estado:** lista
- **Casos de uso:** `BuscarActividades`, `CrearActividad`, `ConfigurarReglasClimaticas`, `ConfigurarAnticipacionAlerta`, `ConfigurarPoliticaReprogramacion`, `SumarseAActividad`, `BajarseDeActividad`, `ConsultarPronosticoActividad` (HU-01–07)
- **ADR relacionados:** ADR-010, ADR-013, ADR-014, ADR-015, ADR-016

## Descripción

Implementar en React las pantallas core de actividades consumiendo API de E1: login, registro, explorar con filtros, creación unificada (mapa), detalle con clima y join por link. Alineado a brandbook PlanCast y FEDs 012–015.

## Alcance

### Incluye
- `/login` — username + password → `POST /auth/login` (layout auth split)
- `/register` — perfil + password → `POST /auth/register` (sin campo admin; `admin: false`)
- `/` — explorar + filtros tipo/ubicación/fecha → `GET /activities`
- `/activities/new` — formulario en grupos (datos, ubicación con mapa, clima, reprogramación) → `POST /activities` (FED-015)
- `/activities/:externalId` — detalle, pronóstico, join/leave, link invitar, banner votación si aplica
- `/activities/:externalId/join` — landing invitación → login/register (FED-006)
- Badges de estado (FED-004)
- Navbar: Mis Actividades · Explorar · Notificaciones · Admin solo si JWT `admin === true`; username → popover Salir (FED-014)

### No incluye
- Mis actividades / calendario (F-015)
- Pantalla de votación (F-013)
- Bandeja de notificaciones (F-014)
- Pantalla admin stats (F-017)

### Pendiente UI (wireframe)
- Estados loading / error / empty en explorar y flujos core
- UI de paginación en explorar (API ya tiene `page`/`size` en F-006)
- Badges de veredicto climático y estado `UNAVAILABLE` en detalle (F-008)

## Criterios de aceptación

- [ ] Flujo register/login → explorar → crear → detalle navegable con API E1
- [ ] Registro nunca envía ni muestra opción admin
- [ ] Header oculta enlace Admin si `admin` es false
- [ ] Join desde link ofrece login y registro
- [ ] Crear actividad: ubicación por lugar o mapa; lat/lng no visibles al usuario
- [ ] UI responsive mínimo (mobile-friendly)

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | F-002, F-005–F-008 |
| Auth | Bearer en pantallas autenticadas |
| Capa | — (consumidor) |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/login`, `/register`, `/`, `/activities/new`, `/activities/:externalId`, `/activities/:externalId/join` |
| Componentes | `LoginPage`, `RegisterPage`, `ActivityListPage`, `ActivityCreatePage` (mapa), `ActivityDetailPage`, `JoinPage`, `StatusBadge`, `WeatherPanel`, `UserMenu` |
| API consumida | auth login/register, activities CRUD, participants, weather |

## Modelo de datos (desnormalizado)

Formularios mapean a documento `activities` embebido (reglas + política); lat/lng derivados del mapa.

## Dependencias

- **Features:** F-009, F-002, F-005, F-006, F-007, F-008
- **Pendientes arquitectura:** PROPUESTA → CONFIRMADA (§10)

## Notas técnicas

- Wireframes: `login.html`, `register.html`, `index.html`, `activity-create.html`, `activity-detail.html`, `activity-join.html`.
- FEDs: 004, 005, 006, 012–015.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-01–04 | `activity-create.html` → `/activities/new` |
| HU-05 | `index.html` → `/` |
| HU-06 | `activity-detail.html`, `activity-join.html` |
| HU-07 | `activity-detail.html` — WeatherPanel |
