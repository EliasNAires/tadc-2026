# Pasar una actualización a producción (Azure)

Cómo llegan los cambios de `tadc-2026` y `tadc-2026-frontend` a la VM de producción. El armado inicial de la VM, el túnel y Atlas están en [`docs/features/e3-despliegue-nube.md`](../docs/features/e3-despliegue-nube.md) § D; este documento asume que eso ya existe.

## Datos del servidor

| | |
|---|---|
| VM | `tp-vm` (grupo `tp-rg`, `chilecentral`), 1 GiB de RAM |
| IP pública | `57.156.62.34` (estática, `tp-ip`). Si cambia: `az vm list-ip-addresses -g tp-rg -o table` y actualizar el secret `VM_HOST` |
| Usuario SSH | `azureuser`. Puerto 22 abierto a todo internet (regla `default-allow-ssh` del NSG `tp-vmNSG`) porque los runners de GitHub cambian de IP; la VM solo acepta clave, sin contraseña |
| Repo en la VM | `~/plancast/tadc-2026` (solo por `deploy/`: compose, `.env`, `deploy-service.sh`) |
| Compose | `~/plancast/tadc-2026/deploy`: `compose.prod.yml` + `compose.azure.yml` + `.env` |
| Imágenes | `ghcr.io/eliasnaires/plancast-api` y `ghcr.io/eliasnaires/plancast-nginx` (privadas) |
| URL pública | `https://oneprofile.dev` (Cloudflare Tunnel; la VM no expone 80/443) |

## Flujo normal: push a `main`

Cada repo tiene `.github/workflows/ci-cd.yml`:

| Evento | Qué corre |
|---|---|
| PR | `test`: backend `./mvnw verify`; frontend `lint`, `format:check`, `test:run`, `build` |
| Push a `main` | `test` → `image` (build y push a GHCR con tag `AAAAMMDD-<sha7>` y `main`) → `deploy` |
| Manual con `tag` | Solo `deploy` de ese tag (rollback) |

`deploy` entra por SSH a la VM y corre `deploy/deploy-service.sh <api|nginx> <tag>`. El script:

1. cambia `API_IMAGE_TAG` / `NGINX_IMAGE_TAG` en `.env` (backup en `.env.bak-*`),
2. hace `docker compose ... up -d --no-build --pull missing`,
3. espera hasta 5 min a que el servicio quede `healthy`; si no, **vuelve al `.env` anterior** (rollback automático) y el job falla,
4. borra imágenes sin uso de más de 10 días y deja los últimos 10 backups del `.env`.

Después el job verifica por SSH la API a través de Nginx y que el túnel de Cloudflare esté `healthy` (desde GitHub no se puede pegarle a `https://oneprofile.dev`: Cloudflare responde 403 a IPs de datacenter). El historial de deploys queda en GitHub → **Deployments → production**.

En el backend solo disparan deploy los push que tocan `spring-boot-app/` o el workflow; en el frontend, todos menos los que solo tocan `docs/` o `*.md`.

Reglas:

