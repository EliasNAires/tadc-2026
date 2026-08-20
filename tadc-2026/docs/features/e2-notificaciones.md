# Feature: Notificaciones y worker Notificador

- **ID:** F-014
- **Entrega:** 2
- **Estado:** lista
- **Casos de uso:** `NotificarEventoActividad`, entrega de HU-08 (HU-13)
- **ADR relacionados:** ADR-011, ADR-006

## Descripción

Persistir notificaciones en `notifications` ante eventos de ciclo de vida (clima desfavorable, votación abierta, confirmación, reprogramación, cancelación). Worker `@Scheduled` entrega por canal UI (in-app); preparar puerto para Telegram (E3).

## Alcance

### Incluye
- Modelo `Notification`: tipo, payload, `user_id`, leída/no leída
- Emisión desde casos de uso (monitor, cierre votación, join opcional)
- `GET /api/users/me/notifications` — JWT
- `PATCH .../notifications/{external_id}/read`
- `NotificationDeliveryJob` — marca entregadas *(in-app = inmediato)*
- Puerto `NotificationChannel` con implementación in-app

### No incluye
- Push móvil
- Telegram producción (F-018)
- Email

## Criterios de aceptación

- [ ] Clima desfavorable genera notificación para cada participante
- [ ] Apertura votación notifica participantes
- [ ] Reprogramación/cancelación notifica participantes
- [ ] Listado ordenado por fecha descendente
- [ ] Marcar leída persiste estado
- [ ] No duplicar notificación idéntica (idempotencia)

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/users/me/notifications`, `PATCH .../{external_id}/read` |
| Auth | JWT; `me` = `sub` del token |
| Capa | application, scheduler (Notificador), infra (InAppChannel) |
| Puertos | `NotificationRepository`, `NotificationChannel` |
| Scheduler | **sí** — entrega/reintentos si canal externo |
| Colección(es) | `notifications` |

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/me/notifications` |
| Componentes | `NotificationsPage`, `NotificationItem`, badge unread en header |
| API consumida | GET/PATCH notifications |

## Modelo de datos (desnormalizado)

Documentos `notifications` separados; referencia `activity_id` / `voting_id` internos.

## Dependencias

- **Features:** F-012, F-013, F-002, F-011
- **Pendientes arquitectura:** canales, confirmación entrega (§10 Notificaciones)

## Notas técnicas

- Wireframe: `notifications.html`.
- ADR-006: Telegram consume misma API — canal es adaptador.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-08 | notificación WEATHER_WARNING |
| HU-13 | `notifications.html` |
