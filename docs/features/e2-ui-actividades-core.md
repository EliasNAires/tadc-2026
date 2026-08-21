# Feature: UI actividades — explorar, crear, detalle, join

- **ID:** F-010
- **Entrega:** 2
- **Estado:** lista
- **Casos de uso:** `BuscarActividades`, `CrearActividad`, `ConfigurarReglasClimaticas`, `ConfigurarAnticipacionAlerta`, `ConfigurarPoliticaReprogramacion`, `SumarseAActividad`, `BajarseDeActividad`, `ConsultarPronosticoActividad` (HU-01–07)
- **ADR relacionados:** ADR-010, ADR-013, ADR-014, ADR-015

## Descripción

Implementar en React las pantallas core de actividades consumiendo API de E1: login, registro, listado con filtros, creación unificada, detalle con clima y join por link.

## Alcance

### Incluye
- `/login` — username + password → `POST /auth/login`
- `/register` — perfil + password → `POST /auth/register` (sin campo admin; `admin: false`)
- `/` — listado + filtros → `GET /activities`
- `/activities/new` — formulario crear → `POST /activities`
- `/activities/:externalId` — detalle, pronóstico, join/leave, link invitar
- `/activities/:externalId/join` — landing invitación → login/register
- Badges de estado (FED-004)
- Nav Admin visible solo si JWT `admin === true`
- Estados loading/error vacíos

### No incluye
- Mis actividades (F-015)
- Votación (F-013)
- Notificaciones (F-014)
- Pantalla admin stats (F-017)

## Criterios de aceptación

- [ ] Flujo register/login → explorar → crear → detalle navegable con API E1
- [ ] Registro nunca envía ni muestra opción admin
- [ ] Header oculta enlace Admin si `admin` es false
- [ ] Join desde link ofrece login y registro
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
| Componentes | `LoginPage`, `RegisterPage`, `ActivityListPage`, `ActivityCreatePage`, `ActivityDetailPage`, `JoinPage`, `StatusBadge`, `WeatherPanel` |
| API consumida | auth login/register, activities CRUD, participants, weather |

## Modelo de datos (desnormalizado)

Formularios mapean a documento `activities` embebido (reglas + política).

## Dependencias

- **Features:** F-009, F-002, F-005, F-006, F-007, F-008
- **Pendientes arquitectura:** PROPUESTA → CONFIRMADA (§10)

## Notas técnicas

- Wireframes: `login.html`, `register.html`, resto en `docs/frontend/design/`.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-01–04 | `activity-create.html` → `/activities/new` |
| HU-05 | `index.html` → `/` |
| HU-06 | `activity-detail.html`, `activity-join.html` |
| HU-07 | `activity-detail.html` — WeatherPanel |
