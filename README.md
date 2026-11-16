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

## Entrega 4 — proveedor de clima legacy

Binario heredado de *Humedad, Datos y Pronósticos S.A.*, hosteado como un servicio más del Compose (local y nube), en 3 réplicas detrás de un balanceador HAProxy (`legacy-lb`) y sin ningún puerto publicado. Cada usuario elige en `/settings` si la aplicación usa el proveedor actual o el legacy (F-029).

### 1. Cómo levantar el entorno completo

1. Configurar `deploy/.env` a partir de `deploy/.env.example` (`PLANCAST_JWT_SECRET`, Telegram si se usa; `MONGODB_URI` solo hace falta en la nube, en local lo fija el compose). Hace falta Docker, Python 3 en el host (para el relay del login) y el repo hermano `tadc-2026-frontend` junto a este (se buildea Nginx desde ahí). Todos los comandos se corren desde `deploy/`. Las credenciales y la sesión no se versionan.
2. **Primer login del legacy (una sola vez por entorno).** El binario pide iniciar sesión con la cuenta institucional de Google. Desde `deploy/`:

   ```bash
   ./legacy-up.sh        # en Windows: legacy-up.ps1
   ```

   La sesión queda en `deploy/legacy-weather-session` (fuera de git) y el token de API lo imprime el binario en el log del contenedor (bloque `YOUR TOKEN`), no el script: leerlo con `docker compose -f compose.legacy.yml logs legacy-weather` y copiarlo a `PLANCAST_LEGACY_WEATHER_TOKEN` en `deploy/.env`. Sin token, un usuario con preferencia `LEGACY` cae directo al fallback.
3. Levantar todo (Nginx + API + Mongo + `legacy-weather` + `legacy-lb`):

   ```bash
   docker compose -f compose.local.yml --profile legacy up -d --build
   ```

   Cada réplica copia la sesión ya autenticada desde `deploy/legacy-weather-session` (montada `:ro`), así que ninguna vuelve a pedir login. `LEGACY_REPLICAS` (default 3) cambia la cantidad de réplicas; HAProxy balancea hasta 5 (`server-template legacy 5`), las demás no reciben tráfico.
4. Nube (VM Azure detrás de Cloudflare Tunnel, ADR-045): `docker compose -f compose.prod.yml -f compose.azure.yml --env-file .env up -d --no-build` (las imágenes se buildean fuera de la VM, que tiene 1 GiB de RAM). La sesión de Google y el `.env` con el token no viajan por git: se copian a mano con `scp` una sola vez (`deploy/ACTUALIZAR.md`, `deploy/README.md`).
5. Simular el legacy caído sin bajar la API: `docker compose -f compose.local.yml --profile legacy stop legacy-weather` (y `start` para volver). Load test con k6 en ambos escenarios: `deploy/README.md` § Load test.

Detalle operativo completo: [`deploy/README.md`](deploy/README.md) § Proveedor legacy.

### 2. Fallas descubiertas

| Falla | Cómo se detecta | Cómo se mitiga |
|-------|-----------------|----------------|
| Cuelgue de `/rpc`: no devuelve bytes hasta que el cliente corta | Request sin respuesta hasta el timeout del cliente | Timeout de 2 s; 3 intentos en total (1 + 2 reintentos) con backoff exponencial y jitter; circuit breaker; fallback a la cadena actual. HAProxy corta a 600 ms y reintenta en otra réplica (`option redispatch`). |
| Cuerpo inválido con HTTP 200 (JSON cortado, comilla borrada, HTML `502`) y `Content-Type: application/json` | HTTP 200 cuyo cuerpo no parsea | Validación de la respuesta (parsea, `status == OK`, `id` igual al enviado, campos numéricos presentes y tipados); se reintenta y cuenta para el breaker; solo se cachea una respuesta ya validada. |
| Error lógico con HTTP 200 (`status: ERROR`) | `status` distinto de `OK` en un JSON válido | No se reintenta (repetir la misma entrada da el mismo error); cae al fallback. |
| `id` null o distinto del enviado (en respuestas `OK`) | `"id": null` o `id` ajeno en el JSON | La validación lo rechaza; se reintenta porque puede ser un cuerpo roto que igual parseó. |
| `not ready`: `/readyz` en 503 (`/rpc` sigue andando) | `GET /readyz` → 503 `not ready`, `/healthz` 200 | El chequeo activo de HAProxy usa `/healthz`, no `/readyz`, para no sacar una réplica que sigue atendiendo `/rpc`. Sin reinicio por health. |
| `unresponsive`: toda request en 503 | Todas las rutas → 503 `unresponsive` en el acto | HAProxy saca la réplica por `/healthz` y reintenta el 503 en otra; el breaker y el fallback cubren si caen todas. |
| Crash del proceso (exit 1) | El contenedor sale; conexión rechazada | `restart: always` y réplicas múltiples; el reintento va a otra réplica mientras la caída reinicia. |
| Usuario que abusa del legacy | — | Cupo de 10 consultas/min por usuario y rate limit de 5 llamadas/s hacia el proveedor, que rechaza en el acto sin encolar (back pressure); al excederlo, cae al fallback. |

