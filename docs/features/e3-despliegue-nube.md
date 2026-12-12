# Feature: Despliegue en nube reproducible

> **Infraestructura dada de baja (diciembre 2026).** Al terminar la cursada se borraron la VM de Azure, la IP pública y el túnel de Cloudflare. Este documento queda como registro de cómo se desplegó; los nombres de recursos, IPs y dominios que aparecen ya no existen.

- **ID:** F-016
- **Entrega:** 3
- **Estado:** Done
- **Casos de uso:** *(infraestructura despliegue)*
- **ADR relacionados:** ADR-010, ADR-011, ADR-017, ADR-018, ADR-025, ADR-026, ADR-043, ADR-045

## Descripción

Publicar PlanCast con URL HTTPS, el mismo JAR/contenedor que en local (ADR-011) y los workers `@Scheduled` **siempre encendidos**. El proceso Java no puede dormirse: el monitor de clima corre cada 10 min (ADR-020) en el mismo servicio que la API.

Topología de nube vigente (**Azure + Cloudflare Tunnel**, ADR-045, § D):

```
Browser ─HTTPS─► Cloudflare (oneprofile.dev)     ══ túnel saliente ══► cloudflared
                                                                        │ HTTP
VM always-on Azure (Standard_B2ats_v2, chilecentral)                    ▼
  ├─ cloudflared → conector del Cloudflare Tunnel
  ├─ Nginx       → SPA estática + reverse proxy `/api` (HTTP, sin certs)
  └─ API         → Spring Boot (REST + webhook Telegram + workers)

MongoDB Atlas M0 (SaaS, AWS sa-east-1; M0 corre MongoDB 8.0 — ADR-025/ADR-045)
```

