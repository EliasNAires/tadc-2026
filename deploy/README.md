# Despliegue PlanCast (F-016)

Paso a paso canónico: [`docs/features/e3-despliegue-nube.md`](../docs/features/e3-despliegue-nube.md) (§ Despliegue paso a paso). Este README resume comandos.

Stack producción-like: **Nginx + API** en el mismo host; **MongoDB** en local (compose) o **Atlas** en nube. Los workers `@Scheduled` viven en el contenedor `api` (ADR-011): el proceso no puede dormirse.

## Topología

| Entorno | Nginx + API | MongoDB |
|---------|-------------|---------|
| Local (`compose.local.yml`) | este directorio | `mongo:7.0` en Compose |
| **Azure (vigente)** (`compose.prod.yml` + `compose.azure.yml`) | VM `B2ats_v2` 1 GiB detrás de Cloudflare Tunnel | **Atlas M0** |
| Oracle Always Free (`compose.prod.yml`) | VM Ampere A1 | **Atlas M0** (no hay servicio `mongo`) |
| AWS EC2 (`compose.prod.yml`) | `t4g.small` Graviton 2 GB | **Atlas M0** (mismo compose) |

SPA y API son **mismo origen**: el build de Nginx usa `VITE_API_BASE_URL` vacío y proxea `/api` a `api:8080`.

## Requisitos

- Docker + Compose v2
- Repo frontend **hermano** `tadc-2026-frontend` (o `FRONTEND_CONTEXT` apuntando a ese repo)
- Secretos en `deploy/.env` (copiar `.env.example`; el archivo `.env` no se sube a git)

## Local

```powershell
cd deploy
copy .env.example .env
# Editar PLANCAST_JWT_SECRET (≥ 32 caracteres). MONGODB_URI local lo fija el compose.
docker compose -f compose.local.yml --env-file .env up -d --build
```

