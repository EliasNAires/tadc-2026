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

La comparación local antes/después de paginar quedó guardada con sus resultados k6 en [evidencias de paginación](docs/evidencias/e5/paginacion/README.md). En esa serie el p95 bajó 36,6 % con 10 VU y 2,7 % con 100 VU. Las cuatro corridas terminaron sin errores. El documento detalla las condiciones y los límites de esa comparación.

Las consultas versionadas del dashboard usan `rate` sobre contadores para calcular solicitudes y búsquedas por segundo. La proporción de errores divide la tasa fallida por la tasa total. `rate` contempla reinicios del contador. La ventana `$__rate_interval` cubre varios scrapes y debe mantenerse equivalente al comparar escenarios. El p95 se calcula con `histogram_quantile(0.95, ...)` sobre los buckets agregados por `le`: estima el valor por debajo del cual cae el 95 % de las observaciones, con precisión limitada por esos buckets. Las métricas resumen muchas solicitudes y las trazas permiten inspeccionar una ejecución. Las consultas completas y sus validaciones están en la [feature del dashboard](docs/features/e5-dashboard-busqueda.md) y la [evidencia de validación](docs/evidencias/e5/validacion-dashboard.md).

### Checklist de entrega

Antes de las 19 h del día pactado, publicar el tag `Entrega_05` sobre el commit final verificado y entregar los enlaces al [repositorio backend](https://github.com/EliasNAires/tadc-2026), al [repositorio frontend](https://github.com/EliasNAires/tadc-2026-frontend) y al tag publicado. El enlace del tag del backend será `https://github.com/EliasNAires/tadc-2026/tree/Entrega_05` una vez creado. La fecha concreta corresponde a lo acordado con la cátedra. Las evidencias y el uso de IA están versionados en `docs/evidencias/e5/` y `docs/uso-de-ia.md`.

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

En estas condiciones aumentó el volumen sin observar degradación. La referencia corrió primero y sin calentamiento separado, por lo que el descenso de latencia podría reflejar calentamiento de la JVM o del entorno. Con una colección vacía tampoco se puede evaluar el costo del listado completo en Mongo y la paginación posterior en memoria.

#### Serie definitiva del 16/11/2026

Resuelve los tres pendientes que dejó la corrida anterior: colección sembrada, calentamiento separado del tramo medido y una tercera carga que sí alcanza el techo de la aplicación.

**Preparar los datos** (una vez, con el stack iniciado). Hace falta al menos una actividad creada desde la aplicación, que el script usa de molde:

```bash
cd deploy
docker compose -f compose.local.yml cp seed/search-dataset.js mongo:/tmp/seed.js
MSYS_NO_PATHCONV=1 docker compose -f compose.local.yml exec -T mongo mongosh plancast --quiet --eval "var TOTAL=500" --file /tmp/seed.js
```

Es idempotente: borra la siembra anterior antes de volver a sembrar, de modo que las corridas que se comparan vean el mismo dataset. Imprime tamaño, distribución, fecha de referencia e índices efectivos.

**Crear el usuario de carga** (una vez):

```bash
curl -s -X POST http://localhost/api/auth/signup -H "Content-Type: application/json" \
  -d '{"email":"carga-e5@frba.utn.edu.ar","password":"carga-e5"}'
```

**Correr los escenarios**, desde la raíz del repo. Cambia sólo `SEARCH_VUS`; conviene dejar uno o dos minutos entre corridas para separarlas en los gráficos:

```bash
export SEARCH_EMAIL='carga-e5@frba.utn.edu.ar'
export SEARCH_PASSWORD='carga-e5'

k6 run -e BASE_URL=http://localhost -e SEARCH_EMAIL=$SEARCH_EMAIL -e SEARCH_PASSWORD=$SEARCH_PASSWORD \
       -e SEARCH_VUS=1   -e SEARCH_SCENARIO=referencia   deploy/k6/activity-search.js
k6 run -e BASE_URL=http://localhost -e SEARCH_EMAIL=$SEARCH_EMAIL -e SEARCH_PASSWORD=$SEARCH_PASSWORD \
       -e SEARCH_VUS=10  -e SEARCH_SCENARIO=concurrencia deploy/k6/activity-search.js
k6 run -e BASE_URL=http://localhost -e SEARCH_EMAIL=$SEARCH_EMAIL -e SEARCH_PASSWORD=$SEARCH_PASSWORD \
       -e SEARCH_VUS=100 -e SEARCH_SCENARIO=alta         deploy/k6/activity-search.js
```

Cada corrida son 30 s de calentamiento excluidos más 3 min de medición, e imprime las ventanas UTC de inicio y fin. Con esas ventanas se recorta el dashboard; conviene fijar su zona horaria en UTC (selector de tiempo → *Change time settings* → *Coordinated Universal Time*).

**Condiciones.** 506 actividades (502 en estados buscables), consulta sin filtros, página 0, tamaño 20, pausa de 100 ms por iteración, login una sola vez en `setup()`, k6 v2.3.0 en el host contra Nginx, sin límites de CPU ni memoria por contenedor. La búsqueda no consulta proveedores de clima; las variables del legacy quedaron vacías.

| Escenario | VUs | Ventana UTC | Throughput | Iteraciones por usuario | p95 | Errores |
|-----------|-----|-------------|-----------|-------------------------|-----|---------|
| referencia | 1 | 21:07:20 → 21:10:20 | ~8,6 req/s | 1.806 | 24 ms | 0 |
| concurrencia | 10 | 21:13:14 → 21:16:14 | ~83 req/s | 1.744 | 40 ms | 0 |
| alta | 100 | 21:20:08 → 21:23:08 | ~242 req/s | **508** | **657 ms** | 0 |

Hasta 10 usuarios el sistema escala: diez veces más carga produce 9,7 veces más trabajo y cada usuario mantiene su ritmo. De 10 a 100 aparece el techo: el throughput se aplana en ~242 req/s, el trabajo por usuario cae a menos de un tercio y la latencia típica se multiplica por 16. **No hay errores en ningún escenario**: la aplicación se degrada en tiempo de respuesta, no deja de responder. La degradación se observó con carga real, sin recurrir a la demora artificial que permite la consigna.

**Costo de traer todas las coincidencias.** Con 100 VUs, el p95 de la llamada a `mongoTemplate.find` fue de ~450 ms. En una traza representativa, los spans del driver sumaron 128 ms. El primero resume muchas solicitudes y el segundo describe una sola. Restarlos no permite medir la deserialización. El código, el atributo `plancast.search.result_count = 502` y el span `getMore` confirman que se traen 502 coincidencias para devolver una página de 20. Ese trabajo extra justifica probar la paginación en MongoDB.

Después de estas mediciones, la búsqueda pasó a paginar en MongoDB con `skip` y `limit`. La API conserva el total mediante un conteo con los mismos filtros. El histograma de acceso a datos sigue midiendo el `find` y deja fuera el conteo. Para medir el efecto del cambio completo, repetir las corridas con el mismo conjunto de datos y comparar el p95 HTTP, el throughput y los comandos de Mongo por solicitud.

**Análisis completo y evidencias** en [`docs/evidencias/e5/`](docs/evidencias/e5/): corridas, trazas por fases, validación del dashboard, capturas y los límites de lo que puede concluirse.

#### Demostración del recorrido fallido

Con el Compose local levantado y MongoDB sano, iniciar sesión con un usuario de prueba. Cambiar a `PLANCAST_OBSERVABILITY_DEMO_SEARCH_FAILURE=true` en `deploy/.env` y ejecutar desde la raíz del repositorio:

```sh
docker compose --env-file deploy/.env -f deploy/compose.local.yml up -d --force-recreate --wait api
docker compose --env-file deploy/.env -f deploy/compose.local.yml restart nginx
```

Ejecutar el segundo comando cuando el primero termine correctamente. Así Nginx vuelve a resolver la dirección de la API recreada.

En **Explorar**, hacer una búsqueda con un filtro nuevo para evitar una respuesta de caché. En la pestaña **Red** del navegador, confirmar que `GET /api/activities` devuelve `500 INTERNAL_ERROR`. En [Jaeger](http://127.0.0.1:16686), buscar el span `activities.search.injected_failure` del servicio `plancast-api`. El fallo se produce antes de consultar las actividades en MongoDB. Tras unos segundos, en [Prometheus](http://127.0.0.1:9090) debe aumentar `plancast_search_http_requests_total{outcome="failure"}`. Si el frontend reintenta, se cuenta cada intento HTTP fallido.

Para restaurar la búsqueda, volver a `PLANCAST_OBSERVABILITY_DEMO_SEARCH_FAILURE=false` en `deploy/.env`, repetir los dos comandos en el mismo orden y hacer otra búsqueda con un filtro nuevo. Confirmar que `GET /api/activities` devuelve `200`, incluso si la página viene vacía.

En la prueba en Edge del 14/11, Jaeger mostró la traza completa de éxito (`cc9134afd560627e26de6315844936d3`) y la de fallo controlado con dos intentos HTTP bajo la misma búsqueda (`e083f363f0dcc0e6c5ee243b5823dc91`). La demostración del 16/11 quedó exportada en `docs/evidencias/e5/`, con el recorrido exitoso desde el navegador y el fallido: en este último se ven los dos intentos del frontend, la cadena de spans en error hasta la hoja `activities.search.injected_failure`, y la **ausencia** de span de consulta a Mongo, porque la falla se lanza antes de invocar al driver.

Con tráfico íntegramente fallido (5 VUs, 60 s) el panel «Solicitudes fallidas» marca 100 % y «Búsquedas completadas por segundo» queda sin datos en lugar de en cero, porque el contador nunca se incrementó en ese proceso y la serie no llega a existir. Conviene inicializar los contadores en el arranque o resolver la ausencia con `or vector(0)`, como ya hace el panel de errores; el detalle está en `docs/evidencias/e5/validacion-dashboard.md`.

Jaeger guarda las trazas en memoria con un tope de 10.000: a 242 req/s son unos 41 s de retención efectiva, así que las trazas de interés deben exportarse durante la corrida o inmediatamente después. Las métricas no tienen ese límite porque Prometheus persiste en disco.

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
