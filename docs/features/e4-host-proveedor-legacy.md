# Feature: Hostear el proveedor de clima legacy

- **ID:** F-028
- **Entrega:** 4
- **Estado:** Done
- **Casos de uso:** operación del binario heredado (entrega 4, hosting)
- **ADR relacionados:** ADR-011, ADR-016 (secretos fuera del repo), ADR-045, ADR-050 (topología de red: réplicas detrás de HAProxy).

## Descripción

El binario de Humedad, Datos y Pronósticos S.A. corre como un servicio más del Compose, en local y en la nube. Si el proceso muere, vuelve a levantarse solo. No queda publicado en Internet: solo la API lo consume. La sesión de Google y el token de API no se versionan.

Descubrir cómo falla es parte de esta feature. El resultado de esa exploración es un único documento, `docs/legacy-weather-provider.md`, que reemplaza a la documentación heredada (incompleta) con lo que se confirmó ejecutando el binario. Lo que no se reprodujo no entra como hecho.

## Alcance

### Incluye
- Imagen y servicio Compose `legacy-weather` a partir de `deploy/weather-provider-bins/bin/` (`tacs-linux-amd64` o `tacs-linux-arm64` según el host). No copiar `__MACOSX`. El binario lo provee la cátedra y no se versiona.
- Réplicas de `legacy-weather` (`deploy.replicas`, `LEGACY_REPLICAS`) detrás de un balanceador `legacy-lb` (HAProxy) que agrupa las instancias por nombre de servicio (ADR-050). Sidecar `socat` en cada réplica para reexponer el `127.0.0.1:9977` del binario.
- Servicio en `deploy/compose.local.yml`, `deploy/compose.prod.yml` y en el override `deploy/compose.azure.yml` (mismo criterio de reinicio que el resto de ese stack: `restart` + `autoheal` donde ya exista).
- `restart` para que un crash lo levante sin intervención.
- Chequeo activo de `legacy-lb` contra `/healthz` (ADR-050); sin healthcheck de Compose en `legacy-weather` que reinicie por un 503, porque ese estado es normal en el binario.
- Volumen de sesión fuera de git (ahí aparecen `config.json` y `private.json`), montado de solo lectura en cada réplica para sembrar la sesión ya autenticada.
- Token de API solo por variable de entorno, documentada en `deploy/.env.example` con un placeholder.
- Documento `docs/legacy-weather-provider.md`, la documentación corregida del proveedor. `deploy/README.md` solo enlaza ese archivo y dice cómo levantar el stack.
- Diagrama de despliegue, dentro de ese documento, con el servicio legacy en la red interna.

### No incluye
- El adaptador Java que llama a `POST /rpc` (F-030).
- Timeouts, reintentos, circuit breaker, caché, rate limit y fallback (F-031).
- Elegir umbrales de resiliencia antes de cerrar el catálogo de fallas.
- La columna "cómo se mitigó" de cada falla: la completa F-031 en el mismo documento. F-028 deja el comportamiento y cómo se lo detectó.
- Versionar el token, `config.json`, `private.json` o cualquier refresh token.
- Exponer el puerto del binario en el host, en Nginx o en el túnel de Cloudflare.

## Criterios de aceptación

- [x] `docker compose -f compose.local.yml` levanta `legacy-weather` junto con Mongo, API y Nginx.
- [x] El mismo servicio existe en el Compose de la nube (F-016).
- [x] El puerto del binario no está en `ports:` publicado al host ni en la config de Nginx.
- [x] Si se mata el proceso, el contenedor vuelve a estar en ejecución sin un `compose up` manual.
- [x] El healthcheck usa `/healthz` o `/readyz` y el documento explica cuál y por qué.
- [x] `deploy/.env.example` tiene el placeholder del token; `deploy/.env` sigue en `.gitignore`. Un test de `DeployComposeTest` cubre que el ejemplo no trae un token real.
- [x] Existe `docs/legacy-weather-provider.md` y `deploy/README.md` apunta a ese archivo.
- [x] El documento cubre, solo con lo reproducido: puesta en marcha y cuenta `@frba.utn.edu.ar` usada, dirección y puerto, autenticación, cada endpoint, el body real de error de `POST /rpc`, el significado de los campos de `result`, y las fallas (qué pasó y cómo se detectó).
- [x] El documento no afirma un comportamiento que siga en "indicios" de Hallazgos.
- [x] El documento incluye el diagrama de despliegue con API, Nginx, Mongo/Atlas y `legacy-weather` en red interna.
- [x] No contiene el token, `config.json`, `private.json` ni el refresh token.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | Sin endpoints HTTP de PlanCast. |
| Auth | El binario pide `Authorization: Bearer <token>` en los endpoints que la consigna marca como autenticados (`/ping`, `POST /rpc`). `/healthz` y `/readyz` son los probes. |
| Capa | infraestructura / deploy |
| Puertos | ninguno de dominio |
| Scheduler | no |
| Colección(es) | ninguna |

## Contratos API

Sin endpoints HTTP de PlanCast.

Contrato heredado, tal como está documentado (el resto se confirma en Hallazgos):

| Método | Path | Uso |
|--------|------|-----|
| `GET` | `/ping` | Liveness autenticado |
| `GET` | `/healthz` | Liveness |
| `GET` | `/readyz` | Readiness |
| `POST` | `/rpc` | Pronóstico. Lo consume F-030 |

## Casos de uso (Given / When / Then)

### ComposeLocal_incluyeLegacy — happy

**Given** `deploy/compose.local.yml` y un `.env` con el placeholder de token, sin publicar el puerto del binario
**When** se lee el compose en `DeployComposeTest`
**Then** existe el servicio `legacy-weather`, tiene `restart`, healthcheck y volumen de sesión; no tiene `ports:` hacia el host

