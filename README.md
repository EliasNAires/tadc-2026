# PlanCast — Backend

Repositorio del **backend** de **PlanCast** (TP TACS 2026-C2, consigna *404 Sol not found*): API y lógica de dominio para organizar actividades colaborativas con evaluación climática, reprogramación y votaciones.

El código de aplicación irá acá (entregas: esqueleto + API → **MongoDB** → despliegue en nube). La planificación vive en `docs/` y se mantiene con skills en `.claude/skills/`. La implementación de cada feature la hace `/features-implementer`.

## Stack previsto

| Capa | Tecnología |
|------|------------|
| Backend | Java 21 (LTS) + Spring Boot 4.1.1 |
| Build | Maven exclusivamente, mediante el wrapper versionado (`mvnw` / `mvnw.cmd`) |
| Workers | Spring `@Scheduled` |
| Persistencia | MongoDB 7.0 |
| Frontend (E2) | React + Vite + shadcn; Nginx reverse proxy `/api` |
| Clima | Puerto `WeatherProvider` + 3 adapters con failover (F-008) |
| API docs (dev) | springdoc — `/man/swagger` |
| Rutas HTTP | Endpoints funcionales bajo `/api/**`; excepciones técnicas `/actuator/**` y `/man/**` |

Backlog y **orden de implementación**: [`docs/features/README.md`](docs/features/README.md).

### Comandos oficiales de backend

El backend se construye únicamente con Maven Wrapper desde `spring-boot-app/`. No se usa Gradle ni el Maven instalado globalmente.

```powershell
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

En Linux/macOS, usar `./mvnw` en lugar de `.\mvnw.cmd`.

La persistencia es **solo MongoDB**. En perfil `dev`, `spring-boot:run` levanta Mongo con `compose.mongo.yaml` (hace falta Docker). Los tests de integración usan Testcontainers (también Docker). El stack completo API + Mongo sigue siendo `docker compose up` sobre `compose.yaml`. No hace falta (ni existe) `plancast.persistence`.

## Despliegue (F-016)

Compose producción-like (Nginx + API + Mongo local) y guía Oracle Always Free + Atlas: [`deploy/README.md`](deploy/README.md).

## Entrega 4 — proveedor de clima legacy (F-028)

Binario heredado de *Humedad, Datos y Pronósticos S.A.*, hosteado en réplicas detrás de un balanceador HAProxy (`legacy-lb`), sin puerto publicado.

- **Arrancar:** `deploy/README.md` § [Proveedor legacy](deploy/README.md#proveedor-legacy-f-028) (`./legacy-up.sh` para el primer login con la cuenta institucional `<cuenta>@frba.utn.edu.ar`, después `docker compose -f deploy/compose.local.yml up -d --build`).
- **Cómo falla el binario:** [`docs/legacy-weather-provider.md`](docs/legacy-weather-provider.md) (contrato reproducido) y su resumen, [`docs/legacy-weather-provider-resumen.md`](docs/legacy-weather-provider-resumen.md).
- **ADR:** ADR-050 (topología de red) y ADR-049 (resiliencia de cada cliente HTTP) en [`docs/arquitecture/arquitecture_decisions.md`](docs/arquitecture/arquitecture_decisions.md).
- **Diagrama de despliegue:** § 8 de `docs/legacy-weather-provider.md`.

## Bot de Telegram (F-018)

Canal conversacional sobre [Telegram Bot API](https://core.telegram.org/bots/api). El backend es el bot: misma lógica que la API REST, sin duplicar reglas. **Solo hay un flujo: webhook.** Telegram llama `POST /api/telegram/webhook`; no hay polling (`getUpdates`).

El bot queda **apagado** si las tres variables están vacías. Si hay token, URL o secreto a medias, **la aplicación no arranca**.

### 1. Crear el bot

1. Abrí Telegram y buscá [@BotFather](https://t.me/BotFather).
2. Enviá `/newbot` y elegí nombre y username.
3. Copiá el token ([tutorial](https://core.telegram.org/bots/tutorial)). **No lo subas a git.**

### 2. Variables

| Variable | Uso |
|----------|-----|
| `PLANCAST_TELEGRAM_BOT_TOKEN` | Token de `@BotFather` |
| `PLANCAST_TELEGRAM_WEBHOOK_URL` | URL HTTPS pública del webhook: `https://<host>/api/telegram/webhook` |
| `PLANCAST_TELEGRAM_WEBHOOK_SECRET` | 1–256 caracteres `[A-Za-z0-9_-]` (Telegram lo manda en `X-Telegram-Bot-Api-Secret-Token`) |
| `PLANCAST_PUBLIC_SPA_BASE_URL` | URL pública de la SPA para links de votar / ver actividad (local: `http://localhost:5173`) |

Telegram **exige HTTPS** para el webhook. En local hace falta un túnel.

### 3. Local: túnel HTTPS

