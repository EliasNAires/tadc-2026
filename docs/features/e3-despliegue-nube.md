# Feature: Despliegue en nube reproducible

- **ID:** F-016
- **Entrega:** 3
- **Estado:** Done
- **Casos de uso:** *(infraestructura despliegue)*
- **ADR relacionados:** ADR-010, ADR-011, ADR-017, ADR-018, ADR-025, ADR-026

## Descripción

Publicar PlanCast con URL HTTPS, el mismo JAR/contenedor que en local (ADR-011) y los workers `@Scheduled` **siempre encendidos**. El proceso Java no puede dormirse: el monitor de clima corre cada 10 min (ADR-020) en el mismo servicio que la API.

Topología de nube:

```
Oracle Cloud Always Free (VM Ampere A1, always-on)
  ├─ Nginx  → SPA estática + reverse proxy `/api` + TLS
  └─ API    → Spring Boot (REST + webhook Telegram + workers)

MongoDB Atlas M0 (SaaS, MongoDB 7.0 — ADR-025)
```

Nginx queda **junto a la API** en la VM (mismo origen; ADR-010). Mongo de producción **no** corre en esa VM: va a **Atlas** (ADR-017: en nube, instancia/SaaS). Separar Nginx a Pages/Netlify no ahorra recursos y rompe el proxy `/api`. Atlas no hace el sistema más rápido (hay RTT); evita perder datos si Oracle reclama o se recrea la VM.

En local, `docker compose -f compose.local.yml` levanta Nginx + API + `mongo:7.0` (máquina limpia, sin Atlas). El perfil `prod` de Spring **no** usa `spring-boot-docker-compose` (ADR-026).

## Alcance

### Incluye
- Imágenes Docker versionadas: API (`spring-boot-app/Dockerfile`, Java 21) y Nginx+SPA (Dockerfile del frontend)
- `deploy/compose.local.yml` **local:** servicios `nginx`, `api`, `mongo` (`mongo:7.0`)
- `deploy/compose.prod.yml` **nube:** solo `nginx` + `api`; `MONGODB_URI` apunta a Atlas
- VM **Oracle Cloud Always Free** Ampere A1 (`VM.Standard.A1.Flex`, hasta 2 OCPU / 12 GB, home region); Docker Compose en la VM
- Cluster **MongoDB Atlas M0**, compatible MongoDB 7.0 (ADR-025); misma región (o la más cercana) que la home region de OCI
- TLS en Nginx (ADR-010: Nginx termina TLS y enruta `/api`); Let's Encrypt
- Health checks (`GET /actuator/health`) y `restart: unless-stopped`
- Secretos y URLs solo por env (JWT, Atlas, Telegram, admin bootstrap)
- Documentación de deploy, rollback (retag/re-pull de imagen anterior) y nota ARM64 (Ampere)
- `PLANCAST_TELEGRAM_WEBHOOK_URL` / `PLANCAST_PUBLIC_SPA_BASE_URL` con el host HTTPS público (F-018)

### No incluye
- CI/CD complejo *(opcional)*
- Multi-región
- Kubernetes
- SPA en Cloudflare Pages / Netlify / Vercel (CORS + `VITE_API_BASE_URL`; descartado)
- Mongo en contenedor **en la VM de producción**
- PaaS que se duerme (Render / Koyeb free): los workers pararían
- Workers en otro proceso o contenedor (ADR-011)
- Fly.io / Railway / Heroku como proveedor primario

## Criterios de aceptación

