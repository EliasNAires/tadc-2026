# Feature: Dashboard Grafana del recorrido de búsqueda

- **ID:** F-038
- **Entrega:** 5
- **Estado:** Done
- **Casos de uso:** `ConsultarRendimientoBusqueda` (TP5 US-2)
- **ADR relacionados:** ADR-010, ADR-057

## Descripción

Provisionar un dashboard Grafana versionado para interpretar volumen, errores y latencias de búsqueda durante uso normal y carga. Usar Prometheus como datasource y las métricas OTel de F-037. Fuente: TP5, p. 5.

## Alcance

### Incluye
- JSON propuesto `deploy/observability/grafana/dashboards/activity-search.json`, provisioning de carpeta/dashboard y datasource con UID fijo `plancast-prometheus`.
- Cinco paneles requeridos, títulos en español, unidades, descripciones, intervalo temporal seleccionable y refresco configurable.
- Consultas PromQL documentadas; no depender de crear el dashboard a mano ni de IDs de una instalación particular.
- Enlace a Jaeger local y procedimiento para encontrar las trazas de F-036/F-039. No se exige correlación por exemplars.

### No incluye
- Sustituir la pantalla `/admin`, alertas, paneles de infraestructura ni métricas de navegador.
- Calcular p95 promediando percentiles o desde `_sum / _count`.

## Contrato de paneles

Consultas según el catálogo F-037. Cada métrica es exclusiva de este recorrido; si el exporter agrega labels de recursos, mantenerlas constantes en las corridas. `$__rate_interval` debe cubrir varios scrapes (como mínimo cuatro); durante la comparación usar la misma ventana en ambos escenarios.

### Solicitudes por segundo — req/s

`sum(rate(plancast_search_http_requests_total[$__rate_interval]))`

Incluye resultados exitosos y fallidos. Mide solicitudes backend, no clicks ni VUs configurados.

### Solicitudes fallidas — porcentaje

`100 * (sum(rate(plancast_search_http_requests_total{outcome="failure"}[$__rate_interval])) or vector(0)) / sum(rate(plancast_search_http_requests_total[$__rate_interval]))`

Inicializar o manejar ausencia de la serie `failure` como cero cuando exista tráfico. Si no hay solicitudes, mostrar «Sin tráfico» o sin datos, nunca convertir ausencia de exportación en 0 % de errores.

### Tiempo de respuesta HTTP p95 — segundos

`histogram_quantile(0.95, sum by (le) (rate(plancast_search_http_duration_seconds_bucket[$__rate_interval])))`

Distribución de todas las solicitudes finalizadas del recorrido, incluidos rechazos y errores. El panel debe aclararlo: errores rápidos pueden reducir el percentil aunque el servicio empeore.

### Búsquedas completadas — búsquedas/s

`sum(rate(plancast_search_completed_total[$__rate_interval]))`

Éxitos del servicio de aplicación, incluso resultado vacío; no equivale a solicitudes HTTP ni a búsquedas desde caché web.

### Acceso a datos p95 — segundos

`histogram_quantile(0.95, sum by (le) (rate(plancast_search_db_duration_seconds_bucket[$__rate_interval])))`

Distribución de accesos `find` de búsqueda medidos por F-037, incluidos errores; excluye autenticación y mapeo posterior. No representa todo el request ni CPU interna del servidor Mongo.

## Criterios de aceptación

- [x] Una instalación nueva de F-034 carga datasource y dashboard automáticamente, sin pasos manuales de edición.
- [x] Los cinco paneles usan las series efectivamente exportadas por F-037 y tienen unidad y significado visibles.
- [x] Se pueden seleccionar los intervalos UTC anotados en las pruebas y comparar con una misma ventana de cálculo.
- [x] p95 se deriva de buckets preservando `le`; documentación explica que aproximadamente el 95 % de las observaciones está por debajo de ese valor, con aproximación según buckets.
- [x] Con tráfico 2xx y 4xx/5xx controlado, el porcentaje de fallos y los contadores se interpretan según F-037; sin tráfico o sin exporter el dashboard no presenta una falsa salud.
- [x] README explica cada consulta, reinicios de contadores, ventanas y diferencia entre métricas agregadas y detalle de trazas.
- [x] El dashboard es reproducible desde archivos versionados y ofrece acceso documentado a Jaeger para revisar un trace ID OTel.

## Backend (Java 21 / Spring Boot)

Sin cambios al backend; consume series de F-037 vía Prometheus. Sin puertos de dominio, scheduler ni colecciones nuevas.

## Contratos API

Sin endpoints HTTP propios de PlanCast. Grafana consulta Prometheus mediante su datasource interno, sin usar JWT de la aplicación. F-006 mantiene su contrato. El acceso a las herramientas es local según F-034.

## Casos de uso (Given / When / Then)

### Dashboard_provisionado — happy
**Given** volúmenes nuevos y archivos versionados
**When** se inicia el entorno E5
**Then** Grafana ofrece el dashboard y datasource correctos sin importación manual.

### Dashboard_traficoMixto — happy
**Given** un intervalo estable con búsquedas 200 y solicitudes fallidas conocidas
**When** se selecciona ese intervalo y una ventana con varios scrapes
**Then** se observan throughput, porcentaje de fallos y éxitos de negocio coherentes con las series, más p95 HTTP/Mongo calculados desde sus buckets.

### Dashboard_sinMuestras — edge
**Given** intervalo sin solicitudes, o exportación interrumpida
**When** se abre el dashboard
**Then** se distingue falta de tráfico/datos de un servicio con tráfico exitoso; no se inventa un p95 o porcentaje saludable.

### Dashboard_comparacion — happy
**Given** dos escenarios con inicio y fin anotados
**When** se consulta cada intervalo con la misma resolución y ventana de cálculo
**Then** los cinco indicadores pueden compararse con unidades y población de muestras explícitas.

## Frontend (React / Vite / shadcn)

Sin cambios a React ni a los wireframes. La visualización operativa vive en Grafana local, separada de `/admin`.

## Modelo de datos (desnormalizado)

Sin cambios al DER. Grafana almacena configuración, Prometheus las series según F-034.

## Dependencias

- **Features:** F-034, F-037.
- **Pendientes arquitectura:** ninguno para esta feature.

Cierre documental del 17/11/2026: criterios contrastados con README, consultas versionadas y evidencias de la serie del 16/11 en docs/evidencias/e5/. La demora artificial fue opcional y no se utilizó en esa serie. El checklist describe la publicación del tag como paso de entrega pendiente.

## Notas técnicas

No sumar dos veces una misma métrica al incluir series automáticas del agente. Evitar `clamp_min` del denominador a 1: falsea porcentajes cuando hay menos de una solicitud por segundo. Sin muestras de latencia, el p95 es indefinido, no cero. Mantener los JSON y consultas sincronizados con los nombres comprobados en Prometheus.

## Trazabilidad

- TP5 US-2 / dashboard, p. 5 → cinco paneles, unidades, p95 e intervalo seleccionable.
- TP5 reproducibilidad, p. 4 → definición versionada y provisioning automático.
