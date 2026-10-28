#!/bin/sh
# Primera vez en una VM (o en local): levanta el contenedor y completa el login.
# La sesión queda en deploy/legacy-weather-session. Los arranques siguientes
# restauran esa carpeta y no vuelven a pedir Google.
# Uso, desde deploy/:
#   ./legacy-up.sh
#   ./legacy-up.sh compose.legacy.restart.yml

set -e
cd "$(dirname "$0")"
compose_file="${1:-compose.legacy.yml}"

docker compose -f "$compose_file" up -d --build
exec python3 legacy-oauth-relay.py "$compose_file"
