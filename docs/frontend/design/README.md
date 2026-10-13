# Propuesta de frontend — PlanCast

HTML estático navegable según [`../brandbook.md`](../brandbook.md). Logos: [`../brand/logo.png`](../brand/logo.png) (auth), [`../brand/logo-navbar.png`](../brand/logo-navbar.png) (navbar).

**Alineación:** desde FED-027 estos wireframes reflejan la SPA React en `tadc-2026-frontend/src/` (no al revés).

## Cómo ver la propuesta

1. [`login.html`](login.html) / [`register.html`](register.html) — auth con panel de marca (email + password)
2. Tras “enviar” → [`my-activities.html`](my-activities.html) — **listado** de actividades + Crear actividad
3. Navegación: Mis Actividades · Explorar · Notificaciones (+ Admin si corresponde); username abre popover de cuenta.

## Mapa de pantallas

| Archivo | Propósito | Equivalente React |
|---------|-----------|-------------------|
| [`login.html`](login.html) | Login (sidebar marca + formulario) | `/login` |
| [`register.html`](register.html) | Registro (mismo layout) | `/signup` |
| [`my-activities.html`](my-activities.html) | Listado de mis actividades (filtros rol + estado + paginación) | `/me/activities` |
| [`index.html`](index.html) | Explorar / buscar con pills, grid y paginación | `/` |
| [`activity-create.html`](activity-create.html) | Crear actividad (mapa Leaflet click-only) | `/activities/new` |
| [`activity-detail.html`](activity-detail.html) | Detalle, clima, plazos, votación; editar si organiza o administra | `/activities/:id` |
| [`activity-join.html`](activity-join.html) | Landing de invitación | `/activities/:id/join` |
| [`voting.html`](voting.html) | Votación de alternativas; agregar alternativa si organiza y la votación está abierta | `/votings/:id` |
| [`notifications.html`](notifications.html) | Bandeja (stub mínimo, como React hoy) | `/me/notifications` |
| [`admin-stats.html`](admin-stats.html) | Panel admin: métricas agregadas (F-017) | `/admin` *(React pendiente)* |
| [`admin-users.html`](admin-users.html) | Panel admin: asignar/quitar administradores (F-019) | `/admin/users` *(React pendiente)* |

Navbar: logo | Mis Actividades · Explorar · Notificaciones · **Admin** | username → popover (cerrar sesión).

En la SPA, el enlace **Admin** solo se muestra si el usuario tiene rol administrador (FED-014). En los wireframes estáticos aparece en todas las pantallas autenticadas para poder navegar al mock de admin.

```mermaid
flowchart TD
  login[login.html] --> list[my-activities.html]
  register[register.html] --> list
  list --> create[activity-create.html]
  list --> admin[admin-stats.html]
  admin --> adminUsers[admin-users.html]
  list --> explore[index.html]
  list --> notif[notifications.html]
  explore --> detail[activity-detail.html]
  detail --> voting[voting.html]
  join[activity-join.html] --> login
  join --> register
```

## Marca

Ver brandbook: navy `#001840`, blue `#0078F0`, logos en `docs/frontend/brand/`.