Además, el proceso solo escucha en `127.0.0.1:9977`, por lo que otro contenedor no lo alcanza: cada contenedor suma un sidecar `socat` que lo reexpone dentro de su propio network namespace (ADR-050).

### 3. ADRs

Todas en [`docs/arquitecture/arquitecture_decisions.md`](docs/arquitecture/arquitecture_decisions.md).

- **ADR-049 — Resiliencia de cada cliente HTTP y fallback del legacy.** Parámetros por cliente (`open-meteo`, `openweathermap`, `visualcrossing`, `legacy-weather`, `telegram`):

  | Técnica | Valor por defecto |
  |---------|-------------------|
  | Timeout | 2 s |
  | Reintentos | 3 intentos, backoff exponencial desde 200 ms con tope 500 ms y jitter |
  | Circuit breaker | ventana de 20 llamadas, umbral 70 %, mínimo 20 llamadas, 30 s abierto |
  | Rate limit | 5 llamadas/s por cliente; 10 consultas/min por usuario en el legacy |
  | Caché del legacy | clave `LEGACY` + lat/lon (2 decimales) + hora; TTL 1 h; solo respuestas validadas |
  | Fallback | si el legacy falla o el usuario no tiene cupo, la consulta sigue por la cadena actual |

  El umbral del breaker queda por encima de la tasa de falla normal del binario, así que un proceso sano no lo abre. Timeout, reintentos, breaker y rate limit se pisan con `plancast.http.clients.<nombre>.*` (si falta, vale `plancast.http.*`); el cupo por usuario con `plancast.weather.legacy.per-user-limit`. El TTL de 1 h de la caché está fijo en el código.
- **ADR-050 — Topología: réplicas detrás de HAProxy.** 3 réplicas con sidecar `socat`, `legacy-lb` con chequeo activo a `/healthz`, `retry-on` + `redispatch` y `timeout server 600ms`, sesión sembrada por volumen de solo lectura, nada publicado al host.
- Relacionados: ADR-045 (nube: VM Azure + Cloudflare Tunnel), ADR-048 (valor inicial de la preferencia: `CURRENT`).

### 4. Diagrama de despliegue

```mermaid
graph LR
    CF["Cloudflare"] --> NGINX["nginx"]
    NGINX --> API["api"]
    API --> MONGO[("Mongo / Atlas")]
    API --> LB["legacy-lb<br/>HAProxy :9977"]
    LB --> L1["legacy-weather #1<br/>socat :9978 -> 127.0.0.1:9977"]
    LB --> L2["legacy-weather #2"]
    LB --> L3["legacy-weather #3"]
    L1 -.->|telemetría| TACS["tacs.dale.ar"]
    L2 -.->|telemetría| TACS
    L3 -.->|telemetría| TACS
```

Todo dentro de la red interna de Compose: ningún servicio legacy publica `ports:`. Las réplicas necesitan salida a Internet: el binario envía telemetría y, al arrancar, refresca y valida el token con Google.

### 5. Cuenta institucional

El servicio legacy usa la cuenta **`eaires@frba.utn.edu.ar`** para el login de Google. La sesión y el token no se versionan.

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

## Observabilidad local (TP5)

Desde la raíz, con Docker Compose v2, `deploy/.env` configurado según `deploy/.env.example` y el checkout hermano `tadc-2026-frontend` disponible. Si el frontend está en otra ruta, configurar `FRONTEND_CONTEXT` con su ruta absoluta.

```sh
docker compose --env-file deploy/.env -f deploy/compose.local.yml up -d --build --wait
```

- SPA en `http://127.0.0.1:80` (`FRONTEND_PORT`).
- Grafana en `http://127.0.0.1:3000` (`GRAFANA_PORT`). Credenciales locales de desarrollo: `admin` / `admin`. Grafana ofrece cambiarlas en el primer ingreso; **conviene omitir ese paso**. Los usuarios y contraseñas viven en el volumen `grafana_data`, que no se versiona, así que una contraseña distinta sólo existiría en esa máquina y rompería la reproducción del entorno en otra. Lo que sí está versionado, y es lo que importa, es el datasource y el dashboard provisionados desde `deploy/observability/grafana/`. El entorno no se expone fuera de `127.0.0.1`.
- Jaeger en `http://127.0.0.1:16686` (`JAEGER_PORT`).
- Prometheus en `http://127.0.0.1:9090` (`PROMETHEUS_PORT`).

