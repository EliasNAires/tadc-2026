# Feature: Mis actividades

- **ID:** F-015
- **Entrega:** 2
- **Estado:** lista
- **Casos de uso:** `ObtenerMisActividades` (HU-12)
- **ADR relacionados:** ADR-013

## Descripción

Listar actividades donde el usuario participa u organiza. Backend usa índice `participants.user_id` y filtro `organizer_id`. UI: calendario con rol, estado y señal de votación abierta (FED-017).

## Alcance

### Incluye
- `GET /api/users/me/activities` — JWT
- Query params: `filter=organizer|participant|all` *(capacidad contextual, no relacionado con `admin`)*
- Incluir actividades con votación abierta (link a votación)
- Pantalla React `/me/activities` — calendario; filtro Todas / Organizo / Participo; cada evento muestra rol, estado y “Votar” si hay votación abierta

### No incluye
- Edición de actividad
- Historial completo de estados
- Tabs de secciones Organizo / Participo (reemplazadas por filtro + meta en el chip)

## Criterios de aceptación

- [ ] Retorna actividades donde JWT `sub` es organizador
- [ ] Retorna actividades donde usuario está en `participants[]`
- [ ] Sin duplicados si organizador también participa
- [ ] Performance: usa índice multikey en MongoDB (F-011)
- [ ] UI muestra rol (Organizo/Participo), estado y enlace a votación si aplica

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/users/me/activities` |
| Auth | JWT |
| Capa | application (GetMyActivitiesQuery) |
| Puertos | `ActivityRepository` |
| Scheduler | no |
| Colección(es) | `activities` |

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/me/activities` |
| Componentes | `MyActivitiesPage` (calendario), filtro de rol, `CalEvent` con meta rol/estado/votar |
| API consumida | GET me/activities (`filter`) |

## Modelo de datos (desnormalizado)

Consulta por `organizer_id` + índice `participants.user_id`.

## Dependencias

- **Features:** F-007, F-011, F-009, F-013 (votaciones abiertas)
- **Pendientes arquitectura:** —

## Notas técnicas

- Wireframe: `my-activities.html` (FED-013, FED-017).
- Puede implementarse en backend E1 con repo memoria si índice ya existe (F-003).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-12 | `my-activities.html` |
