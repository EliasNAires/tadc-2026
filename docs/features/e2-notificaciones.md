# Feature: Notificaciones y worker Notificador

- **ID:** F-014
- **Entrega:** 2
- **Estado:** lista
- **Casos de uso:** `NotificarEventoActividad`, entrega de HU-08 (HU-13)
- **ADR relacionados:** ADR-011, ADR-006

## Descripción

Persistir notificaciones en `notifications` ante eventos de ciclo de vida (clima desfavorable, votación abierta, reprogramación, cancelación, actividad por empezar). Worker `@Scheduled` entrega por canal UI (in-app); preparar puerto para Telegram (E3).

## Alcance

### Incluye
- Modelo `Notification`: tipo, payload, `user_id`, leída/no leída
- Emisión desde casos de uso (monitor, cierre votación, recordatorios)
- `GET /api/users/me/notifications` — JWT; query `read=false|true` (default no leídas)
- `PATCH .../notifications/{external_id}/read` y/o marcado masivo de seleccionadas
- `NotificationDeliveryJob` — marca entregadas *(in-app = inmediato)*
- Puerto `NotificationChannel` con implementación in-app
- UI (FED-016): filtro No vistas / Vistas; checkbox por ítem; “Marcar como leídas”; CTAs por tipo

### No incluye
- Push móvil
- Telegram producción (F-018)
- Email

### Pendiente UI (wireframe)
- Badge de no leídas en el navbar / header

## Criterios de aceptación

- [ ] Clima desfavorable genera notificación para cada participante
- [ ] Apertura votación notifica participantes
- [ ] Reprogramación/cancelación notifica participantes
- [ ] Listado filtrable por leída/no leída; default no leídas
- [ ] Marcar leída (una o seleccionadas) persiste estado
- [ ] No duplicar notificación idéntica (idempotencia)
- [ ] CTAs: Ver actividad / Ir a votar / sin acción si cancelada

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/users/me/notifications`, `PATCH .../{external_id}/read` *(y opcional batch)* |
| Auth | JWT; `me` = `sub` del token |
| Capa | application, scheduler (Notificador), infra (InAppChannel) |
| Puertos | `NotificationRepository`, `NotificationChannel` |
| Scheduler | **sí** — entrega/reintentos si canal externo |
| Colección(es) | `notifications` |

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/me/notifications` |
| Componentes | `NotificationsPage`, `NotificationItem`, filtro leídas, selección + marcar leídas; **pendiente:** badge unread en header |
| API consumida | GET/PATCH notifications |

## Modelo de datos (desnormalizado)

Documentos `notifications` separados; referencia `activity_id` / `voting_id` internos.

## Dependencias

- **Features:** F-012, F-013, F-002, F-011
- **Pendientes arquitectura:** canales, confirmación entrega (§10 Notificaciones)

## Notas técnicas

- Wireframe: `notifications.html` (FED-016).
- ADR-006: Telegram consume misma API — canal es adaptador.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-08 | notificación WEATHER_WARNING / votación |
| HU-13 | `notifications.html` |
