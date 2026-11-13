# Feature: Dashboard de Grafana del recorrido de búsqueda

- **ID:** F-038
- **Entrega:** 5
- **Estado:** Draft
- **Casos de uso:** historia 2 de la Entrega 5 (consultar un dashboard del recorrido) y apoyo de la historia 3
- **ADR relacionados:** ADR-053, ADR-054, **ADR-056** (propuesta: nombres de métricas)

## Descripción

Un dashboard de Grafana, versionado como JSON y cargado por provisioning, muestra los cinco paneles que pide la consigna para el recorrido de búsqueda. Cada panel dice qué muestra y en qué unidad, y los percentiles salen de los buckets de los histogramas. El selector de tiempo de Grafana permite mirar por separado el escenario de referencia y el de alta concurrencia (F-039).

## Alcance

### Incluye

Los cinco paneles, con consultas que solo usan las series de F-036. Los nombres de las series son los esperados según ADR-056; se confirman contra Prometheus antes de cerrar la feature.

| Panel | Qué muestra | Unidad | Consulta PromQL (esperada) |
|-------|-------------|--------|----------------------------|
| Solicitudes por segundo | requests a `GET /api/activities`, cualquier status | req/s | `sum(rate(http_server_request_duration_seconds_count{http_route="/api/activities", http_request_method="GET"}[$__rate_interval]))` |
| Solicitudes fallidas | porcentaje de requests con status ≥ 400 sobre el total | % | `100 * sum(rate(http_server_request_duration_seconds_count{http_route="/api/activities", http_request_method="GET", http_response_status_code=~"[45].."}[$__rate_interval])) / sum(rate(http_server_request_duration_seconds_count{http_route="/api/activities", http_request_method="GET"}[$__rate_interval]))` |
| Tiempo de respuesta p95 | el 95 % de las requests tardó como mucho este valor | s (Grafana muestra ms) | `histogram_quantile(0.95, sum by (le) (rate(http_server_request_duration_seconds_bucket{http_route="/api/activities", http_request_method="GET"}[$__rate_interval])))` |
| Búsquedas completadas | búsquedas que terminaron bien, por segundo | búsquedas/s | `sum(rate(plancast_activities_search_completed_total[$__rate_interval]))` |
| Acceso a la base p95 | el 95 % de los accesos a Mongo de la búsqueda tardó como mucho este valor | s (Grafana muestra ms) | `histogram_quantile(0.95, sum by (le) (rate(plancast_activities_search_db_duration_seconds_bucket[$__rate_interval])))` |

- La descripción de cada panel (campo *Description* de Grafana) dice qué mide, la unidad y de qué métrica sale.
- Título del dashboard y carpeta fijos; datasource Prometheus por `uid` provisionado, no por nombre libre.
- JSON en `deploy/observability/grafana/dashboards/`, cargado por el proveedor de F-034.

### No incluye
- Alertas.
- Paneles de otros endpoints o del clima.
- Paneles de trazas en Grafana: las trazas se miran en Jaeger (ADR-054).

## Criterios de aceptación

- [ ] Al levantar el entorno, el dashboard aparece sin importarlo a mano y sus cinco paneles tienen datos después de unas búsquedas.
- [ ] Cada panel tiene título, unidad configurada y una descripción que dice qué muestra.
- [ ] Los dos p95 usan `histogram_quantile` sobre los `_bucket` de los histogramas, no promedios ni un gauge.
- [ ] El panel de fallidas sube cuando se hacen búsquedas con `page=-1` o sin JWT, y el de búsquedas completadas no sube con esas requests.
- [ ] Cambiar el rango de tiempo de Grafana recalcula todos los paneles; con dos rangos se ven los dos escenarios de F-039 por separado.
- [ ] El JSON versionado es el mismo que se ve en Grafana: si se edita en la UI, se exporta y se commitea.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | — |
| Auth | — |
| Capa | — |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Contratos API

Sin endpoints HTTP nuevos.

## Casos de uso (Given / When / Then)

### Dashboard_provisionado — happy

**Given** el entorno de F-034 recién levantado
**When** se abre Grafana en `http://localhost:3000`
**Then** existe el dashboard del recorrido con los cinco paneles y el datasource Prometheus seleccionado

### Dashboard_reflejaCarga — happy

**Given** 1 minuto de búsquedas válidas a ritmo constante
**When** se mira el dashboard en ese rango
**Then** solicitudes/s y búsquedas completadas/s muestran valores parecidos, el % de fallidas es 0 y los dos p95 tienen valor

### Dashboard_separaFallidasDeBusquedas — error

**Given** un minuto de requests con `page=-1`
**When** se mira el dashboard en ese rango
**Then** sube el % de fallidas y solicitudes/s, y búsquedas completadas/s no sube

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — (Grafana, no la SPA) |
| Componentes | — |
| API consumida | — |

## Modelo de datos (desnormalizado)

No cambia.

## Dependencias

- **Features:** F-034 (Grafana provisionado), F-036 (las series).
- **Pendientes arquitectura:** **ADR-056**: los nombres finales de las series. Si cambian, cambian las consultas.

## Notas técnicas

- **Qué es el p95**, para la defensa: de todas las requests del intervalo, el 95 % tardó como mucho ese valor y el 5 % más lento tardó más. Prometheus lo estima interpolando dentro del bucket donde cae el percentil, así que su precisión depende de cómo estén definidos los buckets.
- `$__rate_interval` hace que la ventana de `rate` se adapte al scrape interval y al zoom. Conviene explicarla.
- El exporter `prometheus` del Collector pasa los puntos a guiones bajos y agrega el sufijo de unidad (`_seconds`) y `_total` a los counters. Si el sufijo o los labels salen distintos, se corrigen las consultas y esta tabla.
- Si el contador de requests es un instrumento propio y no el `_count` del histograma (F-036), los paneles de solicitudes/s y fallidas usan ese contador.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| Entrega 5, historia 2 | Grafana: dashboard del recorrido |
