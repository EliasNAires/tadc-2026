# Propuesta de frontend — PlanCast

HTML estático navegable según [`../brandbook.md`](../brandbook.md). Logos: [`../brand/logo.png`](../brand/logo.png) (auth), [`../brand/logo-navbar.png`](../brand/logo-navbar.png) (navbar).

## Cómo ver la propuesta

1. [`login.html`](login.html) / [`register.html`](register.html) — auth con panel de marca
2. Tras “enviar” → [`my-activities.html`](my-activities.html) — calendario + Crear actividad
3. Navegación: Mis Actividades · Explorar · Notificaciones (+ Admin si corresponde); username abre popover de cuenta.

## Mapa de pantallas

| Archivo | Propósito |
|---------|-----------|
| [`login.html`](login.html) | Login (sidebar marca + formulario) |
| [`register.html`](register.html) | Registro (mismo layout) |
| [`my-activities.html`](my-activities.html) | Calendario de mis actividades |
| [`index.html`](index.html) | Explorar / buscar |
| [`activity-create.html`](activity-create.html) | Crear actividad |
| [`activity-detail.html`](activity-detail.html) | Detalle, clima, sumarse |
| [`activity-join.html`](activity-join.html) | Landing de invitación |
| [`voting.html`](voting.html) | Votación de alternativas |
| [`notifications.html`](notifications.html) | Bandeja de avisos |
| [`admin-stats.html`](admin-stats.html) | Estadísticas (enlace Admin en nav solo para admin) |

Navbar: logo | Mis Actividades · Explorar · Notificaciones · Admin? | username → popover (cerrar sesión).

```mermaid
flowchart TD
  login[login.html] --> cal[my-activities.html]
  register[register.html] --> cal
  cal --> create[activity-create.html]
  cal --> explore[index.html]
  cal --> notif[notifications.html]
  explore --> detail[activity-detail.html]
  detail --> voting[voting.html]
  join[activity-join.html] --> login
  join --> register
```

## Marca

Ver brandbook: navy `#001840`, blue `#0078F0`, logos en `docs/frontend/brand/`.