- [x] En máquina limpia con Docker, `docker compose up` levanta Nginx + API + Mongo; `GET /actuator/health` (directo o vía Nginx) responde 200; login SPA funciona contra `/api`
- [x] Compose de nube **no** define servicio `mongo`; la API usa `MONGODB_URI` de Atlas
- [ ] Despliegue Oracle accesible por URL pública **HTTPS** *(apply en la tenancy del grupo; paso a paso en esta feature)*
- [x] SPA y API mismo origen: el browser llama `/api` vía Nginx; `VITE_API_BASE_URL` vacío en el build de prod
- [ ] Tras ≥ 15 minutos **sin** tráfico HTTP, el monitor `@Scheduled` sigue ejecutándose en el siguiente tick (la VM no scale-to-zero) *(verificar en la VM Oracle)*
- [x] `PLANCAST_JWT_SECRET` y `MONGODB_URI` solo por env; no hay secretos en git ni en la imagen
- [x] Perfil `prod`: sin `PLANCAST_JWT_SECRET` la API no arranca; `spring.docker.compose.enabled=false`
- [x] Atlas en región alineada a la home region de OCI (documentado en el README de deploy)
- [x] Rollback documentado: volver a tag de imagen anterior y recrear contenedores
- [x] Imágenes corren en `linux/arm64` (Ampere) o se buildean en la VM
- [x] Webhook Telegram (si las tres vars están seteadas): `https://<host>/api/telegram/webhook`

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | mismos; `GET /actuator/health` (F-001) detrás de Nginx; webhook F-018 si aplica |
| Auth | sin cambio; JWT ya existente. En prod: `PLANCAST_JWT_SECRET` obligatorio (ADR-042) |
| Capa | infra (compose, env, perfil `prod`) |
| Puertos | — |
| Scheduler | **sí** — Monitor, Notificador y cierre de votaciones en el **mismo** contenedor `api`; la VM debe permanecer encendida |
| Colección(es) | todas en Atlas (prod) / `mongo:7.0` (compose local) |

### Variables de entorno (prod / Oracle)

| Variable | Uso |
|----------|-----|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `MONGODB_URI` | connection string Atlas (user, password, db, TLS) |
| `PLANCAST_JWT_SECRET` | HS256 ≥ 32 caracteres; sin default |
| `SERVER_PORT` | `8080` (interno; Nginx publica 80/443) |
| `PLANCAST_BOOTSTRAP_ADMIN_ENABLED` | `false` salvo primer arranque documentado |
| `PLANCAST_BOOTSTRAP_ADMIN_PASSWORD` | solo si el bootstrap está on |
| `PLANCAST_TELEGRAM_BOT_TOKEN` | F-018; vacío = bot apagado (las tres vacías) |
| `PLANCAST_TELEGRAM_WEBHOOK_URL` | `https://<host-publico>/api/telegram/webhook` |
| `PLANCAST_TELEGRAM_WEBHOOK_SECRET` | F-018 |
| `PLANCAST_PUBLIC_SPA_BASE_URL` | `https://<host-publico>` (mismo host que Nginx) |
| `OPENWEATHERMAP_API_KEY` / `VISUALCROSSING_API_KEY` | F-008; opcionales (failover a Open-Meteo) |

## Despliegue paso a paso

Todo vive en `deploy/` de este repo. El Nginx (SPA + proxy `/api`) se buildea desde el repo hermano `tadc-2026-frontend` (`FRONTEND_CONTEXT`, default `../../tadc-2026-frontend`). Config Nginx: `tadc-2026-frontend/nginx/` (`nginx.common.conf`, `nginx.local.conf`, `nginx.prod.conf`).

Secretos: copiar `deploy/.env.example` → `deploy/.env` (gitignored). Nunca commitear `.env` ni PEM.

El `./mvnw spring-boot:run` de todos los días **no** usa estos compose: sigue ADR-026 (`compose.mongo.yaml` en `spring-boot-app`).

### A. Local (HTTP, Mongo en Docker)

Réplica producción-like en la PC: Nginx + API + `mongo:7.0`.

1. Clonar **ambos** repos como hermanos (`tadc-2026` y `tadc-2026-frontend`). Docker + Compose v2.
2. Desde `deploy/`:

```powershell
copy .env.example .env
```

3. En `.env` setear `PLANCAST_JWT_SECRET` (≥ 32 caracteres). `MONGODB_URI` de Atlas **no** hace falta: el compose usa `mongodb://mongo:27017/plancast`. Telegram: las tres vars vacías (bot apagado) o las tres completas.
4. Levantar:

