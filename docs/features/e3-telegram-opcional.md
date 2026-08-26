# Feature: Integración Telegram (promoción)

- **ID:** F-018
- **Entrega:** 3
- **Estado:** Draft
- **Casos de uso:** canal conversacional — ADR-006
- **ADR relacionados:** ADR-006, ADR-014, ADR-033

## Descripción

Bot Telegram que consume la **misma API REST** que la UI: sesión JWT, buscar actividades, sumarse, consultar clima y recibir notificaciones vía canal Telegram (ADR-033) en el puerto de notificaciones.

## Alcance

### Incluye
- Bot con webhook o long polling
- Flujos mínimos: `/start`, identificar perfil (phone vía contact o input), buscar, join
- Adaptador `TelegramNotificationChannel` implementando puerto F-014
- Documentación de setup token bot

### No incluye
- Paridad completa con UI web (votación compleja puede ser link a web)
- Pagos / inline keyboards avanzados

## Criterios de aceptación

- [ ] Usuario vincula teléfono y obtiene JWT vía backend
- [ ] Listado de actividades accesible desde bot
- [ ] Join actividad funciona vía API
- [ ] Al menos un tipo de notificación llega por Telegram
- [ ] Misma regla de negocio que UI (sin lógica duplicada en bot)

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | existentes + `POST /api/telegram/webhook` *(si se usa webhook)* |
| Auth | JWT en llamadas a la API de negocio; webhook sin JWT de usuario |
| Capa | infra (TelegramAdapter, TelegramChannel) |
| Puertos | `NotificationChannel`, cliente HTTP interno a API |
| Scheduler | usa Notificador existente |
| Colección(es) | — |

## Contratos API

El bot **reutiliza** los contratos de F-002, F-006, F-007, F-008, F-014. El único endpoint nuevo es el webhook (alternativa: long polling, sin HTTP propio).

### `POST /api/telegram/webhook`

| | |
|--|--|
| **JWT** | no (secreto de Telegram, p. ej. header `X-Telegram-Bot-Api-Secret-Token`) |
| **Request** | body Update JSON de Telegram; header de secreto del bot |
| **Response 200** | `{}` o vacío (Telegram exige 2xx rápido) |
| **Errores** | 401 secreto inválido; 400 payload inválido |

## Casos de uso (Given / When / Then)

### TelegramWebhook — happy

**Given** header de secreto válido y Update JSON de Telegram
**When** `POST /api/telegram/webhook`
**Then** 2xx rápido; el bot usa los mismos contratos REST (login, actividades, notificaciones)

### TelegramWebhook_secretoInvalido — error

**Given** secreto incorrecto
**When** POST webhook
**Then** 401

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — (canal alternativo) |
| Componentes | — |
| API consumida | mismos endpoints E1/E2 |

## Modelo de datos (desnormalizado)

Sin cambios de modelo.

## Dependencias

- **Features:** F-002, F-006, F-007, F-014, F-016
- **Pendientes arquitectura:** —

## Notas técnicas

- Consigna: obligatorio para **promoción**, no necesariamente para aprobación base.
- Estado **borrador** hasta priorizar entrega 3.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-05–07, HU-13 | flujos conversacionales Telegram |
