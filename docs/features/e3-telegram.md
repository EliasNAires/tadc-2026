# Feature: Canal Telegram

- **ID:** F-018
- **Entrega:** 3
- **Estado:** Draft
- **Casos de uso:** `VincularSesionTelegram`, `BuscarActividades`, `SumarseAActividad`, `ConsultarPronosticoActividad`, `ObtenerMisActividades`, `NotificarEventoActividad` (HU-05, HU-06, HU-07, HU-12, HU-13)
- **ADR relacionados:** ADR-001, ADR-006, ADR-011, ADR-014, ADR-023, ADR-029, ADR-033

## Descripción

Canal conversacional PlanCast sobre **Telegram Bot API** ([core.telegram.org/bots](https://core.telegram.org/bots), [core.telegram.org/bots/api](https://core.telegram.org/bots/api)). El bot es un adaptador de presentación en el **mismo servicio** Spring Boot (ADR-011): recibe `Update` de Telegram y ejecuta los **mismos casos de uso** que los controllers REST. Ninguna regla de negocio vive en el bot (ADR-006).

El canal de notificaciones `TelegramChannel` (hoy stub en F-014) entrega avisos con `sendMessage` al `chat.id` vinculado. Telegram **no inicia** conversaciones: el usuario debe enviar `/start` antes de poder recibir mensajes ([bots: How Are Bots Different from Users](https://core.telegram.org/bots)).

API elegida: **Bot API** (HTTPS JSON a `https://api.telegram.org/bot<token>/<METHOD>`). Fuera de alcance: Telegram API / TDLib, Gateway API, Mini Apps, Widgets.

## Alcance

### Incluye
- Bot registrado en `@BotFather` (`/newbot`); token solo por env (`PLANCAST_TELEGRAM_BOT_TOKEN`)
- Recepción de updates, mutuamente excluyente según Bot API:
  - **Local (`dev`):** long polling `getUpdates` (`timeout` > 0; no usar short polling en runtime)
  - **Cloud / `prod`:** webhook `setWebhook` → `POST /api/telegram/webhook` con `secret_token` y header `X-Telegram-Bot-Api-Secret-Token`
- `allowed_updates`: `["message", "callback_query"]`
- Comandos privados (`setMyCommands` al arrancar si el bot está habilitado): `/start`, `/login`, `/logout`, `/buscar`, `/join`, `/clima`, `/mis`, `/ayuda`
- Vinculación: el usuario **ya tiene cuenta PlanCast** (signup web, F-002 / F-010). `/login` pide email y password en el chat privado y llama al caso de uso `LoginUser`; si las credenciales son válidas, persiste `telegramChatId` (= `Message.chat.id`, entero 64-bit)
- Tras vincular, los comandos resuelven el `User` por `telegramChatId` e invocan los servicios de aplicación (sin JWT en el chat; sin HTTP loopback al propio proceso)
- `/buscar` → `SearchActivitiesQuery` (F-006); cada ítem con `InlineKeyboardMarkup` (`callback_data` ≤ 64 bytes): `join:{externalId}`, `clima:{externalId}`
- `/join <externalId>` y callback `join:` → `JoinActivity` (F-007)
- `/clima <externalId>` y callback `clima:` → `ConsultarPronosticoActividad` (F-008)
- `/mis` → `GetMyActivitiesQuery` (F-015)
- `/logout` desvincula (`telegramChatId` = null)
- Deep link `/start join_<externalId>` (payload de `t.me/<bot>?start=join_<externalId>`) para el link de invitación en Telegram
- `TelegramChannel` real: `sendMessage` al `telegramChatId` del destinatario; `parse_mode` HTML; texto a partir de `Notification.type` / `title` de F-014
- Tras cada `callback_query`, llamar `answerCallbackQuery` (obligatorio en Bot API)
- Tests sin red: fake de Bot API (mismo patrón que `FakeWeatherProvider`)
- Documentar en el `README.md` del backend cómo obtener el token (`@BotFather`) y qué variables hay que configurar (local vs nube). El token **no** se commitea.

### No incluye
- TDLib, Telegram API (MTProto), Gateway API, Mini Apps, Payments, inline mode, grupos/canales (solo chat privado)
- Signup / recuperación de password / update de perfil por Telegram (siguen las exclusiones de F-002)
- Identificación por teléfono (`KeyboardButton.request_contact`): `User.phone` es opcional y **no único** (ADR-039)
- Crear actividad, votar, cancelar, estadísticas admin (el bot responde con link a la SPA cuando aplique, p. ej. votación abierta)
- Paridad completa con la UI web
- Servidor Bot API local (`telegram-bot-api`)

## Criterios de aceptación

- [ ] Sin `PLANCAST_TELEGRAM_BOT_TOKEN` en `dev`, el bot queda deshabilitado: no polling, webhook 404 o desactivado, `TelegramChannel` no llama a la red (equivalente al stub actual)
- [ ] En `prod`, si `plancast.telegram.enabled=true` y falta token o `secret_token` / URL de webhook → la aplicación **no arranca**
- [ ] `POST /api/telegram/webhook` sin header `X-Telegram-Bot-Api-Secret-Token` o con valor distinto al configurado → 401 `INVALID_TELEGRAM_SECRET`
- [ ] Webhook con secreto válido y `Update` JSON parseable → **2xx rápido** (Telegram reintenta si no es `2XY`); el comando se procesa después; fallos de negocio se responden con `sendMessage`, no con 5xx al webhook
- [ ] `getUpdates` y webhook no coexisten: en `polling` se llama `deleteWebhook` al arrancar; en `webhook` se llama `setWebhook` y **no** se invoca `getUpdates`
- [ ] `/start` en chat privado presenta los comandos; sin vínculo previo, `/buscar` / `/join` / `/clima` / `/mis` piden `/login`
- [ ] `/login` con email + password válidos (mismo contrato que F-002) vincula `telegramChatId` y confirma en el chat
- [ ] `/login` con credenciales inválidas → mensaje de error en el chat; **no** se persiste vínculo; no se distingue si falló el email o la password (misma regla que F-002)
- [ ] Un `telegramChatId` no puede quedar asociado a dos usuarios; un segundo `/login` en el mismo chat reemplaza el vínculo de ese chat (el usuario anterior pierde el canal Telegram)
- [ ] `/buscar` lista actividades con el mismo filtro default que `GET /api/activities` (F-006); resultado vacío → mensaje “no hay actividades”, no error
- [ ] Join vía comando o botón inline aplica las mismas reglas que F-007 (cupo, plazos, duplicado, cancelada, votación abierta, conflicto de horario); el chat muestra el `message` del catálogo de errores
- [ ] Pronóstico vía comando o botón muestra `evaluation` `ACCEPTABLE` | `UNFAVORABLE` | `UNAVAILABLE` (F-008); **sin** nombre de proveedor
- [ ] Con vínculo activo, una notificación persistida por F-014 llega por `sendMessage` al `chat.id`; `Notification.sentAt` se completa como hoy
- [ ] Usuario sin `telegramChatId`: `TelegramChannel.deliver` **no lanza** (skip); la entrega in-app de F-014 no falla por Telegram
- [ ] Updates de grupos, `edited_message` u otros tipos fuera de `allowed_updates` se ignoran
- [ ] Tras un callback, se invoca `answerCallbackQuery`
- [ ] DTO JSON de Telegram (snake_case de Bot API) no sale de `infrastructure`; el dominio no importa tipos del vendor (ADR-029)
- [ ] OpenAPI documenta `POST /api/telegram/webhook` (401 `INVALID_TELEGRAM_SECRET`, 400 `VALIDATION_ERROR`)
- [ ] El `README.md` del backend explica cómo crear el bot en `@BotFather`, copiar el token y configurar env (`PLANCAST_TELEGRAM_BOT_TOKEN`, modo polling/webhook, URL y secreto de webhook, URL pública de la SPA para links). Sin token en `dev` el bot queda apagado; no hay secretos en git.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `POST /api/telegram/webhook` — público respecto de JWT; autenticado con secreto de Telegram |
| Auth | Webhook: header `X-Telegram-Bot-Api-Secret-Token`. Comandos de negocio: usuario resuelto por `telegramChatId` → `User.id` (mismo lookup que el filtro JWT usa por `sub`) |
| Capa | api (`TelegramWebhookController`); application (`TelegramUpdateHandler` orquesta casos de uso existentes: `LoginUser`, `SearchActivitiesQuery`, `JoinActivity`, weather, `GetMyActivitiesQuery`); infra (`TelegramBotClient`, `TelegramPollingJob`, `TelegramWebhookRegistrar`, `TelegramChannel`) |
| Puertos | `TelegramBotGateway` (infra: HTTPS Bot API); `UserRepository` (leer/escribir `telegramChatId`); casos de uso ya existentes; `NotificationChannel` |
| Scheduler | **sí** — solo en modo `polling`: loop `getUpdates` (`timeout` 30 s). **No** es un worker de negocio; el Notificador sigue siendo el de F-014 |
| Colección(es) | `users` (`telegramChatId`); `notifications` (`sentAt`, vía F-014) |

**Estado actual (E2):** `TelegramChannel` es stub que solo loguea. F-018 lo reemplaza y agrega el bot.

**Configuración** (no commitear el token):

| Property | Env | Default |
|----------|-----|---------|
| `plancast.telegram.enabled` | — | `false` en `dev`; `true` en `prod` si hay token |
| `plancast.telegram.bot-token` | `PLANCAST_TELEGRAM_BOT_TOKEN` | vacío |
| `plancast.telegram.update-mode` | `PLANCAST_TELEGRAM_UPDATE_MODE` | `polling` (`dev`) / `webhook` (`prod`) |
| `plancast.telegram.webhook-url` | `PLANCAST_TELEGRAM_WEBHOOK_URL` | p. ej. `https://<host>/api/telegram/webhook` |
| `plancast.telegram.webhook-secret` | `PLANCAST_TELEGRAM_WEBHOOK_SECRET` | — (1–256 chars `[A-Za-z0-9_-]`, Bot API `secret_token`) |
| `plancast.public.spa-base-url` | `PLANCAST_PUBLIC_SPA_BASE_URL` | URL de la SPA para links de votar / ver actividad (p. ej. `http://localhost:5173` en local) |

Cliente HTTP: `RestClient` a `https://api.telegram.org/bot{token}/` (mismo estilo que los adapters de clima). Métodos: `getMe`, `getUpdates`, `setWebhook`, `deleteWebhook`, `sendMessage`, `answerCallbackQuery`, `setMyCommands`.

`SecurityConfig`: `POST /api/telegram/webhook` pública (como `/api/auth/**`). El controller valida el secreto **antes** de parsear lógica de negocio.

## Contratos API

El bot **reutiliza** los contratos de F-002, F-006, F-007, F-008, F-014 y F-015 **dentro del proceso**. El único endpoint HTTP nuevo hacia clientes externos es el webhook de Telegram.

### `POST /api/telegram/webhook`

| | |
|--|--|
| **JWT** | no |
| **Auth Telegram** | header `X-Telegram-Bot-Api-Secret-Token` = `plancast.telegram.webhook-secret` |
| **Request** | body JSON `Update` (Bot API, snake_case). Campos usados: `update_id`, `message.chat.id`, `message.chat.type`, `message.text`, `callback_query.id`, `callback_query.data`, `callback_query.message.chat.id` |
| **Response 200** | `{}` (Telegram exige 2xx; no hace falta body) |
| **Errores** | 401 `INVALID_TELEGRAM_SECRET`; 400 `VALIDATION_ERROR` (JSON no parseable) |

Webhook **no** está activo en modo `polling`. Si llega un POST con el bot en polling → 404 (ruta puede existir pero el modo la rechaza) o se deja de registrar `setWebhook`; en `dev` polling es el camino feliz.

**Ejemplo de `Update` (comando):**

```json
{
  "update_id": 1001,
  "message": {
    "message_id": 12,
    "date": 1773000000,
    "chat": { "id": 123456789, "type": "private" },
    "from": { "id": 123456789, "is_bot": false, "first_name": "Ana" },
    "text": "/buscar"
  }
}
```

**Ejemplo de `Update` (callback):**

```json
{
  "update_id": 1002,
  "callback_query": {
    "id": "cb-1",
    "from": { "id": 123456789, "is_bot": false, "first_name": "Ana" },
    "data": "join:3fa85f64-5717-4562-b3fc-2c963f66afa6",
    "message": {
      "message_id": 13,
      "date": 1773000001,
      "chat": { "id": 123456789, "type": "private" }
    }
  }
}
```

### Comandos del bot (no son REST)

Salida al usuario: `sendMessage` con `chat_id` = `Message.chat.id`, `parse_mode` HTML. Errores de negocio: el `message` del catálogo (`error_catalog.md`), no el `code` crudo. Copy recomendada en la sección siguiente (tono *vos*, alineado a la SPA).

| Comando | Caso de uso | Notas |
|---------|-------------|--------|
| `/start` | — | Bienvenida + lista de comandos. Payload `join_<uuid>` → preview de join (F-007 GET público) y botón Sumarme |
| `/login` | `LoginUser` (F-002) | Diálogo: pide email, luego password. No loguear la password |
| `/logout` | — | Borra `telegramChatId` de ese usuario |
| `/buscar` | F-006 | Primera página (`page=0`, `size=10` para caber en un mensaje) |
| `/join <externalId>` | F-007 POST | |
| `/clima <externalId>` | F-008 | |
| `/mis` | F-015 | |
| `/ayuda` | — | Texto de comandos + recordatorio de que votar/crear es en la SPA |

### Copy recomendada (chat)

Textos de partida para implementación. Se pueden ajustar, pero hay que mantener el tono, los datos listados y **no** inventar reglas de negocio. Placeholders `{así}`. Botones inline entre corchetes. `setMyCommands`: las descripciones cortas de la tabla de menú.

**Menú (`setMyCommands`)**

| Command | Description |
|---------|-------------|
| `start` | Bienvenida y comandos |
| `login` | Vincular tu cuenta PlanCast |
| `logout` | Desvincular este chat |
| `buscar` | Ver actividades abiertas |
| `join` | Sumarte a una actividad |
| `clima` | Ver el pronóstico |
| `mis` | Tus actividades |
| `ayuda` | Qué puedo hacer |

**Sin vínculo** (`/buscar`, `/join`, `/clima`, `/mis`):

```
Este chat no está vinculado a una cuenta PlanCast.
Escribí /login. Tenés que haberte registrado antes en la web.
```

**`/start`**

```
Hola, soy el bot de PlanCast.

Acá podés buscar actividades, sumarte, consultar el clima y ver las tuyas.

/login — vincular tu cuenta (la de la web)
/buscar — actividades abiertas
/join — sumarte con el id de la actividad
/clima — pronóstico de una actividad
/mis — tus actividades
/ayuda — esta lista
/logout — desvincular este chat

Para crear una actividad o votar una reprogramación, usá la web.
```

**`/start join_{externalId}`** (preview F-007). Botón `[Sumarme]`:

```
Te invitaron a <b>{title}</b>.

📅 {scheduledAt}
📍 {locationName}
Estado: {status}
Cupos: {participantsCount}/{maxParticipants}
```

**`/login`** — paso 1:

```
Para usar el bot, vinculá este chat a tu cuenta PlanCast.

Mandame tu email.
```

**`/login`** — paso 2 (después del email):

```
Ahora mandame tu contraseña.
No la guardamos ni la mostramos en el chat.
```

**`/login`** — ok:

```
Listo, {username}. Este chat quedó vinculado a {email}.

Ya podés usar /buscar, /join, /clima y /mis. También te van a llegar avisos acá.
```

**`/login`** — credenciales inválidas (mismo criterio que F-002: no distinguir email vs password):

```
No pude iniciar sesión. Revisá el email y la contraseña e intentá de nuevo con /login.
```

**`/logout`**

```
Listo, desvinculé este chat. Ya no te van a llegar avisos de PlanCast acá.

Para volver a usarlo, /login.
```

**`/buscar`** — vacío:

```
No hay actividades para mostrar ahora. Probá más tarde o creá una desde la web.
```

**`/buscar`** — ítem (repetir hasta 10). Botones por ítem: `[Sumarme]` `[Clima]`:

```
<b>{title}</b>
📅 {scheduledAt} · {locationName}
{status} · {participantsCount}/{maxParticipants} lugares
```

**`/join`** — falta `externalId`:

```
Pasame el id de la actividad: /join <id>
O buscá con /buscar y tocá Sumarme.
```

**`/join`** — ok:

```
Listo, te sumaste a <b>{title}</b>. Ahora hay {participantsCount} personas.
```

**`/clima`** — etiquetas de `evaluation` iguales a la SPA: `ACCEPTABLE` → «Acorde · Condiciones óptimas»; `UNFAVORABLE` → «No acorde · Clima desfavorable»; `UNAVAILABLE` → «Sin datos disponibles». Sin nombre de proveedor.

```
Clima para <b>{title}</b> ({forecastFor}):

{evaluationLabel}
Lluvia: {rainProbability}% · Temp: {temperature}°C · Viento: {windSpeed}
```

**`/mis`** — vacío:

```
No organizás ni participás de ninguna actividad todavía. Buscá con /buscar.
```

**`/mis`** — ítem. `role`: `ORGANIZER` → «Organizo»; `PARTICIPANT` → «Participo». Si hay `openVotingExternalId`, agregar el link a la SPA (`{spaBaseUrl}/votings/{openVotingExternalId}`):

```
<b>{title}</b>
📅 {scheduledAt} · {locationName}
{roleLabel} · {status}
```

Con votación abierta, línea extra:

```
Hay una votación abierta. Votá en la web:
{spaBaseUrl}/votings/{openVotingExternalId}
```

**`/ayuda`**: mismo cuerpo que `/start`, más:

```
No puedo crear actividades, cancelar ni votar desde acá. Eso es en la web.
```

**Notificaciones** (F-014 → `TelegramChannel`). Título = `title` de F-014. CTA: `VIEW_ACTIVITY` → link `{spaBaseUrl}/activities/{activityExternalId}`; `VOTE` → `{spaBaseUrl}/votings/{votingExternalId}`; `CANCELLED` sin botón.

| type | Cuerpo recomendado |
|------|--------------------|
| `STARTING_SOON` | `<b>Actividad por empezar</b>\n«{title}» empieza pronto.` |
| `UNFAVORABLE_WEATHER` | `<b>Clima desfavorable</b>\nEl clima no da para «{title}».` |
| `VOTING_OPENED` | `<b>Votación abierta</b>\nHay que elegir fecha para «{title}».` |
| `RESCHEDULED` | `<b>Actividad reprogramada</b>\n«{title}» cambió de fecha.` |
| `MAINTAINED` | `<b>Fecha mantenida</b>\n«{title}» se mantiene en la fecha original.` |
| `CANCELLED` | `<b>Actividad cancelada</b>\n«{title}» fue cancelada.` |

## Casos de uso (Given / When / Then)

### TelegramWebhook — happy

**Given** `update-mode=webhook`, `webhook-secret` configurado y un `Update` con `message.text` `/start` en chat `private`  
**When** `POST /api/telegram/webhook` con header `X-Telegram-Bot-Api-Secret-Token` correcto  
**Then** 200 `{}`; el bot llama `sendMessage` a ese `chat.id` con la bienvenida

### TelegramWebhook_secretoAusente — error

**Given** webhook habilitado  
**When** `POST /api/telegram/webhook` sin el header de secreto  
**Then** 401 `{ "code": "INVALID_TELEGRAM_SECRET", "message": "..." }`; no se llama a Bot API `sendMessage`

### TelegramWebhook_secretoInvalido — error

**Given** header presente con valor distinto al configurado  
**When** `POST /api/telegram/webhook`  
**Then** 401 `INVALID_TELEGRAM_SECRET`

### TelegramWebhook_jsonInvalido — error

**Given** secreto válido y body que no es JSON de `Update`  
**When** `POST /api/telegram/webhook`  
**Then** 400 `VALIDATION_ERROR`

### TelegramPolling_noConviveConWebhook — happy

**Given** `update-mode=polling` y token válido  
**When** arranca la aplicación  
**Then** se llama `deleteWebhook`; un `@Scheduled` o loop ejecuta `getUpdates` con `offset` = último `update_id` + 1; no se registra webhook

### VincularSesionTelegram — happy

**Given** usuario existente `ana@example.com` / password válida y chat privado `chat.id=123`  
**When** el usuario envía `/login`, luego el email, luego la password  
**Then** `users` de Ana queda con `telegramChatId=123`; `sendMessage` confirma la vinculación; no se persiste la password ni el JWT en el documento

### VincularSesionTelegram_credencialesInvalidas — error

**Given** email o password incorrectos  
**When** completa el diálogo `/login`  
**Then** mensaje de error en el chat (sin distinguir causa); `telegramChatId` no se escribe

### BuscarActividades_sinVinculo — error

**Given** chat sin `telegramChatId` en `users`  
**When** `/buscar`  
**Then** `sendMessage` pidiendo `/login`; no se ejecuta `SearchActivitiesQuery`

### BuscarActividades_telegram — happy

**Given** chat vinculado y actividades en `PROPUESTA` / `CONFIRMADA` / `REPROGRAMADA`  
**When** `/buscar`  
**Then** un `sendMessage` con el listado (título, fecha, lugar, `status`, cupos) e `InlineKeyboardMarkup` con botones Sumarme / Clima por ítem; mismo conjunto que F-006 sin filtros

### SumarseAActividad_telegram — happy

**Given** chat vinculado, actividad con cupo y dentro de plazo  
**When** callback `join:{externalId}` o `/join {externalId}`  
**Then** se invoca `answerCallbackQuery` (si fue botón); el usuario queda en `participants[]`; `sendMessage` confirma; mismas transiciones ADR-024 que F-007

### SumarseAActividad_telegram_cupoLleno — error

**Given** actividad en `maxParticipants`  
**When** `/join` o callback join  
**Then** `sendMessage` con el mensaje de `ACTIVITY_FULL`; no se agrega participante

### ConsultarPronostico_telegram — happy

**Given** chat vinculado y actividad con coords  
**When** `/clima {externalId}` o callback `clima:`  
**Then** `sendMessage` con `evaluation` y magnitudes; sin nombre de proveedor

### ObtenerMisActividades_telegram — happy

**Given** chat vinculado y el usuario organiza o participa en actividades  
**When** `/mis`  
**Then** listado equivalente a `GET /api/users/me/activities` (F-015)

### NotificarEventoActividad_telegram — happy

**Given** usuario con `telegramChatId` y el Notificador de F-014 emite `STARTING_SOON` (u otro `type` de F-014)  
**When** `TelegramChannel.deliver`  
**Then** `sendMessage` a ese `chat.id` con el título/CTA; si Bot API responde ok, F-014 completa `sentAt` como hasta ahora

### NotificarEventoActividad_sinVinculo — happy

**Given** destinatario **sin** `telegramChatId`  
**When** `TelegramChannel.deliver`  
**Then** skip (log); no excepción; la entrega in-app no queda `FAILED` por Telegram

### TelegramIgnoraGrupo — happy

**Given** `Update` con `message.chat.type` distinto de `private`  
**When** webhook o polling lo recibe  
**Then** 200 (si webhook) y ningún caso de uso de negocio

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — (canal conversacional; no hay pantalla React) |
| Componentes | — |
| API consumida | ninguna nueva; la SPA sigue usando F-002…F-015. Votar / crear actividad: link a la SPA |

## Modelo de datos (desnormalizado)

| Colección | Campos |
|-----------|--------|
| `users` | **`telegramChatId`** (`long`, nullable). Sparse unique. Es el `Chat.id` de Bot API (hasta 52 bits significativos; persistir en 64-bit). No se expone en JSON de login/signup. |
| `notifications` | sin campos nuevos; `sentAt` ya existe (F-014 / ADR-033) |

Índice: `users.telegramChatId` unique sparse (además del UK de `email`).

**Pendiente arquitectura:** `telegramChatId` **no** está en `data_model.md` ni en el DER. Hace falta que `architecture-designer` lo incorpore al diccionario `User`. Hasta entonces esta feature lo trata como campo de infraestructura del canal Telegram (no es regla de negocio del PDF; es el identificador que exige `sendMessage`).

## Dependencias

- **Features:** F-002 (login), F-006 (buscar), F-007 (join), F-008 (clima), F-014 (puerto `NotificationChannel` + stub a reemplazar), F-015 (mis actividades), F-011 (Mongo). F-016 aporta URL HTTPS pública para webhook en cloud; el modo `polling` permite desarrollar F-018 en local sin F-016 cerrado.
- **Pendientes arquitectura:** persistir `telegramChatId` en el diccionario `User` / DER (ver Modelo de datos).

## Notas técnicas

- Documentación Bot API usada: [Making requests](https://core.telegram.org/bots/api#making-requests), [Getting updates](https://core.telegram.org/bots/api#getting-updates) (`getUpdates` / `setWebhook` / `secret_token` / puertos 443, 80, 88, 8443), [sendMessage](https://core.telegram.org/bots/api#sendmessage), [InlineKeyboardButton.callback_data](https://core.telegram.org/bots/api#inlinekeyboardbutton), [answerCallbackQuery](https://core.telegram.org/bots/api#answercallbackquery), [setMyCommands](https://core.telegram.org/bots/api#setmycommands), [Update](https://core.telegram.org/bots/api#update). Tutorial `@BotFather` → token: [From BotFather to Hello World](https://core.telegram.org/bots/tutorial).
- Idempotencia de updates: confirmar `getUpdates` con `offset = max(update_id)+1`; en webhook ignorar `update_id` ya procesado (Telegram reintenta si no hubo 2xx).
- `TelegramChannel.deliver` **no debe lanzar** si no hay vínculo: hoy `NotificationService` marca **toda** la entrega `FAILED` si un canal tira `RuntimeException`.
- Conversación `/login`: estado efímero en memoria por `chat.id` (`AWAITING_EMAIL` → `AWAITING_PASSWORD`). Si el proceso reinicia a mitad de diálogo, el usuario vuelve a `/login`. El vínculo persistido sí sobrevive.
- No usar la librería del tutorial oficial (`org.telegram:telegrambots` 6.x): está desactualizada respecto de Spring Boot 4.1 / Java 21. Cliente HTTP propio + DTO en infra.
- Setup: `@BotFather` `/newbot`; copiar token a env; en cloud `setWebhook` con URL pública HTTPS y `secret_token`; en local `polling`.
- **README (obligatorio al implementar):** en el `README.md` de este repo, sección de arranque local, documentar:
  1. Crear el bot en Telegram: abrir `@BotFather` → `/newbot` → elegir nombre y username → copiar el token ([tutorial](https://core.telegram.org/bots/tutorial)).
  2. Variables: `PLANCAST_TELEGRAM_BOT_TOKEN` (nunca en git); en `dev` `PLANCAST_TELEGRAM_UPDATE_MODE=polling` (default); en nube `webhook` + `PLANCAST_TELEGRAM_WEBHOOK_URL` (`https://<host>/api/telegram/webhook`) + `PLANCAST_TELEGRAM_WEBHOOK_SECRET`.
  3. Sin token en `dev` el backend arranca igual y el bot queda deshabilitado (stub actual).
  4. URL pública de la SPA para los links de votar / ver actividad (`plancast.public.spa-base-url` o env equivalente).
  5. Cómo probar: `/start` en el chat del bot, `/login` con un usuario de la web, `/buscar`.
- Tests sugeridos: `TelegramWebhookController` (401/400/200) + handler con `TelegramBotGateway` fake + repositorio en memoria; no pegarle a `api.telegram.org`.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-05 | `/buscar` en chat privado Telegram |
| HU-06 | `/join`, callback `join:`, deep link `/start join_<externalId>` |
| HU-07 | `/clima`, callback `clima:` |
| HU-12 | `/mis` |
| HU-13 | `TelegramChannel` ← Notificador F-014 |