```powershell
docker compose -f compose.local.yml --env-file .env up -d --build
```

5. Comprobar: `http://localhost/` (SPA); `GET http://localhost/actuator/health` → 200; signup/login contra `/api` en el mismo host. El puerto 8080 no se publica.
6. Parar: `docker compose -f compose.local.yml --env-file .env down`.

`compose.local.yml` pasa `NGINX_CONF=nginx.local.conf` (solo puerto 80).

### B. Nube (Oracle Always Free + Atlas + HTTPS)

Objetivo: JVM **always-on** (workers cada 10 min + webhook Telegram). No usar Render/Koyeb free.

#### B.1 VM Oracle

1. Cuenta Always Free; crear la instancia en la **home region**.
2. Shape **Always Free Eligible:** `VM.Standard.A1.Flex` (Ampere), hasta **2 OCPU / 12 GB**. Micros AMD (1 GB) no alcanzan.
   - Si falla con *Out of capacity for shape VM.Standard.A1.Flex in availability domain AD-1*: **Brazil East (Sao Paulo) / `sa-saopaulo-1` tiene un solo AD**. No hay AD-2/AD-3 que elegir; el combo no cambia. **Fault domain** no está al lado del AD: en **Placement**, abrir **Advanced options** (arriba del formulario, junto a Availability domain; no el Advanced options de SSH). Dejar el combo vacío / “Let Oracle choose” — no elijas FD-1/2/3.
   - En regiones con 3 AD (Ashburn, etc.): probar AD-2, después AD-3. Si al primer intento se creó la VCN: **Select existing virtual cloud network** y **Create new public subnet**.
   - Sao Paulo lleno: reintentar más tarde (Always Free Ampere se llena seguido). Atajo: crear con **1 OCPU / 6 GB** y después resize a 2/12 (se puede porque Shielded está off).
   - Always Free Ampere es solo en la **home region**. No sirve pasar a Vinhedo (`sa-vinhedo-1`) ni a otra región para “buscar cupo”.
   - Si días sin cupo: upgrade a Pay as You Go no cobra lo Always Free (sigue 2 OCPU / 12 GB a $0) y a veces hay más host capacity. No es obligatorio para el TP.
3. Imagen Ubuntu u Oracle Linux **aarch64**.
4. **Security (consola Create instance):** dejar **Shielded instance** y **Confidential computing** apagados. No se pueden activar a la vez. Shielded (Secure Boot / Measured Boot / TPM) no aporta al TP (secretos van en `.env` y Atlas) y, si queda on, después de lanzar **solo se puede cambiar el nombre** (no resize de OCPU/RAM en A1 Flex). `VM.Standard.A1.Flex` ni siquiera figura en la lista oficial de shapes Shielded; si el toggle está gris, ignorarlo. Confidential computing es cifrado de memoria (típico AMD), no aplica a este shape.
5. **Primary VNIC:**
   - **VNIC name:** vacío.
   - Si el combo **Virtual cloud network** está gris, no hay VCN en el compartment: marcar **Create new virtual cloud network** (no “Select existing”). Compartment `root` está bien.
   - Al crear la VCN, Oracle muestra algo como:
     - **New virtual cloud network name:** `vcn-YYYYMMDD-NNNN` (dejar el generado).
     - **Create in compartment:** `root`.
     - **Subnet:** **Create new public subnet**.
     - **New subnet name:** `subnet-YYYYMMDD-NNNN` (dejar el generado).
     - **CIDR block:** `10.0.0.0/24` (red **privada** de la VCN; alcanza para una VM). No es la IP pública.
   - **Assign a public IPv4 address = Yes**. Sin IP pública no hay SSH ni HTTPS. DNS, SSH y el whitelist de Atlas usan esa IPv4, no el CIDR `10.0.0.0/24`.
