# Feature: Métricas del backend en la búsqueda de actividades

- **ID:** F-036
- **Entrega:** 5
- **Estado:** Draft
- **Casos de uso:** `BuscarActividades` (HU-05) observado; historias 2 y 3 de la Entrega 5
- **ADR relacionados:** ADR-051, **ADR-052** (propuesta: mecanismo), ADR-054, **ADR-056** (propuesta: nombres)

## Descripción

La API registra las cuatro métricas que pide la consigna para el recorrido de búsqueda y las envía al Collector por OTLP:
1. un contador de requests HTTP que distingue éxito y error;
2. un histograma de duración de esas requests;
3. un contador de búsquedas completadas correctamente, manual con la API de OpenTelemetry;
4. un histograma de duración de los accesos a Mongo de la búsqueda.

Todas usan atributos con valores acotados.

Una **request HTTP recibida** y una **búsqueda completada** son cosas distintas, y la diferencia es intencional:
- Toda request a `GET /api/activities` cuenta en (1) y (2), incluidas las que terminan en 400, 401 o 500.
- Solo cuenta en (3) la que pasó la validación, consultó Mongo y armó la página sin error.

## Alcance

### Incluye

Las métricas, con los nombres propuestos en ADR-056:

| # | Métrica | Qué representa | Tipo | Unidad | Cuándo se registra | Atributos | Origen |
|---|---------|----------------|------|--------|--------------------|-----------|--------|
| 1 | requests HTTP | requests recibidas por la ruta, por resultado | counter (o el `_count` de la #2) | `{request}` | al terminar cada request, con cualquier status | `http.request.method`, `http.route`, `http.response.status_code` | automática |
| 2 | `http.server.request.duration` | tiempo desde que la API recibe la request hasta que responde | histograma | `s` | al terminar cada request | idem #1 | automática |
| 3 | `plancast.activities.search.completed` | búsquedas que terminaron bien | counter | `{search}` | en `ActivityService.search`, después de obtener los resultados y sin excepción | `search.filter.type` | **manual** (API de OTel) |
| 4 | `plancast.activities.search.db.duration` | tiempo de los accesos a Mongo de la búsqueda | histograma | `s` | alrededor de `findByCriteria`, con éxito o con error | `db.operation` = `find`, `outcome` = `success` \| `error` | automática si ADR-052 la provee; si no, manual |

- Un "fallido", para el porcentaje de error, es `http.response.status_code` ≥ 400. El dashboard puede separar 4xx de 5xx.
- La documentación de cada métrica (la tabla de arriba, actualizada con los nombres reales en Prometheus) se copia al README de la entrega, como pide la consigna.

### No incluye
- Métricas del navegador (la consigna las deja afuera).
- Métricas de otros endpoints como parte del análisis. Si salen solas, se filtran por `http.route`.
- Dashboard (F-038).

## Criterios de aceptación

- [ ] Las cuatro métricas llegan a Prometheus por el Collector, no por un scrape directo a la API.
- [ ] Una búsqueda válida suma 1 en (1) con status 200 y 1 en (3), y deja una observación en (2) y al menos una en (4).
- [ ] Una búsqueda con `page=-1` suma en (1) con status 400 y en (2), y **no** suma en (3) ni en (4).
- [ ] Una búsqueda sin JWT suma en (1) con status 401 y no suma en (3).
- [ ] Con Mongo caído, (4) registra con `outcome = error` y (3) no suma.
- [ ] Ninguna serie tiene como label un id de usuario, un `externalId`, el texto de `location` ni una URL con ids. `http.route` es el template (`/api/activities`), no la URL con query.
- [ ] Las unidades son segundos en los dos histogramas, y los buckets alcanzan para un p95 útil en el rango esperado (milisegundos a algunos segundos).
- [ ] Hay un test del contador manual con un lector de métricas en memoria (SDK de testing): suma solo en el camino exitoso, con el atributo esperado.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/activities` (F-006), sin cambios |
| Auth | igual que F-006 |
| Capa | aplicación (contador en `ActivityService.search`) e infraestructura (histograma de Mongo si va manual, configuración de OTel) |
| Puertos | `ActivityRepository.findByCriteria`, sin cambios de firma |
| Scheduler | no |
| Colección(es) | `activities`, solo lectura |

## Contratos API

Sin endpoints HTTP nuevos; reutiliza `GET /api/activities` de F-006. Las métricas no se exponen en la API: salen por OTLP al Collector (ADR-054).

## Casos de uso (Given / When / Then)

### Metricas_busquedaExitosa — happy

**Given** el entorno de F-034 arriba y un JWT válido
**When** `GET /api/activities?type=TECHADA`
**Then** en Prometheus, la serie de requests con `http_route="/api/activities"` y status 200 sube en 1, `plancast_activities_search_completed` con `search_filter_type="TECHADA"` sube en 1 y el histograma de Mongo tiene una observación nueva con `outcome="success"`

### Metricas_requestNoEsBusqueda — error

**Given** un JWT válido
**When** `GET /api/activities?page=-1`
**Then** la serie de requests con status 400 sube en 1; `plancast_activities_search_completed` no cambia

### Metricas_sinJwt — error

**Given** sin header `Authorization`
**When** `GET /api/activities`
**Then** la serie de requests con status 401 sube en 1; `plancast_activities_search_completed` no cambia

### Metricas_mongoCaido — error

**Given** `docker compose stop mongo`
**When** `GET /api/activities` con JWT
**Then** el histograma de Mongo registra con `outcome="error"`, la serie de requests con status 500 sube y el contador de búsquedas no cambia

### Metricas_cardinalidadAcotada — happy

**Given** 50 búsquedas con 50 textos de `location` distintos
**When** se listan los labels de las cuatro métricas en Prometheus
**Then** ningún label contiene esos textos, y la cantidad de series no crece con ellos

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — |
| API consumida | — |

## Modelo de datos (desnormalizado)

No cambia.

## Dependencias

- **Features:** F-006, F-034, F-035 (comparten el punto de instrumentación en `ActivityService.search`).
- **Pendientes arquitectura:** **ADR-052** (si las métricas HTTP y de Mongo salen solas) y **ADR-056** (nombres y atributos).

## Notas técnicas

- El contador se crea con un `Meter` de la API de OpenTelemetry y se incrementa después de que `findByCriteria` devolvió sin excepción, no al entrar al método.
- Si ADR-052 no trae un histograma de Mongo, el manual mide solo `findByCriteria`, que es el único acceso a la base de la búsqueda (ADR-051). Hay que dejar escrito que es manual porque no hay automático, como pide la consigna.
- Los percentiles se calculan en Prometheus a partir de los buckets del histograma (`histogram_quantile`), no en la app. Por eso importa que los buckets cubran el rango observado; si el p95 cae en el último bucket, el valor no es confiable.
- Si el contador de requests sale del `_count` del histograma HTTP, hay que decirlo en la documentación de la métrica: cumple "contador de requests" sin ser un instrumento aparte.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| Entrega 5, historias 2 y 3 | Prometheus / Grafana (F-038) |
