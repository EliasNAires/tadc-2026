# Feature: Escenarios de carga de la búsqueda y análisis de la degradación

- **ID:** F-039
- **Entrega:** 5
- **Estado:** Draft
- **Casos de uso:** historia 3 de la Entrega 5 (comparar métricas y trazas en distintos escenarios de carga)
- **ADR relacionados:** ADR-051, ADR-053 (recursos de los contenedores), ADR-045 (k6 ya usado en el proyecto)

## Descripción

Un script k6 corre la búsqueda de actividades en dos escenarios con los mismos datos y la misma configuración: uno de referencia con baja concurrencia y otro con más concurrencia. Con el dashboard de F-038 y las trazas de Jaeger, el grupo compara los dos, ubica qué etapa explica la mayor parte del tiempo de las búsquedas lentas y propone una mejora con la forma de verificarla. Todo queda documentado para que otra persona pueda reproducir el experimento.

Si con la carga que da una computadora no se ve degradación, hay una demora configurable que se puede activar en una etapa del recorrido. Las conclusiones tienen que distinguir esa degradación controlada de una saturación real.

## Alcance

### Incluye
- **Script `deploy/k6/search.js`**, en el estilo de `health.js` y `legacy-weather.js`, contra Nginx (`BASE_URL`, por defecto `http://localhost`).
  - Escenario por variable `SCENARIO`: `baseline` o `high`.
  - VUs y duración por variable, con valores iniciales: `baseline` 5 VUs y `high` 50 VUs, 3 minutos cada uno. Se ajustan después de la primera corrida y los valores finales se anotan con el resultado.
  - Mezcla fija de búsquedas: sin filtros, por tipo, por ubicación y por fecha, en una proporción definida en el script, igual en los dos escenarios.
  - Usuario de prueba con login en `setup()` o JWT por `TOKEN`; el token no se commitea.
  - Checks: status 200 y que la respuesta trae `items`.
- **Datos reproducibles:** un seed con un volumen fijo de actividades (valor inicial: 5.000) en estados variados, cargado antes de las dos corridas y sin cambios entre ellas. Opciones:
  - un script de `mongosh` con documentos generados de forma determinística (recomendado);
  - un `setup()` de k6 que crea por la API, cuidando que no haya conflictos de horario del mismo organizador (`SCHEDULE_CONFLICT`).
- **Demora configurable** (solo si hace falta): propiedad `plancast.observability.search-delay` (variable `PLANCAST_SEARCH_DELAY`, por defecto `0ms`). Se aplica dentro del span `activities.search`, antes de llamar a Mongo, así la traza la muestra en la etapa de negocio y no como acceso a la base. Se activa con un valor mayor a 0 y se desactiva con `0ms`, reiniciando la API.
- **Registro de cada corrida:** herramienta y versión, escenario, VUs, duración, hora de inicio y fin (para el rango de Grafana), volumen de datos, límites de CPU y memoria de cada contenedor (F-034), máquina usada y si la demora estaba activa.
- **Análisis en el README** (sección de la Entrega 5), respondiendo las preguntas de la consigna:
  - cómo cambian el tiempo de respuesta, el volumen procesado y la proporción de errores entre escenarios;
  - qué etapa explica la mayor parte del tiempo de las operaciones lentas;
  - qué muestran las métricas y qué agregan las trazas;
  - qué evidencia sostiene el diagnóstico y qué no se puede concluir con estos datos;
  - qué mejora se propone y cómo se verificaría.
- Capturas del dashboard de cada escenario y de una traza representativa de cada uno (una normal y una lenta).

### No incluye
- Correr la prueba en la nube ni en el CI (la consigna pide entorno local).
- Generar carga desde navegadores (la carga va contra el backend; el recorrido desde el browser se demuestra aparte).
- Implementar la mejora propuesta (la consigna no lo exige).
- Un umbral de latencia como criterio de paso: la consigna no fija un número.
- Clima simulado: la búsqueda no consulta proveedores de clima (ADR-051).

## Criterios de aceptación