6. **Add SSH keys** (no password). No marcar **No SSH keys**.
   - Default: **Generate a key pair for me**. Antes de Create: **Download private key** (Oracle no la vuelve a mostrar) y, si se quiere, **Download public key**. Guardar el `.key` fuera del repo (no va a git).
   - Si ya hay `id_ed25519.pub` en la PC: **Upload public key file (.pub)** (o **Paste public key**).
   - **Advanced options:** dejar cerrado.
7. **Boot volume / Block volumes** (dejar defaults):
   - **Specify a custom boot volume size and performance setting:** apagado. Default ~46.6 GiB (mínimo Always Free Ampere ~47 GB). Alcanza para Docker + los dos repos.
   - **Use in-transit encryption:** on (default Oracle).
   - **Encrypt this volume with a key that you manage:** apagado (eso es Vault/CMK; no hace falta).
   - **Attach block volume:** no. El boot volume basta; un disco extra come la cuota Always Free de 200 GB.
8. **Estimated cost:** el recuadro suele mostrar ~**$2/month** en **Boot volume**. Es precio de lista; Oracle aclara que **no refleja Always Free / tier unit pricing**. Con shape **Always Free Eligible** (`VM.Standard.A1.Flex`, ≤ 2 OCPU / 12 GB) el cómputo va en la cuota Ampere. El disco de ~47 GB entra en los **200 GB** Always Free de Block Volume. Costo esperado: **$0**. Si aparece cobro de la instancia (no solo el disco), el shape no era Always Free Eligible. Create.
9. Tras crear la VM: en la security list (o NSG) de esa VCN, ingress **22**, **80**, **443** desde `0.0.0.0/0`. El 22 conviene acotarlo a la IP del grupo cuando el SSH ya funcione.
10. SSH e instalar Docker Engine + plugin Compose. Usuario: `ubuntu` (Ubuntu) o `opc` (Oracle Linux).

```powershell
ssh -i ruta\a\la-clave.key ubuntu@IP_PUBLICA
```

11. DNS: registro A del dominio → esa IP.

Oracle puede reclamar VMs Always Free idle varios días.

#### B.2 MongoDB Atlas M0

1. Cluster **M0**, versión **7.0**.
2. Región **igual o la más cercana** a la home region de OCI (si OCI es `sa-saopaulo-1`, Atlas en São Paulo).
3. Usuario de base + connection string → `MONGODB_URI` en `.env`.
4. Network Access: **solo la IPv4 pública de la VM**. Evitar `0.0.0.0/0` salvo aceptar el riesgo (la IP puede cambiar si se recrea la VM).

#### B.3 Código en la VM

Estructura (repos hermanos):

```
~/plancast/tadc-2026/
~/plancast/tadc-2026-frontend/
```

Buildear **en la VM** (`linux/arm64`). Las imágenes `eclipse-temurin`, `nginx` y `node` publican `arm64`.

#### B.4 TLS (Let's Encrypt)

Nginx termina HTTPS (`nginx.prod.conf`). Certs en `deploy/certs/` (`fullchain.pem`, `privkey.pem`; gitignored). `deploy/certbot-www/` es el webroot ACME.

Ejemplo con certbot standalone (Compose abajo para liberar el 80):

```bash
sudo certbot certonly --standalone -d TU_DOMINIO
sudo cp /etc/letsencrypt/live/TU_DOMINIO/fullchain.pem ~/plancast/tadc-2026/deploy/certs/fullchain.pem
sudo cp /etc/letsencrypt/live/TU_DOMINIO/privkey.pem ~/plancast/tadc-2026/deploy/certs/privkey.pem
sudo chown "$USER":"$USER" ~/plancast/tadc-2026/deploy/certs/*.pem
```

#### B.5 Arranque

En `deploy/.env` (no usar el dummy local del JWT):

```
PLANCAST_JWT_SECRET=...
MONGODB_URI=mongodb+srv://...
PLANCAST_PUBLIC_SPA_BASE_URL=https://TU_DOMINIO
PLANCAST_TELEGRAM_BOT_TOKEN=
PLANCAST_TELEGRAM_WEBHOOK_URL=https://TU_DOMINIO/api/telegram/webhook
PLANCAST_TELEGRAM_WEBHOOK_SECRET=
```