Topología original (ADR-043, § B / § C): VM Oracle Ampere A1 o AWS EC2 `t4g.small` con Nginx terminando TLS (Let's Encrypt) y puertos 80/443 abiertos. Sigue soportada por `compose.prod.yml` sin override.

Nginx queda **junto a la API** en la VM (mismo origen; ADR-010). `compose.prod.yml` es el mismo en Oracle y en EC2. Mongo de producción **no** corre en esa VM: va a **Atlas** (ADR-017: en nube, instancia/SaaS). Separar Nginx a Pages/Netlify no ahorra recursos y rompe el proxy `/api`. Atlas no hace el sistema más rápido (hay RTT); evita perder datos si se recrea la VM. Oracle es el camino Always Free (ADR-043); EC2 es el fallback si Ampere no tiene cupo (p. ej. `sa-saopaulo-1`).

En local, `docker compose -f compose.local.yml` levanta Nginx + API + `mongo:7.0` (máquina limpia, sin Atlas). El perfil `prod` de Spring **no** usa `spring-boot-docker-compose` (ADR-026).

## Alcance

### Incluye
- Imágenes Docker versionadas: API (`spring-boot-app/Dockerfile`, Java 21) y Nginx+SPA (Dockerfile del frontend)
- `deploy/compose.local.yml` **local:** servicios `nginx`, `api`, `mongo` (`mongo:7.0`)
- `deploy/compose.prod.yml` **nube:** solo `nginx` + `api`; `MONGODB_URI` apunta a Atlas
- `deploy/compose.azure.yml` **override Azure:** Nginx con `nginx.local.conf` sin puertos publicados ni certs, servicio `cloudflared`, heap de la JVM acotado (ADR-045)
- VM **Oracle Cloud Always Free** Ampere A1 (`VM.Standard.A1.Flex`, hasta 2 OCPU / 12 GB, home region) **o** **AWS EC2** `t4g.small` (2 vCPU / 2 GB, Graviton/ARM, `us-east-1`); Docker Compose en la VM
- Cluster **MongoDB Atlas M0**, compatible MongoDB 7.0 (ADR-025); misma región (o la más cercana) que la VM (OCI home o AWS)
- TLS en Nginx (ADR-010: Nginx termina TLS y enruta `/api`); Let's Encrypt
- Health checks (`GET /actuator/health`) y `restart: unless-stopped`
- Secretos y URLs solo por env (JWT, Atlas, Telegram, admin bootstrap)
- Documentación de deploy, rollback (retag/re-pull de imagen anterior) y nota ARM64 (Ampere / Graviton)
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
- [ ] Despliegue nube accesible por URL pública **HTTPS** *(Oracle § B o EC2 § C; apply en la cuenta del grupo)*
- [x] SPA y API mismo origen: el browser llama `/api` vía Nginx; `VITE_API_BASE_URL` vacío en el build de prod
- [ ] Tras ≥ 15 minutos **sin** tráfico HTTP, el monitor `@Scheduled` sigue ejecutándose en el siguiente tick (la VM no scale-to-zero) *(verificar en la VM Oracle o EC2)*
- [x] `PLANCAST_JWT_SECRET` y `MONGODB_URI` solo por env; no hay secretos en git ni en la imagen
- [x] Perfil `prod`: sin `PLANCAST_JWT_SECRET` la API no arranca; `spring.docker.compose.enabled=false`
- [x] Atlas en región alineada a la VM (OCI home o AWS; documentado en esta feature)
- [x] Rollback documentado: volver a tag de imagen anterior y recrear contenedores
- [x] Imágenes corren en `linux/arm64` (Ampere / Graviton) o se buildean en la VM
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

### Variables de entorno (prod / nube)

| Variable | Uso |
|----------|-----|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `MONGODB_URI` | connection string Atlas (user, password, db, TLS) |
| `PLANCAST_JWT_SECRET` | HS256 ≥ 32 caracteres; sin default |
| `SERVER_PORT` | `8080` (interno; Nginx publica 80/443) |
| `PLANCAST_BOOTSTRAP_ADMIN_ENABLED` | `false` salvo primer arranque documentado. **Azure (vigente): `true`** (ver § D.6) |
| `PLANCAST_BOOTSTRAP_ADMIN_PASSWORD` | solo si el bootstrap está on. Azure: definida en el `.env` de la VM |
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

Objetivo: JVM **always-on** (workers cada 10 min + webhook Telegram). No usar Render/Koyeb free. `compose.prod.yml` es el mismo que en EC2 (§ C). Si Ampere no tiene cupo en la home region, ir a **§ C**.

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
2. Región **igual o la más cercana** a la VM: OCI home (si OCI es `sa-saopaulo-1`, Atlas en São Paulo) o AWS (`us-east-1` → Atlas Virginia / `us-east-1`).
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

### C. Nube (AWS EC2 `t4g.small` + Atlas + HTTPS)

Mismo stack que Oracle: Nginx + API en la VM, Mongo en Atlas, `compose.prod.yml`. Fallback si Always Free Ampere no tiene hosts (p. ej. São Paulo, un solo AD).

API en Docker (medido en compose local, idle): **~360 MiB RSS** (pico ~445 MiB). `t4g.small` (2 GB) entra con Docker + Nginx. `t2.micro` / `t3.micro` (1 GB) **no**.

#### C.1 Cuenta y región

1. Cuenta AWS del grupo (un email; la cuenta es **global**). No es un dominio DNS.
2. Consola en región **`us-east-1` (N. Virginia)**: más cupo, precio más bajo, trial de `t4g.small`.
3. No usar `sa-east-1` salvo querer estar al lado de Atlas São Paulo (sale más caro).
4. Activar **alerta de billing** (p. ej. $5 y $10). En el plan Free nuevo (cuentas desde jul 2025) hay créditos `$100`–`$200` y el plan Free puede **cerrar la cuenta a los 6 meses**; para always-on conviene plan **Paid** y que los créditos descuenten.

No crear otra cuenta Oracle para “cambiar home region”: una Free Tier por persona. Otro compañero sí puede abrir tenancy en Ashburn (§ B.1).

#### C.2 Launch instance

EC2 → **Launch instance**.

1. **Name:** p. ej. `plancast`.
2. **Application and OS Images (AMI):** Ubuntu Server **24.04 LTS**. Arquitectura **64-bit (Arm)** — obligatorio para `t4g`. No x86.
3. **Instance type:** **`t4g.small`** (2 vCPU / 2 GB, Graviton2). No marques “Free tier eligible” si te empuja a `t3.micro`.
4. **Key pair:** **Create new key pair** (tipo `ed25519` o RSA). **Download `.pem`** ahora (no se vuelve a mostrar). Guardar fuera del repo. Si ya hay `.pub` local: **Create** pegando esa pública, o usar un key pair existente.
5. **Network settings:**
   - VPC default; subnet **pública**.
   - **Auto-assign public IP:** Enable.
   - **Firewall:** Create security group.
   - Inbound: **SSH 22** (My IP; después el grupo), **HTTP 80** y **HTTPS 443** (`0.0.0.0/0`).
6. **Configure storage:** **30 GiB gp3**. Sin KMS propio. No agregar volúmenes extra.
7. **Advanced details:** dejar defaults. No Spot (te la pueden quitar). No hibernate.
8. **Summary / costo:** el cómputo de `t4g.small` tiene trial **750 h/mes hasta el 31 dic 2026** (una VM 24/7). Disco EBS + IPv4 pública (`~$0.005/h` ≈ `$3.6/mes`) **sí pueden facturarse**. Launch.

#### C.3 Elastic IP

Tras Running: VPC → **Elastic IPs** → Allocate (Amazon pool) → Associate a la instancia.

DNS, SSH, whitelist de Atlas y Let’s Encrypt usan **esta** IPv4. Sin Elastic IP, un stop/start cambia la pública.

#### C.4 SSH y Docker

Usuario: `ubuntu`.

```powershell
ssh -i ruta\a\la-clave.pem ubuntu@ELASTIC_IP
```

Si Windows rechaza el `.pem`: `icacls ruta\a\la-clave.pem /inheritance:r /grant:r "$env:USERNAME:(R)"`.

En la VM: Docker Engine + plugin Compose (docs oficiales Ubuntu). Luego clonar repos, TLS y compose: **§ B.3–B.8** (misma estructura `~/plancast/`, mismo `compose.prod.yml`, mismo certbot).

Build en la VM: **`linux/arm64`** (Graviton = ARM, como Ampere).

#### C.5 Atlas, `.env` y DNS

1. Atlas M0 cerca del EC2: si la VM es `us-east-1`, cluster en **Virginia / `us-east-1`**. Network Access: **solo la Elastic IP**.
2. DNS: registro **A** del dominio → Elastic IP (Cloudflare naranja opcional; Nginx sigue terminando TLS o Full SSL).
3. `.env` igual que § B.5 (`PLANCAST_PUBLIC_SPA_BASE_URL=https://TU_DOMINIO`, etc.).
4. Arranque: `docker compose -f compose.prod.yml --env-file .env up -d --build`.

Comprobar: `https://TU_DOMINIO/`, `GET https://TU_DOMINIO/actuator/health` 200, login contra `/api`.

SPA en Netlify + `api.` en Cloudflare **no** es este camino: CORS y dos orígenes (descartado en alcance). Nginx en el EC2 mantiene mismo origen.

### D. Nube (Azure for Students + Cloudflare Tunnel + Atlas) — camino vigente

Decisión en ADR-045. Mismo stack (Nginx + API en la VM, Mongo en Atlas) con dos diferencias respecto de § B/C: **Cloudflare termina HTTPS** y llega a Nginx por un túnel saliente (no se abren 80/443 ni se usa certbot), y la VM es de **1 GiB**, así que las imágenes se buildean **fuera** de la VM.

Se usa `compose.prod.yml` + el override `compose.azure.yml`:

| Override | Por qué |
|----------|---------|
| `api.environment.JAVA_TOOL_OPTIONS` (`API_JAVA_OPTS`) | Heap acotado (`-Xmx300m`, SerialGC) para entrar en 1 GiB; `-XX:+ExitOnOutOfMemoryError` para que un OOM mate la JVM y el restart la levante |
| `api.healthcheck.start_period: 180s` | Arranque lento con 1 GiB + swap |
| `nginx.build.args.NGINX_CONF: nginx.local.conf` | `nginx.prod.conf` redirige a HTTPS y pide certs: detrás del túnel haría loop |
| `nginx.ports` / `nginx.volumes` vacíos | Sin puertos publicados ni certs; el tráfico entra por el túnel |
| servicio `cloudflared` | Conector del túnel; token en `CLOUDFLARE_TUNNEL_TOKEN`, ingress en `deploy/cloudflared/config.yml` (montado read-only) |
| `restart: always` en `api`, `nginx`, `cloudflared` | Se levantan solos si el proceso muere o la VM reinicia (`dockerd` habilitado en systemd) |
| `cloudflared.healthcheck` (`cloudflared tunnel ready`, métricas en `127.0.0.1:20241`) | Detectar túnel sin conexiones al edge |
| servicio `autoheal` + label `autoheal=true` | Docker no reinicia contenedores `unhealthy` (JVM colgada, Nginx con la IP vieja de `api`); `autoheal` los reinicia vía `docker.sock` |

Recursos Azure (suscripción **Azure for Students**, grupo `tp-rg`, región `chilecentral`):

| Recurso | Nombre | Nota |
|---------|--------|------|
| IP pública Standard **estática** | `tp-ip` | Salida a internet de la VM y whitelist de Atlas. No recibe tráfico web. |
| VNet / subnet | `tp-vmVNET` / `tp-vmSubnet` | `10.0.0.0/16` / `10.0.0.0/24` |
| NSG | `tp-vmNSG` | Solo inbound **22**, acotado a la IP de quien administra |
| VM | `tp-vm` | Ubuntu 24.04 x64, `Standard_B2ats_v2` (2 vCPU / 1 GiB) |

#### D.1 VM

```bash
az vm create -g tp-rg -n tp-vm -l chilecentral \
  --image Ubuntu2404 --size Standard_B2ats_v2 \
  --admin-username azureuser --ssh-key-values ~/.ssh/<tu-clave>.pub \
  --vnet-name tp-vmVNET --subnet tp-vmSubnet \
  --nsg tp-vmNSG --public-ip-address tp-ip \
  --os-disk-size-gb 64 --storage-sku Premium_LRS

# SSH solo desde la IP propia (actualizar si cambia)
az network nsg rule update -g tp-rg --nsg-name tp-vmNSG -n default-allow-ssh \
  --source-address-prefixes "$(curl -s https://ifconfig.me)/32"
```

- `Standard_B2ats_v2` entra en los servicios gratis (750 h/mes). El disco de 64 GiB Premium (P6) también. Un disco de 30 GiB sería un P4, que no entra. La IP estática se descuenta del crédito de estudiante.
- **No** abrir 80/443.
- Poner una alerta de presupuesto en Cost Management.

#### D.2 Preparar la VM

```bash
ssh azureuser@<IP_ESTATICA>

curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER            # volver a entrar por SSH

# swap 2 GiB: obligatorio con 1 GiB de RAM
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile
sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
echo 'vm.swappiness=10' | sudo tee /etc/sysctl.d/99-swap.conf && sudo sysctl --system

# repos privados: entrar con `ssh -A` (agent forwarding) y clonar por SSH; la clave no queda en la VM
mkdir -p ~/plancast && cd ~/plancast
git clone git@github.com:ketzeLitvak/tadc-2026.git            # compose + .env; no se buildea acá
git clone git@github.com:ketzeLitvak/tadc-2026-frontend.git   # compose lo referencia como build context
```

#### D.3 Atlas M0

Igual que § B.2, con región lo más cerca posible de `chilecentral`. El proveedor da igual: si Atlas no ofrece M0 en Azure cerca, usar **AWS `sa-east-1` (São Paulo)**. Network Access: **solo la IP estática `tp-ip`**.

En los M0 Atlas fija la versión (hoy **8.0**) y no deja elegir 7.0; ver ADR-045. Con Atlas CLI (`atlas auth login` hecho):

```bash
atlas clusters create plancast --provider AWS --region SA_EAST_1 --tier M0
atlas accessLists create <IP_ESTATICA> --type ipAddress --comment "tp-vm Azure"
atlas dbusers create --username plancast-api --password '<PASSWORD>' --role readWrite@plancast
atlas clusters watch plancast
```

`MONGODB_URI=mongodb+srv://plancast-api:<PASSWORD>@<HOST_DEL_CLUSTER>/plancast?retryWrites=true&w=majority&appName=plancast`. Al escribirla en `.env` con `sed`, escapar los `&` (en el reemplazo de `sed` significan "todo el match").

#### D.4 Cloudflare Tunnel

Se usa el túnel **`oneprofile`** (`5104cc4b-7bd7-4b2a-ac98-aa9d98b55ac9`), que ya existía con el DNS `oneprofile.dev` (CNAME a `<id>.cfargotunnel.com`, proxied). Es un túnel **gestionado localmente**: su ingress no vive en el dashboard sino en `deploy/cloudflared/config.yml` (`oneprofile.dev` → `http://nginx:80`), que el compose monta en el contenedor. Por eso `TUNNEL_TOKEN` solo aporta credenciales.

1. Obtener el token (una vez, desde cualquier máquina con `cloudflared`):
   ```bash
   cloudflared tunnel login                # abre el navegador; deja ~/.cloudflared/cert.pem
   cloudflared tunnel token oneprofile     # → CLOUDFLARE_TUNNEL_TOKEN en .env
   rm ~/.cloudflared/cert.pem              # el cert administra túneles y DNS de la zona: no dejarlo en la VM
   ```
2. Cambiar de hostname o agregar rutas = editar `deploy/cloudflared/config.yml` (la última regla tiene que ser `http_status:404`) y recrear `cloudflared`. Un hostname nuevo necesita su CNAME: `cloudflared tunnel route dns oneprofile <host>` (requiere el cert).
3. Túnel nuevo gestionado desde el dashboard (Zero Trust → Networks → Tunnels): el ingress se define ahí (**Public hostname** → HTTP `nginx:80`) y el mount de `config.yml` sobra.
4. SSL/TLS → Edge Certificates → **Always Use HTTPS** on.
5. Si el webhook de Telegram o k6 reciben 403, revisar **Bot Fight Mode** o agregar una regla WAF que saltee `/api/telegram/webhook`.

#### D.5 Build (fuera de la VM) y envío

Con 1 GiB, Maven + npm no entran en la VM. Buildear en una PC x64, desde la carpeta que contiene ambos repos:

```bash
TAG=20260929-1
docker build --platform linux/amd64 -t plancast-api:$TAG tadc-2026/spring-boot-app
docker build --platform linux/amd64 \
  --build-arg VITE_API_BASE_URL= --build-arg NGINX_CONF=nginx.local.conf \
  --build-arg VITE_CARTO_API_KEY=<key de deploy/.env> \
  -t plancast-nginx:$TAG tadc-2026-frontend

docker save plancast-api:$TAG plancast-nginx:$TAG | gzip \
  | ssh azureuser@<IP_ESTATICA> 'gunzip | docker load'
```

`VITE_CARTO_API_KEY` (tiles del mapa sin marca de agua) es de **build**: Vite la embebe en el bundle, así que cambiarla solo en el `.env` de la VM no alcanza; hay que rebuildear `plancast-nginx`. Se guarda igual en el `.env` de la VM para que un `--build` ahí la tome.

#### D.6 `.env` y arranque

En `deploy/.env`, además de lo de § B.5 (`PLANCAST_PUBLIC_SPA_BASE_URL` y `PLANCAST_TELEGRAM_WEBHOOK_URL` con el hostname del túnel):

```
CLOUDFLARE_TUNNEL_TOKEN=...
API_IMAGE_TAG=20260929-1
NGINX_IMAGE_TAG=20260929-1
VITE_CARTO_API_KEY=...   # la misma usada en el build de § D.5
# API_JAVA_OPTS=...   solo si se cambia el tamaño de la VM
```

```bash
cd ~/plancast/tadc-2026/deploy
docker compose -f compose.prod.yml -f compose.azure.yml --env-file .env up -d --no-build
```

Comprobar: `https://<HOST>/`, `GET https://<HOST>/actuator/health` 200, login contra `/api`. `docker ps` debe mostrar los cuatro contenedores (`api`, `nginx`, `cloudflared`, `autoheal`) `healthy`. Primer ADMIN: `PLANCAST_BOOTSTRAP_ADMIN_ENABLED=true` solo en el primer arranque.

**Estado actual en `tp-vm`: el bootstrap quedó en `true`** (`PLANCAST_BOOTSTRAP_ADMIN_ENABLED=true`, contraseña en `PLANCAST_BOOTSTRAP_ADMIN_PASSWORD` del `.env` de la VM). El admin `admin@plancast.demo` no existía y se creó con el arranque del 2026-09-28. Mientras siga en `true`, cada arranque de `api` lo recrea si falta o lo promueve a ADMIN si perdió el rol. No le cambia la contraseña si ya existe. Para apagarlo: `ENABLED=false`, `PASSWORD` vacío y repetir el `up -d --no-build`.

Memoria: `free -h`, `docker stats`. Si hay OOM (`dmesg | grep -i kill`), bajar `-Xmx` vía `API_JAVA_OPTS`.

#### D.7 Actualizar, rollback y load test

Nueva versión (el runbook `deploy/ACTUALIZAR.md` se retiró al dar de baja la VM): pull en la VM con `ssh -A`, build con nuevo `TAG` como en § D.5, `docker load`, tags en `.env`, `up -d --no-build`). Rollback: volver los tags al anterior (las imágenes viejas quedan en la VM hasta `docker image prune`). Load test: § B.8 contra `https://<HOST>`, con carga moderada (1 GiB y rate limiting de Cloudflare).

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