### ComposeNube_incluyeLegacy — happy

**Given** `deploy/compose.prod.yml` (y el override Azure si el servicio se declara ahí)
**When** se lee el compose
**Then** `legacy-weather` y `legacy-lb` están definidos, sin puerto publicado, y la API resuelve el legacy por el nombre de servicio `legacy-lb` (ADR-050)

### SecretoFueraDeGit — happy

**Given** `deploy/.env.example` y `.gitignore`
**When** se corre el test de secretos
**Then** el ejemplo tiene un placeholder, no un token real, y `.env` está ignorado

### DocumentacionProveedor_soloHechos — happy

**Given** el binario ya se ejecutó con sesión y se ejercieron `/ping`, `/healthz`, `/readyz` y `POST /rpc`
**When** se lee `docs/legacy-weather-provider.md`
**Then** describe dirección, puerto, auth, endpoints, errores y campos tal como respondió el proceso; cada falla dice cómo se detectó; no copia indicios sin reproducir; no incluye el token

### ProcesoCae_seLevantaSolo — happy

**Given** el stack local en marcha y el login de Google ya hecho (sesión en el volumen)
**When** se mata el proceso del contenedor `legacy-weather`
**Then** Docker lo vuelve a dejar en ejecución y `/healthz` responde sin intervención manual

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — |
| API consumida | — |

## Modelo de datos (desnormalizado)

No toca colecciones.

## Dependencias

- **Features:** F-016 (compose local y nube)
- **ADR:** ADR-050 resuelve la topología de red (réplicas + `legacy-lb`), antes pendiente.

## Notas técnicas

- El binario se ejecuta **sin argumentos**. Al primer arranque abre el browser para una cuenta Google con dominio `frba.utn.edu.ar` (OAuth con PKCE, scope `openid email`, callback en `http://localhost:<puerto>/`).
- En la nube el primer login es manual (el callback es localhost del propio proceso). La sesión tiene que sobrevivir en el volumen: el binario contiene el texto `session restored`.
- Credenciales y sesión no se commitean. El client id de Google va dentro del binario; no hace falta copiarlo al repo.
- Telemetría: la consigna dice que el binario reporta uso y disponibilidad. El comportamiento reconstruido está en la sección 7 de `docs/legacy-weather-provider.md`. No se desactiva por nuestra cuenta.
- Hallazgos, más abajo, es la libreta de esta feature. Al documento pasa solo lo que esté en "Reproducido".

## Hallazgos

### Observado el 2026-10-20 (proceso Windows, login no completado)

Se ejecutó `deploy/weather-provider-bins/bin/tacs-windows-amd64.exe` y se cortó a los pocos segundos, antes de terminar el login.

- Imprime `identity-guarded local api` y `no session found`.
- Abre el browser a Google OAuth. En esa corrida el callback fue `http://localhost:54642/`. **Pendiente:** confirmar si ese puerto es fijo o cambia en cada arranque. Si cambia, el primer login en una VM no se puede documentar como un port-forward estable.
- No llegó a imprimir el token ni a atender `/rpc`.

### Indicios en el binario (hipótesis hasta reproducirlos con sesión)

No son comportamiento confirmado. Hay que reproducir cada uno y moverlo a "reproducido".

| Indicio | Qué sugiere |
|---------|-------------|
| `127.0.0.1:9977` junto a `liveness probe` | Escucha en loopback, puerto 9977. Si se confirma, otro contenedor no lo alcanza por la red de Compose: la API tiene que compartir network namespace (o equivalente) y el puerto sigue sin publicarse. |
| `Not ready - /readyz answers 503, /healthz still 200` | `/healthz` puede seguir en 200 con el servicio no listo. Un healthcheck de Compose contra `/healthz` no detecta ese estado; `/readyz` sí. |
| `Unresponsive - every endpoint answers 503` | Modo en el que todo responde 503. |
| `server crashed` | El proceso se cae solo. |
| `main.degraded` | Hay un estado degradado distinto de "caído". |
| `UNAUTHENTICATED`, `INVALID_REQUEST`, `INVALID_PARAMS`, `METHOD_NOT_FOUND` | Errores del RPC. El body exacto se confirma con F-030. |
| `auth-guarded liveness check` | Calza con `GET /ping` protegido. |
| `timestamp must be RFC 3339, like 2026-09-29T15:00:00Z` | El `timestamp` de `weather.forecast` es RFC 3339. |
| `config.json`, `private.json`, `session restored` | La sesión persiste en archivos. Van al volumen, no al git. |
| `config.json: analytics_interval must be a duration like "30s"` | Telemetría del propio binario. Cómo se usa: sección 7 de `docs/legacy-weather-provider.md`. |
| `signed in as %s`, `google said:`, `state mismatch`, `ctrl-c to stop` | Mensajes del login. |

### Reproducido

2026-11-02, stack local (`compose.local.yml`, 3 réplicas + `legacy-lb`), con una cuenta institucional `@frba.utn.edu.ar`:

- Login una vez con `./legacy-up.sh`; las réplicas arrancan con `session restored` desde `/seed`, sin volver a pedir Google.
- `GET /healthz` por `legacy-lb` y por una réplica (`:9978`): `ok`.
- 10 `POST /rpc` por `legacy-lb`: 8 JSON `OK`, 2 cuerpos rotos (un `=` y el HTML `502 Bad Gateway`), ningún cuelgue: HAProxy reintentó en otra réplica.
- `kill -9` del proceso `tacs` en una réplica: el contenedor volvió a `running` en menos de 2 s y restauró la sesión.
- k6 `legacy-up` y `legacy-down`: resultados en `deploy/README.md`.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| Entrega 4 — hosting y documentación del proveedor | `docs/legacy-weather-provider.md` |