Si el bot va apagado, las **tres** vars Telegram vacías. Si va prendido, las tres seteadas (si hay token/URL/secreto a medias la API no arranca).

```bash
cd ~/plancast/tadc-2026/deploy
docker compose -f compose.prod.yml --env-file .env up -d --build
```

`compose.prod.yml` **no** define servicio `mongo`. Pasa `NGINX_CONF=nginx.prod.conf` (80 + 443). Monta `certs/` y `certbot-www/`.

Comprobar: `https://TU_DOMINIO/` (SPA), `GET https://TU_DOMINIO/actuator/health` 200, login contra `/api`.

#### B.6 Telegram

Con las tres vars seteadas, al arrancar la API registra el webhook en `https://TU_DOMINIO/api/telegram/webhook`.

#### B.7 Rollback

Tras un build bueno:

```bash
docker tag plancast-api:local plancast-api:20260914-1
docker tag plancast-nginx:local plancast-nginx:20260914-1
```

Volver atrás (sin `--build`): en `.env` `API_IMAGE_TAG=20260914-1` y `NGINX_IMAGE_TAG=20260914-1`, luego:

```bash
docker compose -f compose.prod.yml --env-file .env up -d
```

Health 200 antes de borrar el tag anterior.

#### B.8 Load test (consigna)

```bash
k6 run -e BASE_URL=https://TU_DOMINIO deploy/k6/health.js
```

Local: `k6 run -e BASE_URL=http://localhost deploy/k6/health.js`.

## Contratos API

Sin endpoints HTTP nuevos. Health: F-001. API detrás de Nginx (F-009). Webhook: F-018.

### `GET /actuator/health` (vía Nginx)

| | |
|--|--|
| **JWT** | no (público) |
| **Request** | sin body |
| **Response 200** | `{ "status": "UP" }` (formato Actuator) |

El browser de la SPA no llama orígenes cruzados: `location /api/` en Nginx hace `proxy_pass` a `api:8080`.

## Casos de uso (Given / When / Then)

### ComposeUpLocal — happy

**Given** máquina limpia con Docker y el compose local (`nginx`, `api`, `mongo:7.0`)
**When** `docker compose -f compose.local.yml up -d`
**Then** SPA en `/`; `GET /actuator/health` vía Nginx 200; `GET /api/...` autenticados según contratos existentes; Mongo responde en la red compose

### ComposeNubeSinMongo — happy

**Given** `deploy/compose.prod.yml`
**When** se inspecciona el archivo
**Then** no hay servicio `mongo`; `api` recibe `MONGODB_URI` por env

### SecretosPorEnv — happy

**Given** JWT secret y URI Atlas solo en env / `.env` gitignored
**When** se inspecciona la imagen y el repo
**Then** no hay secretos commiteados ni bakeados en capas Docker

### JwtProdSinSecret — error

**Given** perfil `prod` y `PLANCAST_JWT_SECRET` ausente
**When** arranca el contenedor `api`
**Then** la aplicación no arranca

### DeployOracleHttps — happy

**Given** VM Oracle con Nginx+API, TLS válido, Atlas alcanzable
**When** se abre `https://<host>/`
**Then** SPA carga; login contra `/api` funciona; `GET https://<host>/actuator/health` 200

### WorkersAlwaysOn — happy

**Given** API en la VM Oracle sin requests HTTP durante más de 15 minutos y al menos una actividad que el monitor deba evaluar
**When** llega el tick `@Scheduled` del monitor (intervalo ADR-020)
**Then** el job corre (log y/o efecto en persistencia/notificaciones); el proceso Java no estaba dormido

### NginxMismoOrigen — happy

**Given** build de SPA con `VITE_API_BASE_URL` vacío y Nginx de F-009
**When** el browser pide `/api/auth/login` al mismo host que la SPA
**Then** Nginx proxea a `api:8080`; no hace falta CORS de origen cruzado para el flujo normal

