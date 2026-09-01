#!/usr/bin/env bash
# Crea usuarios demo (admin + user1..user3) y actividades de ejemplo en CABA.
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
PASSWORD="${PASSWORD:-password123}"
MONGO_URI="${MONGO_URI:-mongodb://localhost:27017/plancast}"
SKIP_MONGO="${SKIP_MONGO:-0}"

SCHEDULE_INDEX=0
DAY_OFFSETS=(7 10 14 18 21 24 28 32 35 40)

step() { printf '\n==> %s\n' "$1"; }

api() {
  local method="$1"
  local path="$2"
  local body="${3:-}"
  local token="${4:-}"
  local tmp
  tmp="$(mktemp)"
  local code
  local args=(-sS -w "%{http_code}" -o "$tmp" -H "Accept: application/json")
  if [[ -n "$token" ]]; then
    args+=(-H "Authorization: Bearer $token")
  fi
  if [[ -n "$body" ]]; then
    args+=(-H "Content-Type: application/json" -d "$body")
  fi
  code="$(curl "${args[@]}" -X "$method" "$BASE_URL$path")"
  if [[ "$code" -ge 400 ]]; then
    echo "HTTP $code $path" >&2
    cat "$tmp" >&2
    rm -f "$tmp"
    return 1
  fi
  cat "$tmp"
  rm -f "$tmp"
}

next_schedule_utc() {
  SCHEDULE_INDEX=$((SCHEDULE_INDEX + 1))
  local days="${DAY_OFFSETS[$(( (SCHEDULE_INDEX - 1) % ${#DAY_OFFSETS[@]} ))]}"
  local hour=$((8 + (SCHEDULE_INDEX * 3) % 12))
  if date -u -v+"${days}d" +%Y-%m-%dT%H:%M:%SZ >/dev/null 2>&1; then
    date -u -v+"${days}d" -v"${hour}H" -v0M -v0S +%Y-%m-%dT%H:%M:%SZ
  else
    date -u -d "+${days} days ${hour}:00:00" +%Y-%m-%dT%H:%M:%SZ
  fi
}

get_or_create_user() {
  local email="$1"
  local label="$2"
  step "Usuario $label ($email)"
  local resp
  if resp="$(api POST /api/auth/signup "{\"email\":\"$email\",\"password\":\"$PASSWORD\"}" 2>/dev/null)"; then
    echo "  Registrado"
    echo "$resp"
    return
  fi
  echo "  Ya existía — login"
  api POST /api/auth/login "{\"email\":\"$email\",\"password\":\"$PASSWORD\"}"
}

extract_token() {
  python3 -c "import json,sys; print(json.load(sys.stdin)['token'])" 2>/dev/null \
    || python -c "import json,sys; print(json.load(sys.stdin)['token'])"
}

promote_admin() {
  local email="$1"
  if [[ "$SKIP_MONGO" == "1" ]]; then
    echo "  SKIP_MONGO=1: admin queda con rol USER."
    return
  fi
  if ! command -v mongosh >/dev/null 2>&1; then
    echo "  mongosh no encontrado: admin queda con rol USER."
    return
  fi
  if mongosh "$MONGO_URI" --quiet --eval "db.users.updateOne({ email: '$email' }, { \$set: { role: 'ADMIN' } })"; then
    echo "  Rol ADMIN asignado en MongoDB."
  else
    echo "  No se pudo promover admin en MongoDB."
  fi
}

create_activity() {
  local token="$1"
  local payload="$2"
  local resp
  resp="$(api POST /api/activities "$payload" "$token")"
  local title
  title="$(echo "$resp" | python3 -c "import json,sys; print(json.load(sys.stdin).get('title','?'))" 2>/dev/null \
    || echo "$resp" | python -c "import json,sys; print(json.load(sys.stdin).get('title','?'))")"
  echo "  Actividad: $title"
}

activity_json() {
  local title="$1" desc="$2" type="$3" loc="$4" lat="$5" lon="$6"
  local when
  when="$(next_schedule_utc)"
  cat <<EOF
{"title":"$title","description":"$desc","activityType":"$type","locationName":"$loc","latitude":$lat,"longitude":$lon,"scheduledAt":"$when","minParticipants":2,"maxParticipants":12,"warningAnticipation":"PT24H","joinClosesHoursBefore":24,"leaveClosesHoursBefore":12,"votingClosesHoursBefore":12,"requiredQuorum":2,"maxRainProbability":40,"minTemperature":8,"maxTemperature":32,"maxWindSpeed":35,"maxDaysAfter":7,"allowedFrom":"09:00:00","allowedTo":"20:00:00"}
EOF
}

echo ""
echo "PlanCast — seed demo (API: $BASE_URL)"
echo ""

declare -A TOKENS
for spec in "admin:admin@plancast.demo" "user1:user1@plancast.demo" "user2:user2@plancast.demo" "user3:user3@plancast.demo"; do
  key="${spec%%:*}"
  email="${spec#*:}"
  resp="$(get_or_create_user "$email" "$key")"
  TOKENS[$key]="$(echo "$resp" | extract_token)"
done

step "Promover admin@plancast.demo a ADMIN"
promote_admin "admin@plancast.demo"

step "Actividades de admin"
create_activity "${TOKENS[admin]}" "$(activity_json "Yoga techado en Usina del Arte" "Clase de yoga para principiantes." TECHADA "Usina del Arte, La Boca" -34.6380 -58.3645)"
create_activity "${TOKENS[admin]}" "$(activity_json "Caminata mixta por Puerto Madero" "Paseo con tramo cubierto si llueve." MIXTA "Puerto Madero, CABA" -34.6118 -58.3619)"

step "Actividades de user1"
create_activity "${TOKENS[user1]}" "$(activity_json "Running matutino en Palermo" "Ritmo moderado por los lagos." AIRE_LIBRE "Palermo, CABA" -34.5711 -58.4233)"
create_activity "${TOKENS[user1]}" "$(activity_json "Picnic en Parque Centenario" "Traé tu mantita y algo para compartir." AIRE_LIBRE "Parque Centenario, Caballito" -34.6060 -58.4370)"

step "Actividades de user2"
create_activity "${TOKENS[user2]}" "$(activity_json "Meetup tech en Microcentro" "Charla corta y networking." TECHADA "Microcentro, CABA" -34.6037 -58.3816)"
create_activity "${TOKENS[user2]}" "$(activity_json "Fotografía al atardecer en Recoleta" "Salida grupal de fotografía urbana." AIRE_LIBRE "Recoleta, CABA" -34.5875 -58.3932)"

step "Actividades de user3"
create_activity "${TOKENS[user3]}" "$(activity_json "Feria y mate en San Telmo" "Recorrido por la feria de antigüedades." MIXTA "San Telmo, CABA" -34.6205 -58.3716)"
create_activity "${TOKENS[user3]}" "$(activity_json "Bicicleta en Barrancas de Belgrano" "Pedaleada suave por senderos." AIRE_LIBRE "Belgrano, CABA" -34.5632 -58.4567)"

echo ""
echo "Listo."
echo ""
echo "Credenciales (password: $PASSWORD):"
echo "  admin   admin@plancast.demo"
echo "  user1   user1@plancast.demo"
echo "  user2   user2@plancast.demo"
echo "  user3   user3@plancast.demo"
echo ""
