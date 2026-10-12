# Feature: Notificaciones y worker Notificador

- **ID:** F-014
- **Entrega:** 2
- **Estado:** Done
- **Casos de uso:** `NotificarEventoActividad`, entrega de HU-08 (HU-13)
- **ADR relacionados:** ADR-011, ADR-006, ADR-033

## Descripción

Persistir notificaciones ante clima desfavorable, votación abierta, reprogramación, **actividad mantenida** (ADR-019), cancelación y actividad por empezar. Canales: **UI in-app** y **Telegram** (ADR-033). Mock: `notifications.html`.

## Alcance

### Incluye
- Modelo `Notification`: tipo, payload, `userId`, leída/no leída, `sentAt`
- Emisión desde casos de uso (monitor, cierre votación, recordatorios, cancelación manual)
- `GET /api/users/me/notifications` — JWT; query `read=false|true` (default no leídas)
- `GET /api/users/me/notifications/unread-count` — JWT; conteo de no leídas para badge en navbar
- `PATCH /api/users/me/notifications/{externalId}/read` y marcado masivo de seleccionadas mediante `POST /api/users/me/notifications/read`
- `NotificationDeliveryJob` — entrega in-app inmediata; Telegram vía adaptador (F-018)
- Puerto `NotificationChannel` con `InAppChannel` (E2) y `TelegramChannel` (E3)
- UI (FED-016): filtro No vistas / Vistas; checkbox por ítem; “Marcar como leídas”; CTAs por tipo

### No incluye
- Push móvil
- Email

## Criterios de aceptación

- [x] Clima desfavorable genera notificación para cada participante
- [x] Apertura votación notifica participantes
- [x] Reprogramación, **mantener fecha** o cancelación notifica participantes
- [x] Actividad próxima a empezar (1 hora antes) notifica participantes (`STARTING_SOON`)
- [x] Listado filtrable por leída/no leída; default no leídas
- [x] Conteo de no leídas para badge de navbar (`GET /api/users/me/notifications/unread-count`)
- [x] Marcar leída (una o seleccionadas) persiste estado
- [x] No duplicar notificación idéntica (idempotencia)
- [x] CTAs: Ver actividad / Ir a votar / sin acción si cancelada

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/users/me/notifications`, `GET /api/users/me/notifications/unread-count`, `PATCH /api/users/me/notifications/{externalId}/read`, `POST /api/users/me/notifications/read` |
| Auth | JWT; `me` = `sub` del token |
| Capa | application, scheduler (`ActivityReminderJob`, `NotificationDeliveryJob`), infra (`InAppChannel`; `TelegramChannel` en F-018) |
| Puertos | `NotificationRepository`, `NotificationChannel`, `ActivityRepository` |
| Scheduler | **sí** — `ActivityReminderJob` (recordatorio `STARTING_SOON` 1h antes, cada 5 min), `NotificationDeliveryJob` (entrega) |
| Colección(es) | `notifications`, `activities` |

## Contratos API

### `GET /api/users/me/notifications`

| | |
|--|--|
| **JWT** | sí — `me` = `sub` |
| **Request** | query `read` = `false` (default) \| `true`; header Bearer |
| **Response 200** | `{ "items": [ { "externalId", "type", "read", "createdAt", "activityExternalId", "votingExternalId", "title", "activityTitle", "cta": "VIEW_ACTIVITY" \| "VOTE" \| null } ] }` |
| **Errores** | 401 |

`type`: `STARTING_SOON`, `RESCHEDULED`, `MAINTAINED`, `CANCELLED`, `UNFAVORABLE_WEATHER`, `VOTING_OPENED`, `UPDATED` (edición de la actividad, F-020). CTA: Ver actividad / Ir a votar / sin acción si cancelada. `MAINTAINED` → Ver actividad.

### `GET /api/users/me/notifications/unread-count`

| | |
|--|--|
| **JWT** | sí — `me` = `sub` |
| **Request** | header Bearer; sin query ni body |
| **Response 200** | `{ "unreadCount": 3 }` |
| **Errores** | 401 |

### `PATCH /api/users/me/notifications/{externalId}/read`

| | |
|--|--|
| **JWT** | sí — solo dueño |
| **Request** | path `externalId`; body vacío |
| **Response 200** | `{ "externalId", "read": true }` |
| **Errores** | 401; 404 |

### `POST /api/users/me/notifications/read`

| | |
|--|--|
| **JWT** | sí |
| **Request** | body `{ "externalIds": ["uuid", "..."] }`; header Bearer |
| **Response 200** | `{ "updated": 2 }` |
| **Errores** | 401; 400 lista vacía |

## Casos de uso (Given / When / Then)

### ListarNoLeidas — happy

**Given** JWT y notificaciones mixtas leídas/no leídas
**When** `GET /api/users/me/notifications` (default `read=false`)
**Then** 200 solo no leídas; camelCase; `cta` según `type`

### ContarNoLeidas — happy

**Given** JWT y usuario con 2 notificaciones no leídas y 1 leída
**When** `GET /api/users/me/notifications/unread-count`
**Then** 200 `{ "unreadCount": 2 }`

### MarcarLeida — happy

**Given** una notificación del usuario
**When** `PATCH /api/users/me/notifications/{externalId}/read`
**Then** 200 `read` true

### NotificarClimaDesfavorable — happy

**Given** el monitor abre votación por clima
**When** se emite el evento de notificación
**Then** un documento por participante; idempotente si el job reintenta

### RecordatorioActividadPorEmpezar — happy

**Given** una actividad en estado CONFIRMADA o REPROGRAMADA con fecha de inicio dentro de los próximos 60 minutos
**When** el job `ActivityReminderJob` ejecuta su tick
**Then** se emite una notificación de tipo `STARTING_SOON` con `cta: "VIEW_ACTIVITY"` a cada participante; sucesivas ejecuciones son idempotentes

### RecordatorioActividadPorEmpezar — ignorarSiLejanaOCancelada

**Given** actividades en estado CANCELADA o con fecha de inicio a más de 1 hora en el futuro
**When** el job `ActivityReminderJob` ejecuta su tick
**Then** no se emite ninguna notificación de recordatorio

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/me/notifications` |
| Componentes | `NotificationsPage`, `NotificationItem`, filtro leídas, selección + marcar leídas, badge unread en header |
| API consumida | `GET /api/users/me/notifications`, `GET /api/users/me/notifications/unread-count`, `PATCH /api/users/me/notifications/{externalId}/read`, `POST /api/users/me/notifications/read` |

## Modelo de datos (desnormalizado)

Documentos `notifications` separados; referencia `activityId` / `votingId` internos.

## Dependencias

- **Features:** F-002, F-011. F-012 y F-013 son productores que dependen de este núcleo de notificaciones, no prerrequisitos de F-014.
- **Pendientes arquitectura:** — (canales ADR-033; proveedor cloud sigue en F-016)

## Notas técnicas

- Wireframe: `notifications.html` (FED-016) — ya existe en el mock.
- ADR-006 / ADR-033: Telegram consume misma API — canal es adaptador.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-08 | notificación WEATHER_WARNING / votación |
| HU-13 | `notifications.html` |