- [ ] Los dos escenarios corren con el mismo seed, la misma mezcla de búsquedas y los mismos límites de contenedores; solo cambian VUs (y duración si hace falta).
- [ ] Para cada corrida queda anotado: herramienta, duración, concurrencia, volumen de datos, recursos de los contenedores, hora de inicio y fin, y estado de la demora.
- [ ] Con esos horarios, el dashboard de F-038 muestra los dos intervalos por separado.
- [ ] El README tiene una tabla comparativa de los dos escenarios con req/s, % de fallidas, p95 HTTP, búsquedas completadas/s y p95 de base.
- [ ] Hay al menos una traza lenta del escenario `high` analizada etapa por etapa (front si aplica, HTTP, negocio, Mongo), con los atributos `search.results.total` y `search.results.returned`.
- [ ] El análisis responde las cinco preguntas de la consigna y separa lo que se observó de lo que se supone.
- [ ] Si se usó la demora: dice dónde está, cómo se activa y se desactiva, y aclara que una demora inducida no demuestra saturación.
- [ ] La mejora propuesta dice cómo se verificaría: qué escenario repetir, con qué datos y qué métrica tendría que cambiar.
- [ ] Otra persona, con el README, puede repetir las dos corridas desde cero.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | consume `GET /api/activities` (F-006), sin cambios |
| Auth | JWT de un usuario de prueba, por `setup()` o por `TOKEN` |
| Capa | aplicación, solo si se agrega la demora (en `ActivityService.search`, dentro de `activities.search`) |
| Puertos | — |
| Scheduler | no |
| Colección(es) | `activities` (seed y lectura) |

## Contratos API

Sin endpoints HTTP nuevos; reutiliza `GET /api/activities` de F-006. La demora no cambia el contrato.

## Casos de uso (Given / When / Then)

### Carga_referencia — happy

**Given** el entorno de F-034, el seed cargado y la demora en `0ms`
**When** `k6 run -e SCENARIO=baseline deploy/k6/search.js`
**Then** los checks pasan, y en el rango de la corrida el dashboard muestra req/s estables, 0 % de fallidas y los p95 de referencia

### Carga_altaConcurrencia — happy

**Given** el mismo entorno, el mismo seed y la misma configuración
**When** `k6 run -e SCENARIO=high deploy/k6/search.js`
**Then** el dashboard muestra el nuevo intervalo; el análisis compara req/s, % de fallidas y p95 contra la referencia

### Carga_trazaLenta — happy

**Given** el intervalo de la corrida `high`
**When** en Jaeger se buscan trazas de `plancast-api` con duración mayor al p95 observado
**Then** se elige una y se identifica qué span explica la mayor parte del tiempo

### Carga_demoraControlada — happy

**Given** `PLANCAST_SEARCH_DELAY=200ms` y la API reiniciada
**When** se repite `baseline`
**Then** el p95 HTTP sube cerca de 200 ms, el p95 de base no cambia, y en la traza la diferencia aparece en `activities.search` y no en Mongo

### Carga_demoraDesactivada — happy

**Given** `PLANCAST_SEARCH_DELAY=0ms` y la API reiniciada
**When** se repite `baseline`
**Then** los valores vuelven a los de la referencia original

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — |
| API consumida | — |

La carga no pasa por la SPA. El recorrido desde el navegador se demuestra aparte con F-037.

## Modelo de datos (desnormalizado)

No cambia. El seed escribe documentos de `activities` con la forma actual.

## Dependencias

- **Features:** F-034, F-035, F-036, F-038 (y F-037 para la demo desde el navegador).
- **Pendientes arquitectura:** ninguno propio. La hipótesis a contrastar está en §10 de `arquitecture.md`.

## Notas técnicas

- **Hipótesis a contrastar** (§10 de arquitectura): la búsqueda trae todos los documentos que coinciden y pagina en memoria, sin índice para `status` ni `scheduledAt`, con regex sin anclar para `location`. Si se confirma, se espera que el p95 de base y `search.results.total` expliquen la mayor parte del tiempo, y que crezcan con el volumen más que con la página pedida.
- **No corregir la búsqueda antes de medir:** se perdería la degradación que hay que observar.
- **Mejora probable a proponer:** paginar en Mongo (`skip`/`limit` y un `count` aparte) e índice compuesto `status` + `scheduledAt`. Se verifica repitiendo `high` con el mismo seed.
- **Para distinguir saturación de demora inducida**, mirar si el p95 sube con los VUs (saturación) o es un corrimiento fijo, igual en los dos escenarios (demora).
- **Volumen de datos:** si 5.000 actividades no alcanzan para ver efecto, se sube el seed y se repiten **las dos** corridas con el nuevo volumen. Nunca se compara un escenario con un seed contra otro con otro seed.
- **Variabilidad del equipo:** dejar el resto de la máquina tranquilo durante las corridas, y anotar la máquina usada (CPU, RAM) junto a los límites de los contenedores.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| Entrega 5, historia 3 | `deploy/k6/search.js`, Grafana (F-038), Jaeger, README § Entrega 5 |