### DeployEc2Https — happy

**Given** EC2 `t4g.small` (Ubuntu ARM, `us-east-1`) con Nginx+API, Elastic IP, TLS válido, Atlas alcanzable
**When** se abre `https://<host>/`
**Then** SPA carga; login contra `/api` funciona; `GET https://<host>/actuator/health` 200

### WorkersAlwaysOn — happy

**Given** API en la VM (Oracle o EC2) sin requests HTTP durante más de 15 minutos y al menos una actividad que el monitor deba evaluar
**When** llega el tick `@Scheduled` del monitor (intervalo ADR-020)
**Then** el job corre (log y/o efecto en persistencia/notificaciones); el proceso Java no estaba dormido

### NginxMismoOrigen — happy

**Given** build de SPA con `VITE_API_BASE_URL` vacío y Nginx de F-009
**When** el browser pide `/api/auth/login` al mismo host que la SPA
**Then** Nginx proxea a `api:8080`; no hace falta CORS de origen cruzado para el flujo normal

### AtlasRegion — happy

**Given** el paso a paso de esta feature (Atlas)
**When** se crea el cluster M0
**Then** la región documentada coincide (o es la más cercana) con la VM (home OCI o región AWS); whitelist incluye la IP pública de la VM (Elastic IP en EC2; no usar `0.0.0.0/0` salvo nota explícita de riesgo)