- **Las imágenes se buildean en GitHub Actions**, nunca en la VM (1 GiB: Maven y npm no entran).
- **Toda variable `VITE_*` es de build**: Vite la embebe en el JS. Va como `build-args` en el workflow del frontend (y como secret si es sensible). Si se agrega una `VITE_*` nueva, sumarla ahí, al `Dockerfile` del frontend y a `compose.prod.yml`.
- **Cambios en `deploy/` no se aplican solos.** El CI solo cambia tags. Si cambia `compose.*.yml`, `cloudflared/config.yml`, `deploy-service.sh` o hay variables nuevas en `.env.example`, hay que hacer el [paso manual](#cambios-en-deploy).
- Todo cambio de compose, config o `.env` que se haga en la VM tiene que estar también en este repo.

## Rollback

Desde GitHub, en el repo del servicio a volver atrás: **Actions → CI/CD → Run workflow**, rama `main`, `tag` = el tag anterior (lo ves en Deployments, en el `.env.bak-*` de la VM o en el paquete de GHCR).

O por SSH, que no depende de Actions. Sin el token del CI no puede bajar de GHCR: sirve para tags que todavía estén cargados en la VM (los de los últimos ~10 días; `docker images | grep plancast`):

```bash
ssh azureuser@57.156.62.34 'plancast/tadc-2026/deploy/deploy-service.sh api 20261012-abc1234'
```

El rollback cambia la imagen que corre, no el código: `main` sigue con el commit malo y el próximo push lo vuelve a desplegar. Después del rollback, arreglarlo o `git revert <commit>` y pushear. Tampoco revierte datos que la versión nueva haya escrito en Mongo.

## Cambios en `deploy/`

La VM no tiene clave de GitHub. Para `git pull` hay que entrar con `ssh -A` (agent forwarding) con tu clave cargada en el agente local; la clave nunca se copia a la VM.

```bash
eval "$(ssh-agent -s)"; ssh-add ~/.ssh/id_ed25519     # si no hay agente corriendo

ssh -A azureuser@57.156.62.34 'cd ~/plancast/tadc-2026 && git status -sb && git pull --ff-only'
```

Si `status` muestra archivos modificados (` M ...`), alguien cambió algo a mano en la VM. Antes de pisarlo, comparar con `git diff` y confirmar que ese cambio ya está en `origin/main` (o subirlo al repo). Recién ahí `git checkout -- <archivo>` y repetir el pull. Los `.env.bak-*` sin trackear son backups y se dejan.

Variables nuevas: agregarlas al `.env` de la VM (`nano ~/plancast/tadc-2026/deploy/.env`). Para aplicar sin cambiar tags:

```bash
ssh azureuser@57.156.62.34 'cd ~/plancast/tadc-2026/deploy \
  && docker compose -f compose.prod.yml -f compose.azure.yml --env-file .env up -d --no-build'
```

### Proveedor legacy (F-028, ADR-050)

`legacy-lb` y `legacy-weather` no tienen workflow de CI propio (`ci-cd.yml` solo buildea y despliega `spring-boot-app/`; cambios bajo `deploy/` no disparan `image` ni `deploy`, a propósito, ver arriba). Llegan a la VM por el mismo `git pull` que cualquier otro archivo de `deploy/`:

- `deploy/legacy-lb/haproxy.cfg` — `legacy-lb` usa la imagen oficial `haproxy:3.0-alpine` (sin build); el `git pull` ya deja el archivo nuevo, y el `docker compose ... up -d --no-build` de arriba lo remonta (el volumen es `:ro`, el contenido se toma al reiniciar el contenedor).
- `deploy/weather-provider-bins/` (Dockerfile, binarios, `entrypoint.sh`) — a diferencia de `api`/`nginx`, esta imagen no se buildea en GitHub Actions ni se publica en GHCR: es un `debian:bookworm-slim` con `apt-get install socat` y un binario ya compilado, sin Maven ni npm, así que entra sin problema en la VM de 1 GiB. Se buildea ahí mismo, sumando `--build` para ese servicio:

```bash
ssh azureuser@57.156.62.34 'cd ~/plancast/tadc-2026/deploy \
  && docker compose -f compose.prod.yml -f compose.azure.yml --env-file .env up -d --build legacy-weather legacy-lb'
```

- `deploy/legacy-weather-session/` (sesión de Google ya logueada) y `.env` (con `PLANCAST_LEGACY_WEATHER_TOKEN` y `LEGACY_REPLICAS`) **no viajan por git ni por CI**: se copian a mano por `scp` una sola vez, como la siembra inicial (`deploy/README.md` § Proveedor legacy). `deploy/.gitignore` los deja afuera del repo; ninguna corrida de CI los toca ni los sobrescribe.

## Verificar a mano

```bash
ssh azureuser@57.156.62.34 'docker ps --format "{{.Names}} {{.Image}} {{.Status}}"'
curl -s https://oneprofile.dev/actuator/health          # 200 {"status":"UP"}
```

- Los cuatro contenedores (`api`, `nginx`, `cloudflared`, `autoheal`) en `healthy`, y `api` / `nginx` con el tag esperado.
- Logs si algo falla: `ssh azureuser@57.156.62.34 'docker logs --tail 100 plancast-api-1'`.

## Configuración inicial del CI/CD (una sola vez)

Hecha el 2026-10-12. Hace falta ser admin de los dos repos (dueño: `EliasNAires`) y tener SSH a la VM.

### 1. Clave SSH del CI

En tu PC, una clave nueva solo para GitHub Actions (sin passphrase):

```bash
ssh-keygen -t ed25519 -N "" -C plancast-ci -f ~/.ssh/plancast-ci
ssh-copy-id -i ~/.ssh/plancast-ci.pub azureuser@57.156.62.34
ssh -i ~/.ssh/plancast-ci azureuser@57.156.62.34 'echo ok'   # tiene que imprimir ok
ssh-keyscan -t ed25519 57.156.62.34 > /tmp/plancast-known-hosts
```

### 2. Secrets en GitHub

En **cada repo** → Settings → Secrets and variables → Actions → New repository secret:

| Secret | Valor | Repos |
|---|---|---|
| `VM_HOST` | `57.156.62.34` | ambos |
| `VM_USER` | `azureuser` | ambos |
| `VM_SSH_KEY` | contenido de `~/.ssh/plancast-ci` (privada, con las líneas `BEGIN`/`END`) | ambos |
| `VM_KNOWN_HOSTS` | contenido de `/tmp/plancast-known-hosts` | ambos |
| `VITE_CARTO_API_KEY` | `ssh azureuser@57.156.62.34 'grep ^VITE_CARTO_API_KEY= ~/plancast/tadc-2026/deploy/.env \| cut -d= -f2-'` | frontend |

Con `gh` es más rápido (repetir con `-R EliasNAires/tadc-2026-frontend` y sumar la key de CARTO):

```bash
R=EliasNAires/tadc-2026
gh secret set VM_HOST -R $R -b 57.156.62.34
gh secret set VM_USER -R $R -b azureuser
gh secret set VM_SSH_KEY -R $R < ~/.ssh/plancast-ci
gh secret set VM_KNOWN_HOSTS -R $R < /tmp/plancast-known-hosts
```

Después, borrar `~/.ssh/plancast-ci` de tu PC si no lo vas a usar: queda solo en GitHub.

### 3. Acceso de la VM a GHCR

No hace falta configurar nada. Las imágenes son privadas, pero el job `deploy` le manda a la VM por stdin su `GITHUB_TOKEN` (permiso `packages: read`, vence al terminar el job). `deploy-service.sh` hace el `docker login` en un `DOCKER_CONFIG` temporal que borra al salir: en la VM no queda ninguna credencial.

### 4. Subir los workflows

Commit y push a `main` de los cambios del CI en `tadc-2026` (workflow, `compose.prod.yml`, `deploy-service.sh`). En Actions corre `test` → `image`. El `deploy` de este primer push puede fallar si la VM todavía no tiene el paso 5: no rompe nada, se re-corre después.

### 5. Pasar la VM a las imágenes de GHCR

Traer los cambios de `deploy/` (ver [Cambios en `deploy/`](#cambios-en-deploy); si el repo se transfirió, antes `git -C ~/plancast/tadc-2026 remote set-url origin git@github.com:EliasNAires/tadc-2026.git`) y después, en la VM:

```bash
cd ~/plancast/tadc-2026/deploy
chmod +x deploy-service.sh
source <(grep -E '^(API|NGINX)_IMAGE_TAG=' .env)
# Las imágenes que corren hoy, con el nombre de GHCR, para no tener que bajarlas
docker tag plancast-api:$API_IMAGE_TAG     ghcr.io/eliasnaires/plancast-api:$API_IMAGE_TAG
docker tag plancast-nginx:$NGINX_IMAGE_TAG ghcr.io/eliasnaires/plancast-nginx:$NGINX_IMAGE_TAG
cp .env .env.bak-pre-ci
printf 'API_IMAGE=ghcr.io/eliasnaires/plancast-api\nNGINX_IMAGE=ghcr.io/eliasnaires/plancast-nginx\n' >> .env
docker compose -f compose.prod.yml -f compose.azure.yml --env-file .env config --images   # tienen que salir los ghcr.io
docker compose -f compose.prod.yml -f compose.azure.yml --env-file .env up -d --no-build
```

En GitHub, en el run del paso 4: **Re-run failed jobs** (o Run workflow sin `tag`). Tiene que terminar en verde con la API en el tag nuevo.

### 6. Frontend

Commit y push a `main` de `.github/workflows/ci-cd.yml` en `tadc-2026-frontend`. Verificar que el deploy de `nginx` termine en verde y que `https://oneprofile.dev` cargue el mapa (prueba de que `VITE_CARTO_API_KEY` llegó al build).

El clon de `tadc-2026-frontend` en la VM ya no se usa; se puede borrar.

### 7. Sin PRs

El equipo pushea directo a `main`. La red de seguridad son los tests: si fallan, no se buildea ni se despliega, y el commit queda con ❌ en GitHub. Para ver el estado: pestaña **Actions** del repo, o `gh run list` / `gh run watch`.

## Plan B: sin GitHub Actions

Si Actions no anda (minutos agotados, caída), se puede buildear en la PC y mandar la imagen. Desde la carpeta que contiene ambos repos:

```bash
TAG=$(date +%Y%m%d)-manual1
docker build --platform linux/amd64 -t ghcr.io/eliasnaires/plancast-api:$TAG tadc-2026/spring-boot-app
docker save ghcr.io/eliasnaires/plancast-api:$TAG | gzip | ssh azureuser@57.156.62.34 'gunzip | docker load'
ssh azureuser@57.156.62.34 "plancast/tadc-2026/deploy/deploy-service.sh api $TAG"
```

Para el frontend, igual con estos args (la key se saca del `.env` de la VM como en la tabla de secrets):

```bash
docker build --platform linux/amd64 \
  --build-arg VITE_API_BASE_URL= \
  --build-arg NGINX_CONF=nginx.local.conf \
  --build-arg VITE_CARTO_API_KEY=$CARTO_KEY \
  -t ghcr.io/eliasnaires/plancast-nginx:$TAG tadc-2026-frontend
```

Como el tag ya está cargado, `deploy-service.sh` no intenta bajarlo de GHCR.

## Historial de releases

Desde el CI/CD, el historial está en GitHub → Deployments. Releases manuales previas:

| Tag | Fecha | Contenido |
|-----|-------|-----------|
| `20260926-1` | 2026-09-26 | Primer despliegue en Azure |
| `20260929-1` | 2026-09-29 | Concurrencia en votaciones y signup, timeouts HTTP, `VITE_CARTO_API_KEY` |
