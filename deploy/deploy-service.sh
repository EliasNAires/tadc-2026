#!/usr/bin/env bash
# Despliega en la VM de Azure un tag de imagen ya publicado en GHCR. Lo llama el CI por SSH
# (ver ACTUALIZAR.md); también sirve a mano para rollback:
#   ~/plancast/tadc-2026/deploy/deploy-service.sh <api|nginx> <tag>
#
# Credenciales de GHCR: el CI manda por stdin su GITHUB_TOKEN (vence al terminar el job) y
# GHCR_USER en el entorno. Se usan en un DOCKER_CONFIG temporal: no queda nada guardado en la VM.
# A mano, sin stdin, solo funciona con tags que ya estén cargados en la VM.
#
# Cambia API_IMAGE_TAG o NGINX_IMAGE_TAG en .env y levanta el stack (bajando la imagen si falta). Si el
# servicio no queda healthy, restaura el .env anterior y sale con error.
set -euo pipefail

service=${1:-}
tag=${2:-}

case "$service" in
  api) var=API_IMAGE_TAG ;;
  nginx) var=NGINX_IMAGE_TAG ;;
  *) echo "uso: $0 <api|nginx> <tag>" >&2; exit 2 ;;
esac
if [[ ! "$tag" =~ ^[A-Za-z0-9._-]+$ ]]; then
  echo "tag inválido: '$tag'" >&2
  exit 2
fi

cd "$(dirname "$0")"

# Los dos repos pueden desplegar a la vez y ambos editan el mismo .env.
exec 9>/tmp/plancast-deploy.lock
flock 9

if [ -n "${GHCR_USER:-}" ] && [ ! -t 0 ]; then
  DOCKER_CONFIG=$(mktemp -d)
  export DOCKER_CONFIG
  trap 'rm -rf "$DOCKER_CONFIG"' EXIT
  docker login ghcr.io -u "$GHCR_USER" --password-stdin > /dev/null
fi

compose=(docker compose -f compose.prod.yml -f compose.azure.yml --env-file .env)

backup=".env.bak-$(date +%Y%m%d%H%M%S)"
cp .env "$backup"
if grep -q "^$var=" .env; then
  sed -i "s/^$var=.*/$var=$tag/" .env
else
  echo "$var=$tag" >> .env
fi

wait_healthy() {
  local container status
  container=$("${compose[@]}" ps -q "$service")
  # La API tarda ~1 min en arrancar en la VM chica.
  for _ in $(seq 60); do
    status=$(docker inspect -f '{{.State.Health.Status}}' "$container" 2>/dev/null || echo missing)
    if [ "$status" = healthy ]; then
      return 0
    fi
    sleep 5
  done
  return 1
}

echo "==> $service: $var=$tag"
# --pull missing: baja de GHCR solo si el tag no está ya cargado (plan B: docker load a mano).
"${compose[@]}" up -d --no-build --pull missing

if ! wait_healthy; then
  echo "==> $service no quedó healthy; últimos logs:" >&2
  "${compose[@]}" logs --tail 80 "$service" >&2 || true
  echo "==> rollback a $backup" >&2
  cp "$backup" .env
  "${compose[@]}" up -d --no-build
  exit 1
fi

echo "==> $service healthy con $tag"
# Imágenes viejas sin uso: rollback más atrás que esto vuelve a bajar el tag de GHCR.
docker image prune -af --filter "until=240h" > /dev/null
ls -1t .env.bak-* 2>/dev/null | tail -n +11 | xargs -r rm --