### TelegramWebhookNube — happy

**Given** las tres variables Telegram seteadas con `PLANCAST_TELEGRAM_WEBHOOK_URL=https://<host>/api/telegram/webhook`
**When** arranca la API en la VM de nube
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

- **Por qué no Render/Koyeb free:** scale-to-zero (15 min / 1 h). El JVM se apaga y `@Scheduled` no dispara. 512 MB es justo para Java 21. Oracle Ampere o EC2 `t4g.small` (2 GB) son always-on y tienen RAM para Nginx + API (API Docker ~360 MiB RSS idle).
- **Por qué Mongo no está en la VM:** no es un ahorro de CPU relevante. Atlas cubre persistencia si se recrea la VM. Latencia: cluster Atlas cerca de la VM (São Paulo con OCI GRU; Virginia con EC2 `us-east-1`).
- **Por qué Nginx no se va a otro host:** ~20 MB; el `nginx.conf` ya proxea `/api` y `/actuator`. Partirlo implica CORS y dos URLs (Netlify + `api.` Cloudflare descartado).
- **ARM64:** buildear en la VM (Ampere o Graviton `t4g`) o `docker build --platform linux/arm64`. Imágenes base actuales (`eclipse-temurin`, `nginx`, `node`) publican `arm64`.
- **OCI:** security list / NSG con ingress 80 y 443; SSH; capacidad Ampere a veces falta (reintentar AD; São Paulo tiene un solo AD). Micros AMD E2.1 (1 GB) **no** sirven para este stack. Oracle puede reclamar VMs Always Free idle varios días. Una segunda cuenta Free Tier de la misma persona está prohibida; otro compañero puede abrir tenancy en Ashburn.
- **AWS EC2:** `t4g.small` + Ubuntu ARM + Elastic IP; security group 22/80/443. Trial cómputo 750 h/mes hasta 31 dic 2026; EBS e IPv4 pública pueden costar. No `t3.micro`. Paso a paso en § C.
- **Atlas M0:** ~512 MB storage, shared CPU. Whitelist la IPv4 pública de la VM. URI en `MONGODB_URI` → `spring.mongodb.uri`.
- Mismo JAR local y cloud (ADR-011). Config: `application-prod.properties` + env. No YAML de Spring.
- Load test consigna: `deploy/k6/health.js` (comando en § Despliegue paso a paso).
- Dev diario sigue siendo F-011/ADR-026: `./mvnw spring-boot:run` + Mongo compose del módulo. Este F-016 es el stack **producción-like** y la VM.
- **Implementación:** compose en `deploy/`; persistencia ya es solo Mongo (no hay switch `plancast.persistence`). Compose local verificado (health 200 + `/api` vía Nginx). URL HTTPS y el tick del monitor tras 15 min sin HTTP quedan al apply (Oracle § B o EC2 § C).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | Infra; SPA existente detrás de Nginx |