- SPA: `http://localhost/` (puerto configurable con `FRONTEND_PORT`).
- Collector, Prometheus, Grafana y Jaeger se inician con el mismo comando. Ver [Observabilidad local](../README.md#observabilidad-local-tp5).
- Health vía Nginx: `GET http://localhost/actuator/health` → 200 `{ "status": "UP" }`
- API directa no se publica; el browser habla con Nginx.

Parar: `docker compose -f compose.local.yml --env-file .env down`.

El `spring-boot:run` de todos los días **no** usa este compose (sigue ADR-026 / `compose.mongo.yaml` en `spring-boot-app`).

## Azure + Cloudflare Tunnel (vigente, ADR-045)

Paso a paso completo: feature § D. Resumen:

- VM `tp-vm` (`Standard_B2ats_v2`, Ubuntu 24.04 x64) en `tp-rg` / `chilecentral` con IP estática `tp-ip`. NSG: solo SSH 22, abierto a internet para el CI/CD (solo clave). **No** se abren 80/443.
- Cloudflare termina HTTPS en `https://oneprofile.dev` y llega a `nginx:80` por el túnel `oneprofile` (servicio `cloudflared`). El túnel es gestionado localmente: el ingress está en `cloudflared/config.yml`, el token en `.env`. Nginx usa `nginx.local.conf` y no necesita `certs/`.
- Atlas M0 `plancast` en AWS `sa-east-1` (MongoDB 8.0, fijado por Atlas), whitelist solo `tp-ip`.
- 1 GiB de RAM: swap de 2 GiB en la VM, heap acotado (`API_JAVA_OPTS`), imágenes buildeadas **fuera** de la VM.
- Admin: **`PLANCAST_BOOTSTRAP_ADMIN_ENABLED=true`** en el `.env` de la VM (no se apagó tras el primer arranque). Crea `admin@plancast.demo` si falta. La contraseña está en `PLANCAST_BOOTSTRAP_ADMIN_PASSWORD` de ese `.env`. Detalle: feature § D.6.
- Auto-recuperación: `restart: always` (crash del proceso o reboot de la VM), `-XX:+ExitOnOutOfMemoryError` en la JVM y servicio `autoheal`, que reinicia los contenedores `unhealthy` con label `autoheal=true`.

```bash
# PC (x64), desde la carpeta que contiene ambos repos
TAG=20260929-1
docker build --platform linux/amd64 -t plancast-api:$TAG tadc-2026/spring-boot-app
docker build --platform linux/amd64 --build-arg VITE_API_BASE_URL= --build-arg NGINX_CONF=nginx.local.conf \
  --build-arg VITE_CARTO_API_KEY=<key de deploy/.env> -t plancast-nginx:$TAG tadc-2026-frontend
docker save plancast-api:$TAG plancast-nginx:$TAG | gzip | ssh azureuser@<IP> 'gunzip | docker load'

# VM: .env con CLOUDFLARE_TUNNEL_TOKEN, API_IMAGE_TAG / NGINX_IMAGE_TAG = $TAG, MONGODB_URI de Atlas, VITE_CARTO_API_KEY
# (es de build: Vite la embebe en el bundle; cambiarla = rebuildear plancast-nginx)
cd ~/plancast/tadc-2026/deploy
docker compose -f compose.prod.yml -f compose.azure.yml --env-file .env up -d --no-build
```

Rollback: volver `API_IMAGE_TAG` / `NGINX_IMAGE_TAG` al tag anterior y repetir el `up -d --no-build`.

**Pasar una actualización a producción**: automático con GitHub Actions al mergear a `main` (build en GHCR + `deploy-service.sh` por SSH). Configuración inicial, rollback y plan B manual: [`ACTUALIZAR.md`](ACTUALIZAR.md).

## Oracle Cloud Always Free (alternativa, ADR-043)

Objetivo: VM **always-on** para que el monitor (cada 10 min) y el webhook de Telegram no se duerman. No usar Render/Koyeb free.

### 1. VM

1. Tenancy Always Free, **home region**.
2. Compute → instancia **Always Free Eligible**: shape `VM.Standard.A1.Flex` (Ampere), hasta **2 OCPU / 12 GB**. Las micros AMD (1 GB) no alcanzan.
3. Imagen Ubuntu o Oracle Linux **aarch64**. Si no hay cupo Ampere, reintentar otro availability domain.
4. VCN: ingress **22**, **80**, **443**. Asignar IP pública.
5. SSH, instalar Docker Engine + plugin Compose.

Oracle puede reclamar instancias Always Free idle varios días. El scheduler y el tráfico real ayudan a no verse abandonada. Si Ampere no tiene cupo: **AWS EC2** (paso a paso en la feature, § C).

## AWS EC2 (`t4g.small`)

Mismo `compose.prod.yml`. Consola: región **`us-east-1`**, AMI Ubuntu 24.04 **ARM**, tipo **`t4g.small`**, security group 22/80/443, **Elastic IP**, Docker en la VM, Atlas whitelist esa IP (cluster cerca de Virginia). No `t3.micro`. Detalle de cada pantalla: feature § C.

### 2. Atlas M0 (MongoDB 7.0)

1. Cluster **M0**, versión **7.0**.
2. **Misma región (o la más cercana)** que la home region de OCI. Si OCI es `sa-saopaulo-1`, Atlas en São Paulo. Virginia↔São Paulo suma RTT al monitor.
3. Database user + connection string → `MONGODB_URI` en `.env`.
4. Network Access: **solo la IPv4 pública de la VM**. Evitar `0.0.0.0/0` salvo que se acepte el riesgo (IP de Ampere puede cambiar si se recrea la VM).

### 3. Código en la VM

Estructura esperada (repos hermanos):

```
~/plancast/tadc-2026/          # este repo
~/plancast/tadc-2026-frontend/
```

Buildear **en la VM** (`linux/arm64`). Las imágenes `eclipse-temurin`, `nginx` y `node` publican arm64.

### 4. TLS (Nginx termina HTTPS)

Let's Encrypt. Ejemplo con certbot standalone (bajar Compose para liberar el 80):

```bash
sudo certbot certonly --standalone -d TU_DOMINIO
sudo cp /etc/letsencrypt/live/TU_DOMINIO/fullchain.pem ~/plancast/tadc-2026/deploy/certs/fullchain.pem
sudo cp /etc/letsencrypt/live/TU_DOMINIO/privkey.pem ~/plancast/tadc-2026/deploy/certs/privkey.pem
sudo chown "$USER":"$USER" ~/plancast/tadc-2026/deploy/certs/*.pem
```

En Oracle, el build del frontend pasa `NGINX_CONF=nginx.prod.conf` (TLS). En local, `NGINX_CONF=nginx.local.conf` (HTTP). Los tres archivos viven en `tadc-2026-frontend/nginx/`. El proxy `/api` está en `nginx.common.conf`. El compose del backend solo monta certificados y `certbot-www`.

DNS: A record del dominio → IP pública de la VM.

### 5. Arranque nube

En `deploy/.env`:

```
PLANCAST_JWT_SECRET=...          # ≥ 32 chars, no el dummy local
MONGODB_URI=mongodb+srv://...
PLANCAST_PUBLIC_SPA_BASE_URL=https://TU_DOMINIO
PLANCAST_TELEGRAM_WEBHOOK_URL=https://TU_DOMINIO/api/telegram/webhook
# + token y secret de Telegram, o las tres vacías
```

```bash
cd ~/plancast/tadc-2026/deploy
docker compose -f compose.prod.yml --env-file .env up -d --build
```

Comprobar: `https://TU_DOMINIO/` (SPA), `https://TU_DOMINIO/actuator/health`. Login contra `/api` en el mismo host.

Este compose **no** define servicio `mongo`.

### 6. Telegram

Si hay token, URL y secreto: al arrancar la API registra el webhook. URL pública HTTPS: `https://TU_DOMINIO/api/telegram/webhook`.

## Rollback

Tras un build bueno, etiquetar:

```bash
docker tag plancast-api:local plancast-api:20260914-1
docker tag plancast-nginx:local plancast-nginx:20260914-1
```

Volver atrás (sin `--build`):

```bash
# en .env
API_IMAGE_TAG=20260914-1
NGINX_IMAGE_TAG=20260914-1

docker compose -f compose.prod.yml --env-file .env up -d
```

Health 200 antes de borrar el tag anterior.

## Proveedor legacy (F-028)

Binario heredado detrás de réplicas y un balanceador HAProxy (`legacy-lb`), sin puerto publicado. Topología: [ADR-050](../docs/arquitecture/arquitecture_decisions.md). Contrato del binario: [`docs/legacy-weather-provider.md`](../docs/legacy-weather-provider.md).

**Primer login (una sola vez, por entorno):**

```bash
cd deploy
./legacy-up.sh
```

Login con la cuenta institucional `eaires@frba.utn.edu.ar`. Al terminar, la sesión queda en `deploy/legacy-weather-session` y el script imprime el token: copiarlo a `PLANCAST_LEGACY_WEATHER_TOKEN` en `deploy/.env`.

**Arrancar el stack con las réplicas**, una vez sembrada la sesión: cada réplica de `legacy-weather` la copia desde `deploy/legacy-weather-session` (montado `:ro` como `/seed`) al arrancar, así que ninguna vuelve a pedir login.

```bash
docker compose -f compose.local.yml --profile legacy up -d --build
```

Escalar la cantidad de réplicas con `LEGACY_REPLICAS` en `deploy/.env` (default 3) y repetir el `up -d`.

Parar todas las réplicas sin bajar el resto del stack (usado también por el load test, ver abajo):

```bash
docker compose -f compose.local.yml --profile legacy stop legacy-weather
```

Volver a levantarlas: `docker compose -f compose.local.yml --profile legacy start legacy-weather`.

## Load test (consigna)

Con [k6](https://k6.io/) contra el host desplegado:

```bash
k6 run -e BASE_URL=https://TU_DOMINIO deploy/k6/health.js
```

Local: `k6 run -e BASE_URL=http://localhost deploy/k6/health.js`.

### Load test del proveedor legacy (F-033)

`deploy/k6/legacy-weather.js` corre los dos escenarios que pide la entrega 4. Verifica que la
aplicación siga respondiendo con el proveedor legacy sano **y** caído; no fija un umbral de
latencia, porque la consigna no pide uno.

Hace falta, una sola vez:

1. Un usuario con `weatherProvider = LEGACY` (se elige en `/settings`, F-029) y su JWT.
2. Una actividad de ese usuario con latitud y longitud, dentro del horizonte de pronóstico
   (16 días).

El JWT y el id de la actividad van por entorno; **no se commitean**.

**Escenario `legacy-up`** — con el servicio legacy respondiendo:

```bash
k6 run -e BASE_URL=http://localhost -e TOKEN=<jwt> -e ACTIVITY_ID=<externalId> \
       -e SCENARIO=legacy-up deploy/k6/legacy-weather.js
```

**Escenario `legacy-down`** — se detienen todas las réplicas de `legacy-weather`, el resto del stack queda en pie:

```bash
docker compose -f compose.local.yml --profile legacy stop legacy-weather

k6 run -e BASE_URL=http://localhost -e TOKEN=<jwt> -e ACTIVITY_ID=<externalId> \
       -e SCENARIO=legacy-down deploy/k6/legacy-weather.js

docker compose -f compose.local.yml --profile legacy start legacy-weather
```

Si `PLANCAST_LEGACY_WEATHER_BASE_URL` está vacío, la API no llama al binario y responde con el
fallback (o `UNAVAILABLE`) a los usuarios `LEGACY`. Sirve como prueba rápida, pero no ejercita
timeout, reintentos ni circuit breaker; las corridas válidas son con la variable apuntando a
`legacy-lb` (F-028).

`VUS` y `DURATION` se pueden pasar por entorno; por defecto son los mismos de `health.js`
(5 VUs, 30 s). Cada corrida deja un `k6-<escenario>.json` con el detalle y escribe un resumen
corto en pantalla.

#### Resultados de las corridas

| Fecha | Escenario | VUs / duración | clima 200 | p(95) clima | no climático 200 | Nota |
|-------|-----------|----------------|-----------|-------------|------------------|------|
| 2026-11-02 | `legacy-down` (sin configurar) | 5 / 30 s | 100 % | 38 ms | 100 % | 150 iteraciones, 0 errores. Las 150 respondieron con pronóstico y ninguna `UNAVAILABLE`: actuó el fallback de F-031. **No ejercita timeout, reintentos ni circuit breaker**: con `PLANCAST_LEGACY_WEATHER_BASE_URL` vacío el adaptador falla sin tocar la red, por eso 38 ms. |
| 2026-11-02 | `legacy-timeout` (base-url a una IP que descarta) | 5 / 30 s | 100 % | 2580 ms | 100 % | 100 iteraciones, 0 errores, 0 `UNAVAILABLE`, máximo 8042 ms. Primer escenario que **sí** ejercita timeout (2 s), reintentos (3) y fallback. El máximo coincide con 3 intentos más las esperas. El p(95) alto sugiere que el breaker (`minimum-number-of-calls=20`) tarda casi toda la corrida en juntar sus 20 muestras, porque cada falla es lenta: ver nota abajo. |
| 2026-11-02 | `legacy-up` (3 réplicas + `legacy-lb`, binario real) | 5 / 30 s | 100 % | 28 ms | 100 % | 150 iteraciones, 0 `UNAVAILABLE`. Una sola actividad: casi todo sale de la caché de F-031, así que mide la app y no al binario. |
| 2026-11-02 | `legacy-down` (`stop legacy-weather`, las 3 réplicas) | 5 / 30 s | 100 % | 27 ms | 100 % | 150 iteraciones, 0 `UNAVAILABLE`. Misma salvedad de caché; `start legacy-weather` las devolvió sin tocar la API. |

Se completa con cada corrida.

> **Hallazgo (corrida del 02/11):** el circuit breaker está configurado con
> `minimum-number-of-calls=20`, y con fallas lentas (2 s de timeout, hasta 3 intentos) juntar
> esas 20 muestras lleva casi los 30 s de la corrida: el breaker tarda más en proteger
> justamente cuando las fallas son lentas, que es cuando más haría falta. El costo medido
> para el usuario es un p(95) de 2,58 s y un máximo de 8 s por pedido de clima. Queda para
> revisar junto con F-031 si ese umbral, o el número de reintentos, conviene bajarlo.
>
> **Limitación de las corridas con el binario (02/11):** las dos usan una sola actividad. La
> caché legacy de F-031 (en memoria, TTL 1 h, clave = lat/lng redondeadas + hora) responde casi
> todos los pedidos, así que en `legacy-down` la API prácticamente no llega a tocar el binario
> caído: se demuestra que la app sigue en pie, pero no el camino timeout → reintentos →
> breaker con el binario real. Además el cupo por usuario (`per-user-limit=10` por minuto)
> corta los misses de un único usuario antes de llegar al adaptador.
>
> Para repetir `legacy-down` sin la caché: reiniciar la API (vacía la caché en memoria) **o**
> crear una actividad nueva en otra ubicación/hora y no consultarle el clima antes; después
> `stop legacy-weather` y correr k6 con ese `ACTIVITY_ID`. Si se hace, se agrega la fila a la
> tabla.

## Variables

Ver tabla en `docs/features/e3-despliegue-nube.md`. Perfil `prod`: sin `PLANCAST_JWT_SECRET` la API no arranca; `spring.docker.compose.enabled=false`.
