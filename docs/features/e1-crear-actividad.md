# Feature: Crear actividad (reglas embebidas)

- **ID:** F-005
- **Entrega:** 1
- **Estado:** lista
- **Casos de uso:** `CrearActividad`, `ConfigurarReglasClimaticas`, `ConfigurarAnticipacionAlerta`, `ConfigurarPoliticaReprogramacion` (HU-01–04)
- **ADR relacionados:** ADR-008, ADR-012, ADR-013, ADR-014

## Descripción

Endpoint para crear actividad con reglas climáticas, anticipación de alerta y política de reprogramación embebidas en un único documento `activities`. Organizador = `sub` del JWT. Estado inicial `PROPUESTA`.

## Alcance

### Incluye
- `POST /api/activities` con JWT
- Validaciones: título, tipo, ubicación, `scheduled_at`, min/max participantes
- Campos embebidos: `max_rain_probability`, temperaturas, viento, `warning_anticipation`, `max_days_after`, `allowed_from`/`allowed_to`
- `organizer_id` desde JWT; generación `external_id`
- `participants[]` inicial vacío o con organizador *(definir en implementación — incluir organizador como participante recomendado)*

### No incluye
- Edición parcial de reglas (`PUT .../weather-rules` — extensión E2)
- Transición PROPUESTA → CONFIRMADA *(pendiente §10)*
- UI React (F-010)

## Criterios de aceptación

- [ ] POST autenticado crea actividad con status `PROPUESTA` y UUID en respuesta
- [ ] Sin JWT → 401
- [ ] `max_participants` < `min_participants` → 400
- [ ] Reglas climáticas y política persistidas en el mismo documento (memoria)
- [ ] `GET /api/activities/{external_id}` devuelve actividad creada con reglas embebidas
- [ ] OpenAPI actualizado (F-004)

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `POST /api/activities`, `GET /api/activities/{external_id}` |
| Auth | JWT requerido |
| Capa | application (CreateActivityUseCase), domain (Activity aggregate), infra (ActivityRepository) |
| Puertos | `ActivityRepository`, `Clock` |
| Scheduler | no |
| Colección(es) | `activities` — insert completo |

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/new` |
| Componentes | Formulario en grupos (FED-015): datos, ubicación (mapa Leaflet/CARTO o equivalente React), clima, reprogramación; lat/lng ocultos |
| API consumida | `POST /api/activities` — Bearer |

## Modelo de datos (desnormalizado)

Documento `activities` según DER-B: campos de WeatherRule y ReschedulingPolicy a nivel raíz; `participants[]` como JSON embebido.

## Dependencias

- **Features:** F-002, F-003
- **Pendientes arquitectura:** evento PROPUESTA → CONFIRMADA (§10 Actividades)

## Notas técnicas

- Alinear formulario con `activity-create.html` (FED-005, FED-015).
- Tests dominio: validación rangos climáticos sin infraestructura.
- `scheduled_at` en UTC o zona configurable; documentar en API.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-01 | `activity-create.html` — datos generales |
| HU-02 | `activity-create.html` — reglas climáticas |
| HU-03 | `activity-create.html` — anticipación alerta |
| HU-04 | `activity-create.html` — política reprogramación |