1. Arrancá el backend en el puerto 8080 (`.\mvnw.cmd spring-boot:run` desde `spring-boot-app`).
2. En otra terminal, exponé el puerto con [ngrok](https://ngrok.com/) (u otro túnel equivalente):

```powershell
ngrok http 8080
```

3. Copiá la URL `https://….ngrok-free.app` (o la que te dé el túnel).
4. En `spring-boot-app` copiá el ejemplo de env y completá las tres variables:

```powershell
cd C:\Users\ezeil\Documents\utn\tadc-2026\spring-boot-app
copy .env.example .env
```

En `.env` (gitignored):

```
PLANCAST_TELEGRAM_BOT_TOKEN=123456789:AA....
PLANCAST_TELEGRAM_WEBHOOK_URL=https://xxxx.ngrok-free.app/api/telegram/webhook
PLANCAST_TELEGRAM_WEBHOOK_SECRET=un-secreto-al-azar
```

5. **Reiniciá el backend** para que cargue el `.env` y registre el webhook. En el log debería aparecer algo como `Telegram webhook registered at https://….`.
6. Cada vez que ngrok te dé **otra URL** (sesión nueva), actualizá `PLANCAST_TELEGRAM_WEBHOOK_URL` y volvé a arrancar el backend.

También sirven variables de la sesión de PowerShell en lugar de `.env`.

### 4. Nube

Las mismas tres variables, con el dominio HTTPS real del backend. Si hay token, URL o secreto incompletos, **la aplicación no arranca**.

### 5. Cómo probar

1. Backend arriba + túnel + `.env` completo + reinicio.
2. Abrí el chat del bot → `/start`.
3. `/login` con un usuario registrado en la web.
4. `/buscar`, `/join`, `/clima`, `/mis`.

Votar y crear actividades sigue siendo en la SPA.

---

## Estado actual

Documentación de diseño y esqueleto inicial de Spring Boot versionados. La aplicación se implementa feature por feature siguiendo los estados SDD y el orden del backlog.

---

## Wiki — Cómo planificamos el proyecto

Flujo: **consigna → arquitectura → UI → features → implementación**.

### Documentos

| Ruta | Para qué sirve |
|------|----------------|
| [`docs/sources/TP TACS 2026C2.pdf`](docs/sources/TP%20TACS%202026C2.pdf) | Consigna oficial (fuente primaria) |
| [`docs/sources/tacs_2026c2_especificacion.md`](docs/sources/tacs_2026c2_especificacion.md) | Especificación funcional de apoyo |
| [`docs/arquitecture/arquitecture.md`](docs/arquitecture/arquitecture.md) | Arquitectura viva: actores, casos de uso, componentes, flujos |
| [`docs/arquitecture/arquitecture_decisions.md`](docs/arquitecture/arquitecture_decisions.md) | ADRs (decisiones cerradas y su contexto) |
| [`docs/arquitecture/data_model.md`](docs/arquitecture/data_model.md) | Modelo de datos e identificadores |
| [`docs/arquitecture/error_catalog.md`](docs/arquitecture/error_catalog.md) | Catálogo normativo de errores HTTP y códigos de API |
| [`docs/arquitecture/diagrams/backend-class-diagram.md`](docs/arquitecture/diagrams/backend-class-diagram.md) | Diagrama de clases lógico del backend |
| [`docs/arquitecture/diagrams/`](docs/arquitecture/diagrams/) | DER normalizado (referencia) y **desnormalizado** (elegido) |
| [`docs/frontend/`](docs/frontend/) | **Documentación canónica de UI** (brandbook, wireframes HTML, FEDs); no duplicar en `tadc-2026-frontend` |
| [`docs/frontend/brandbook.md`](docs/frontend/brandbook.md) | Identidad visual PlanCast |
| [`docs/frontend/design/`](docs/frontend/design/) | Propuesta HTML navegable de pantallas |
| [`docs/frontend/frontend-decisions.md`](docs/frontend/frontend-decisions.md) | Decisiones de UI (FED) |
| [`docs/features/`](docs/features/) | Features técnicas por entrega + orden de armado |
| [`docs/postman/`](docs/postman/) | Colecciones Postman organizadas por feature para testear la API |

Ante conflicto entre PDF y especificación markdown, **priorizamos el PDF** y dejamos el punto abierto en la arquitectura hasta acordarlo.

### Skills

Las skills están en [`.claude/skills/`](.claude/skills/) (Cursor y Claude Code). Invocar con `/nombre-skill`.

| Skill | Rol |
|-------|-----|
| `/architecture-designer` | Arquitectura, DER y ADRs a partir de la consigna |
| `/frontend-designer` | Brandbook, HTML de pantallas y FEDs |
| `/features-writer` | Features técnicas (alcance, contratos API, CA) |
| `/features-implementer` | Implementa una feature, pregunta si hay duda, actualiza estado (`lista` → `en progreso` → `hecha`) |

Orden habitual:

1. **Architecture designer** — qué hace el sistema y cómo se estructura.
2. **Frontend designer** — pantallas alineadas a los casos de uso.
3. **Features writer** — backlog (Spring Boot, JWT, workers, Mongo, etc.).
4. **Features implementer** — código según el orden de `docs/features/README.md`. Si un CA o §10 no está cerrado, **pregunta**; no inventa reglas.

Cada cambio relevante queda en ADRs / FEDs / archivos de feature, no solo en el chat.

### Cómo contribuir

1. Leer la consigna y la arquitectura vigente.
2. Diseño de sistema → `/architecture-designer` y ADR si corresponde.
3. UI → `/frontend-designer` y FED.
4. Backlog → `/features-writer`.
5. Código → `/features-implementer` (una feature por vez).

### Uso de IA (consigna)

Herramientas: **Cursor** (agente + skills en `.claude/skills/`). Sirven para arquitectura, UI, features e implementación. Todo lo entregado es responsabilidad del grupo; cada integrante debe poder explicar el diseño y el código.

El detalle de qué tareas se delegaron a la IA, dónde intervino el grupo y qué decisiones se tomaron está en [`docs/uso-de-ia.md`](docs/uso-de-ia.md).
