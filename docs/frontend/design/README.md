# Propuesta de frontend — 404 Sol not found

HTML estático navegable que anticipa la implementación productiva en **React + Vite + shadcn/ui** (ADR-010), con autenticación JWT vía login y registro (ADR-014, ADR-015, ADR-016).

## Cómo ver la propuesta

Abrir cualquier `.html` en el navegador desde esta carpeta. Punto de entrada recomendado:

1. [`register.html`](register.html) — alta de usuario (`admin: false`, contraseña hasheada)
2. [`login.html`](login.html) — sesión con `username` + `password`
3. [`index.html`](index.html) — explorar actividades

## Mapa de pantallas

| Archivo | Propósito | Casos de uso / ADR |
|---------|-----------|-------------------|
| [`login.html`](login.html) | Login con usuario y contraseña | ADR-016 |
| [`register.html`](register.html) | Registro con password; siempre no-admin | ADR-016 |
| [`index.html`](index.html) | Listado y búsqueda de actividades | HU-05 BuscarActividades |
| [`activity-detail.html`](activity-detail.html) | Detalle, clima, sumarse/bajarse, link invitación | HU-05, HU-06, HU-07 |
| [`activity-join.html`](activity-join.html) | Landing de invitación por link | HU-06 |
| [`activity-create.html`](activity-create.html) | Crear actividad + reglas embebidas | HU-01–04 |
| [`my-activities.html`](my-activities.html) | Actividades del usuario | HU-12 |
| [`voting.html`](voting.html) | Alternativas y registro de voto | HU-09–11 |
| [`notifications.html`](notifications.html) | Bandeja de eventos | HU-13 |
| [`admin-stats.html`](admin-stats.html) | Panel estadísticas (solo `admin: true`) | HU-14 |

## Flujo de navegación

```mermaid
flowchart TD
  register[register.html] --> index[index.html]
  login[login.html] --> index
  index --> detail[activity-detail.html]
  index --> create[activity-create.html]
  index --> myact[my-activities.html]
  join[activity-join.html] --> login
  join --> register
  join --> detail
  detail --> voting[voting.html]
  myact --> detail
  myact --> voting
  nav[Header nav] --> notifications[notifications.html]
  nav --> admin[admin-stats.html]
  create --> detail
```

## Estilos

- [`styles/main.css`](styles/main.css) — tokens CSS inspirados en shadcn/ui (colores, badges de estado, cards, formularios).

## Decisiones de interfaz

Ver [`../frontend-decisions.md`](../frontend-decisions.md) (FED-001 en adelante).

## Notas para implementación React

- Guardar JWT en memoria o `localStorage`; adjuntar `Authorization: Bearer` en cada request.
- Claim `admin` (boolean): ocultar nav Admin si `admin !== true`.
- Rutas sugeridas: `/login`, `/register`, `/`, `/activities/new`, `/activities/:externalId`, `/activities/:externalId/join`, `/me/activities`, `/votings/:externalId`, `/me/notifications`, `/admin/stats`.
