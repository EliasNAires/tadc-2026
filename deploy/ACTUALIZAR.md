# Pasar una actualización a producción (Azure)

Cómo llevar cambios nuevos de `tadc-2026` y `tadc-2026-frontend` a la VM de producción. El armado inicial de la VM, el túnel y Atlas están en [`docs/features/e3-despliegue-nube.md`](../docs/features/e3-despliegue-nube.md) § D; este documento asume que eso ya existe.

## Datos del servidor

| | |
|---|---|
| VM | `tp-vm` (grupo `tp-rg`, `chilecentral`), 1 GiB de RAM |
| IP pública | `57.156.62.34` (estática, `tp-ip`). Si cambia: `az vm list-ip-addresses -g tp-rg -o table` |
| Usuario SSH | `azureuser`, con la clave `~/.ssh/id_ed25519` de la PC |
| Repos en la VM | `~/plancast/tadc-2026` y `~/plancast/tadc-2026-frontend` |
| Compose | `~/plancast/tadc-2026/deploy`: `compose.prod.yml` + `compose.azure.yml` + `.env` |
| URL pública | `https://oneprofile.dev` (Cloudflare Tunnel; la VM no expone 80/443) |

Reglas:

- **Las imágenes se buildean en la PC**, no en la VM: con 1 GiB, Maven y npm no entran.
- **La VM no tiene clave de GitHub.** Los repos son privados: para `git pull` hay que entrar con `ssh -A` (agent forwarding) teniendo la clave cargada en el agente local. La clave nunca se copia a la VM.
- Todo cambio de compose, config o `.env` que se haga en la VM tiene que estar también en este repo.

## Paso a paso

Todo se corre desde la PC, parado en la carpeta que contiene ambos repos (`tadc-2026/` y `tadc-2026-frontend/`).

### 1. Traer los cambios en la PC

```bash
git -C tadc-2026 pull
git -C tadc-2026-frontend pull
```

### 2. Actualizar los repos en la VM

```bash
eval "$(ssh-agent -s)"; ssh-add ~/.ssh/id_ed25519     # si no hay agente corriendo

ssh -A azureuser@57.156.62.34 'cd ~/plancast \
  && git -C tadc-2026 status -sb && git -C tadc-2026-frontend status -sb \
  && git -C tadc-2026 pull --ff-only && git -C tadc-2026-frontend pull --ff-only'
```

Si `status` muestra archivos modificados (` M ...`), alguien cambió algo a mano en la VM. Antes de pisarlo, comparar con `git diff` y confirmar que ese cambio ya está en `origin/main` (o subirlo al repo). Recién ahí `git checkout -- <archivo>` y repetir el pull. Los `.env.bak-*` sin trackear son backups y se dejan.

### 3. Buildear las imágenes en la PC

Tag nuevo por release: `AAAAMMDD-N` (fecha + número del día).

```bash
TAG=20260929-1
CARTO_KEY=...   # valor de VITE_CARTO_API_KEY en el .env de la VM

docker build --platform linux/amd64 -t plancast-api:$TAG tadc-2026/spring-boot-app

docker build --platform linux/amd64 \
  --build-arg VITE_API_BASE_URL= \
  --build-arg NGINX_CONF=nginx.local.conf \
  --build-arg VITE_CARTO_API_KEY=$CARTO_KEY \
  -t plancast-nginx:$TAG tadc-2026-frontend
```

- `--platform linux/amd64`: la VM es x64.
- `NGINX_CONF=nginx.local.conf`: detrás del túnel Nginx sirve HTTP; `nginx.prod.conf` redirigiría a HTTPS y haría loop.
- **Toda variable `VITE_*` es de build**: Vite la embebe en el JS. Tiene que pasarse como `--build-arg`; cargarla solo en el `.env` de la VM no tiene efecto sobre una imagen ya buildeada. Si se agrega una `VITE_*` nueva, sumarla acá, al `Dockerfile` del frontend y a `compose.prod.yml`.

Para obtener la key sin copiarla a mano:

```bash
CARTO_KEY=$(ssh azureuser@57.156.62.34 'grep ^VITE_CARTO_API_KEY= ~/plancast/tadc-2026/deploy/.env | cut -d= -f2-')
```

### 4. Mandar las imágenes a la VM

```bash
docker save plancast-api:$TAG plancast-nginx:$TAG | gzip \
  | ssh azureuser@57.156.62.34 'gunzip | docker load'
```

Tiene que terminar con `Loaded image: plancast-api:$TAG` y `Loaded image: plancast-nginx:$TAG`.

### 5. Apuntar el `.env` al tag nuevo y levantar

```bash
ssh azureuser@57.156.62.34 "cd ~/plancast/tadc-2026/deploy \
  && cp .env .env.bak-\$(date +%Y%m%d%H%M) \
  && sed -i 's/^API_IMAGE_TAG=.*/API_IMAGE_TAG=$TAG/; s/^NGINX_IMAGE_TAG=.*/NGINX_IMAGE_TAG=$TAG/' .env \
  && docker compose -f compose.prod.yml -f compose.azure.yml --env-file .env up -d --no-build"
```

`--no-build` es obligatorio: sin él Compose intentaría buildear en la VM. Solo se recrean `api` y `nginx`; `cloudflared` y `autoheal` siguen corriendo. La API tarda ~1 minuto en quedar `healthy`.

Si la actualización trae **variables de entorno nuevas** (revisar el diff de `deploy/.env.example`), agregarlas al `.env` de la VM en este mismo paso, antes del `up`.

### 6. Verificar

```bash
ssh azureuser@57.156.62.34 'docker ps --format "{{.Names}} {{.Image}} {{.Status}}"'
curl -s https://oneprofile.dev/actuator/health          # 200 {"status":"UP"}
```

- Los cuatro contenedores (`api`, `nginx`, `cloudflared`, `autoheal`) en `healthy`, y `api` / `nginx` con el tag nuevo.
- Abrir `https://oneprofile.dev`, loguearse y probar lo que cambió.
- Logs si algo falla: `ssh azureuser@57.156.62.34 'docker logs --tail 100 plancast-api-1'`.

## Rollback

Las imágenes anteriores siguen cargadas en la VM. Volver los tags al anterior y levantar de nuevo:

```bash
PREV=20260926-1
ssh azureuser@57.156.62.34 "cd ~/plancast/tadc-2026/deploy \
  && sed -i 's/^API_IMAGE_TAG=.*/API_IMAGE_TAG=$PREV/; s/^NGINX_IMAGE_TAG=.*/NGINX_IMAGE_TAG=$PREV/' .env \
  && docker compose -f compose.prod.yml -f compose.azure.yml --env-file .env up -d --no-build"
```

Tags cargados: `ssh azureuser@57.156.62.34 'docker images | grep plancast'`.

## Limpieza

Cada release suma ~450 MB (API ~370 MB + Nginx ~80 MB). Con el nuevo tag funcionando, conservar el anterior (para rollback) y borrar los más viejos:

```bash
ssh azureuser@57.156.62.34 'docker rmi plancast-api:<TAG_VIEJO> plancast-nginx:<TAG_VIEJO>'
```

## Historial de releases

| Tag | Fecha | Contenido |
|-----|-------|-----------|
| `20260926-1` | 2026-09-26 | Primer despliegue en Azure |
| `20260929-1` | 2026-09-29 | Concurrencia en votaciones y signup, timeouts HTTP, `VITE_CARTO_API_KEY` |