Iniciar sesión en la SPA y hacer una búsqueda en Explorar. En Jaeger seleccionar `plancast-api` y buscar la operación `GET /api/activities`. El log de la solicitud muestra el UUID del header `X-Trace-Id` como `request_id` y el identificador de Jaeger como `trace_id`. En Grafana, abrir Explore, elegir **PlanCast Prometheus** y consultar `http_server_request_duration_seconds_count{http_route="/api/activities"}`. Esperar unos segundos entre la búsqueda y la consulta para que el agente exporte y Prometheus recoja la métrica.

La API envía trazas y métricas por OTLP HTTP al Collector. Nginx acepta exportaciones de trazas del navegador mediante `POST /otel/v1/traces` en el mismo origen. El Collector envía trazas a Jaeger y expone las métricas que recoge Prometheus cada 5 s. El agente exporta métricas cada 5 s y muestrea todas las trazas raíz locales por defecto. `OTEL_SAMPLE_RATIO` permite ajustar esa proporción. La cola asíncrona de trazas del agente admite 2048 spans y descarta los excedentes si se llena. El Collector aplica un límite de memoria de 192 MiB.

El Compose local inicia la aplicación con observabilidad. Para probar el proveedor heredado, agregar `--profile legacy`. Para las pruebas de búsqueda, dejar vacías las variables de Telegram y del token legacy en `deploy/.env`.

Para detener el entorno, ejecutar el mismo comando sustituyendo `up -d --build --wait` por `down`. Jaeger guarda hasta 10 000 trazas en memoria y las pierde al reiniciar. Prometheus conserva hasta siete días o 1 GB. Los volúmenes de MongoDB, Prometheus y Grafana se conservan al ejecutar `down`.

### Prueba de carga de búsqueda

Con el Compose local iniciado, crear una cuenta de prueba y configurar `SEARCH_EMAIL` y `SEARCH_PASSWORD` en el entorno. Ejecutar el script con k6 0.57.0. Usar el puerto local configurado para la SPA.

```powershell
$env:BASE_URL = "http://127.0.0.1:80"
$env:SEARCH_DURATION = "60s"
$env:SEARCH_VUS = "1"
k6 run deploy/k6/activity-search.js
$env:SEARCH_VUS = "10"
k6 run deploy/k6/activity-search.js
```

La corrida inicial del 14/11/2026 usó Docker Desktop (24 CPU y 31,1 GiB disponibles), k6 dentro de la misma red de Compose y una colección de actividades vacía. Las dos corridas usaron página 0, tamaño 20, una pausa de 100 ms por iteración y el mismo usuario. Los p95 de Prometheus son estimaciones a partir de los buckets de los histogramas.

- **1 VU, 19:44:15–19:45:16 ART.** k6 completó 536 búsquedas sin errores, con p95 de 16,83 ms. Las consultas del dashboard ejecutadas en Prometheus sobre los últimos 30 s a las 19:45:10 dieron 9,04 solicitudes/s y búsquedas/s, 0 % de errores, p95 HTTP de 9,86 ms y p95 Mongo de 4,79 ms.
- **10 VU, 19:45:16–19:46:17 ART.** k6 completó 5610 búsquedas sin errores, con p95 de 9,22 ms. En la ventana equivalente consultada a las 19:46:10, se registraron 94,01 solicitudes/s y búsquedas/s, 0 % de errores, p95 HTTP de 4,86 ms y p95 Mongo de 4,76 ms.

En estas condiciones aumentó el volumen sin observar degradación. La referencia corrió primero y sin calentamiento separado, por lo que el descenso de latencia podría reflejar calentamiento de la JVM o del entorno. Con una colección vacía tampoco se puede evaluar el costo del listado completo en Mongo y la paginación posterior en memoria. Para medir ese efecto, sembrar una colección representativa, estabilizar el tráfico antes de cada medición y comparar los mismos indicadores y spans al mover la paginación a Mongo.

Para la demostración de error, configurar `PLANCAST_OBSERVABILITY_DEMO_SEARCH_FAILURE=true` y recrear la API local. Una búsqueda autenticada devuelve 500 y el span `activities.search.injected_failure` ubica el fallo antes de Mongo. Volver a `false` y recrear la API para recuperar el recorrido normal.

En la prueba en Edge, Jaeger mostró la traza completa de éxito (`cc9134afd560627e26de6315844936d3`) y la de fallo controlado con dos intentos HTTP bajo la misma búsqueda (`e083f363f0dcc0e6c5ee243b5823dc91`). Los identificadores quedan como referencia de la corrida. Jaeger guarda las trazas en memoria, por lo que pueden vencer o perderse al reiniciar.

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
