# Feature: Load test con el proveedor legacy

- **ID:** F-033
- **Entrega:** 4
- **Estado:** Done
- **Casos de uso:** prueba de carga de la entrega 4 (dos escenarios)
- **ADR relacionados:** ADR-045 (k6 ya usado en el deploy). No define un SLO de latencia nuevo.

## Descripción

Un script k6, del mismo estilo que `deploy/k6/health.js`, corre con usuarios que tienen el proveedor legacy. Hay dos escenarios: binario en marcha, y binario caído. En los dos la aplicación sigue respondiendo: el pronóstico contesta 200 y un endpoint que no es de clima también.

La consigna no fija VUs, duración ni percentil. El script deja escritos los que se usen. El criterio de paso es que la app responde, no un tiempo máximo inventado. Con el legacy caído, `evaluation: UNAVAILABLE` (o el pronóstico del fallback de F-031) es un 200 válido.

## Alcance

### Incluye
- `deploy/k6/legacy-weather.js` con dos escenarios.
- Usuarios de prueba con `weatherProvider = LEGACY` y una actividad con coordenadas.
- Documentar en `deploy/README.md` el comando de cada escenario y cómo se tira abajo el legacy (`docker compose stop legacy-weather`) sin parar la API.
- Checks de k6: el `GET` de clima es 200 y trae `evaluation`; el endpoint no climático es 200.

### No incluye
- Afirmar que el pronóstico es el correcto respecto del binario real (eso es F-030 / F-031 con stub).
- Un umbral de latencia que la consigna no pide.
- Correr el script en el CI en cada push: pega contra un stack levantado y, en el escenario sano, contra el binario. Se corre a mano como el `health.js` actual y el resultado se guarda en la entrega (README o nota de la feature).

## Criterios de aceptación

- [x] Escenario `legacy-up`: con el servicio `legacy-weather` sano y usuarios `LEGACY`, k6 termina con los checks en verde.
- [x] Escenario `legacy-down`: con ese contenedor detenido y la API / Nginx / Mongo siguen arriba, los mismos checks siguen en verde (el clima responde 200, aunque `evaluation` sea `UNAVAILABLE` o venga del fallback).
- [x] En `legacy-down` no hace falta reiniciar la API para que vuelva a contestar.
- [x] El README muestra los dos comandos y el resultado de la corrida (fecha, VUs, duración, checks).
- [x] El script no lleva tokens reales. Los recibe por entorno (`BASE_URL`, `TOKEN`, `ACTIVITY_ID`).

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | Los consume, no los crea: `GET /api/activities/{externalId}/weather` y un endpoint no climático ya existente (`GET /actuator/health` o `GET /api/activities`) |
| Auth | `Authorization: Bearer` con un JWT de un usuario `LEGACY` |
| Capa | — |
| Puertos | — |
| Scheduler | no |
| Colección(es) | lee la actividad y el usuario armados para la prueba |

## Contratos API

Sin endpoints HTTP nuevos. Reutiliza F-008 y el fallback de F-031.

## Casos de uso (Given / When / Then)

### LoadTest_legacyEnMarcha — happy

**Given** el stack local o el de la nube, `legacy-weather` respondiendo `/readyz`, y al menos un usuario `LEGACY` con una actividad dentro del horizonte de pronóstico
**When** `k6 run -e BASE_URL=... -e TOKEN=... -e ACTIVITY_ID=... deploy/k6/legacy-weather.js` en el escenario `legacy-up`
**Then** los checks de clima 200 (con campo `evaluation`) y de salud 200 pasan

### LoadTest_legacyCaido — happy

**Given** el mismo stack, con `docker compose stop legacy-weather` y el resto de los servicios en ejecución
**When** el mismo script en el escenario `legacy-down`
**Then** los mismos checks pasan; la API no queda caída; al hacer `start` del legacy el contenedor vuelve (F-028) sin redeploy de la API

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — |
| API consumida | — |

El script pega a la API por Nginx, igual que `deploy/k6/health.js`.

## Modelo de datos (desnormalizado)

No cambia el modelo. Hace falta un usuario con `weatherProvider = LEGACY` (F-029) y una actividad con lat/lng.

## Dependencias

- **Features:** F-028, F-029, F-030, F-031. Sin el fallback o la degradación de F-031, el escenario caído puede colgar el request y el check no demuestra la historia 3.
- **Pendientes arquitectura:** ninguno propio. Usa el fallback que cierre F-031.

## Notas técnicas

- Partir de `deploy/k6/health.js` (5 VUs, 30 s) y subir solo si hace falta para que se note el breaker o el rate limit. Esos números se anotan en el README junto con el resultado; no son un requisito de la consigna.
- En la nube, Cloudflare puede interferir (ADR-045, Bot Fight Mode). Si el escenario se corre contra el host público y recibe 403 del edge, se documenta y se repite desde la VM hacia Nginx, igual que el webhook de Telegram.
- No commitear el JWT usado.
- Las corridas del 02/11 con el binario real usan una sola actividad, y la caché legacy (TTL 1 h) responde casi todo: `legacy-down` prueba que la app sigue en pie, no el camino timeout → reintentos → breaker contra el binario caído (eso lo mide la corrida `legacy-timeout`). Cómo repetirlo sin caché: `deploy/README.md` § Load test del proveedor legacy.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| Entrega 4, pruebas | `deploy/k6/legacy-weather.js`, `deploy/README.md` |