### AtlasRegion — happy

**Given** el paso a paso de esta feature (Atlas)
**When** se crea el cluster M0
**Then** la región documentada coincide (o es la más cercana) con la home region de la tenancy OCI; whitelist incluye la IP pública de la VM (no usar `0.0.0.0/0` salvo nota explícita de riesgo)

### TelegramWebhookNube — happy

**Given** las tres variables Telegram seteadas con `PLANCAST_TELEGRAM_WEBHOOK_URL=https://<host>/api/telegram/webhook`
**When** arranca la API en Oracle
**Then** registra el webhook; `POST /api/telegram/webhook` con secreto válido es alcanzable desde Telegram (HTTPS)

### RollbackImagen — happy

**Given** un tag de imagen `api`/`nginx` previo que funcionaba
**When** se sigue el procedimiento de rollback documentado
**Then** los contenedores vuelven a ese tag y health 200

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | todas — build estático servido por Nginx en la **misma** VM que la API |
| Componentes | — |
| API consumida | `/api` vía proxy Nginx (F-009); sin host absoluto en prod |

## Modelo de datos (desnormalizado)

Sin cambios de esquema. Colecciones DER-B en **Atlas** (prod) o en `mongo:7.0` (compose local). `id` interno / `externalId` según ADRs existentes.

## Dependencias

- **Features:** F-001 (Dockerfile API, health, perfil `prod`), F-009 (Nginx + SPA), F-011 (persistencia Mongo), features E2 de workers (F-012, F-013, F-014). F-018 consume la URL HTTPS de este deploy para el webhook; el bot puede quedar apagado si las tres vars Telegram están vacías.
- **Pendientes arquitectura:** — (proveedor cerrado: ADR-043)

## Notas técnicas

- **Por qué no Render/Koyeb free:** scale-to-zero (15 min / 1 h). El JVM se apaga y `@Scheduled` no dispara. 512 MB es justo para Java 21. Oracle Always Free es always-on y tiene RAM para Nginx + API.
- **Por qué Mongo no está en la VM:** no es un ahorro de CPU relevante (12 GB alcanzan para los tres). Atlas cubre persistencia si la instancia Always Free se reclama por idle o se recrea. Latencia: cluster Atlas cerca de OCI (p. ej. ambos São Paulo si la home region es `sa-saopaulo-1`).
- **Por qué Nginx no se va a otro host:** ~20 MB; el `nginx.conf` ya proxea `/api` y `/actuator`. Partirlo implica CORS y dos URLs.
- **ARM64:** buildear en la VM Ampere o `docker build --platform linux/arm64`. Imágenes base actuales (`eclipse-temurin`, `nginx`, `node`) publican `arm64`.
- **OCI:** security list / NSG con ingress 80 y 443; SSH; capacidad Ampere a veces falta (reintentar AD). Micros AMD E2.1 (1 GB) **no** sirven para este stack. Oracle puede reclamar VMs Always Free idle varios días: el scheduler y el tráfico real ayudan a no verse abandonada.
- **Atlas M0:** ~512 MB storage, shared CPU. Whitelist la IPv4 pública de la VM. URI en `MONGODB_URI` → `spring.mongodb.uri`.
- Mismo JAR local y cloud (ADR-011). Config: `application-prod.properties` + env. No YAML de Spring.
- Load test consigna: `deploy/k6/health.js` (comando en § Despliegue paso a paso).
- Dev diario sigue siendo F-011/ADR-026: `./mvnw spring-boot:run` + Mongo compose del módulo. Este F-016 es el stack **producción-like** y la VM.
- **Implementación:** compose en `deploy/`; persistencia ya es solo Mongo (no hay switch `plancast.persistence`). Compose local verificado (health 200 + `/api` vía Nginx). URL HTTPS en Oracle y el tick del monitor tras 15 min sin HTTP quedan al apply en la tenancy.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | Infra; SPA existente detrás de Nginx |
