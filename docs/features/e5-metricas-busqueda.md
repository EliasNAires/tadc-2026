# Feature: Métricas OpenTelemetry de búsqueda

- **ID:** F-037
- **Entrega:** 5
- **Estado:** In Progress
- **Casos de uso:** `MedirSolicitudesBusqueda`, `MedirBusquedasExitosas`, `MedirAccesoMongo` (TP5 US-2)
- **ADR relacionados:** ADR-001, ADR-018, ADR-029, ADR-057

## Descripción

Generar en el backend las cuatro métricas requeridas por TP5, p. 5, y enviarlas por OTLP al Collector. Separar solicitudes HTTP finalizadas de búsquedas de negocio completadas correctamente. No reutilizar contadores históricos de clima o estadísticas de administrador.

## Alcance

### Incluye
- Catálogo estable de instrumentos, unidades, atributos, límites de medición y traducción a series Prometheus.
- Contador de éxito de negocio mediante API OpenTelemetry manual, obligatorio por consigna.
- Contador HTTP, histograma HTTP e histograma Mongo para la búsqueda; instrumentos manuales para fijar el alcance exacto, aun si el agente genera métricas adicionales.
- Histogramas con buckets explícitos y exportación a histogramas clásicos de Prometheus para calcular p95.
- Verificación de valores en éxito, vacío, validación, autorización y excepción de Mongo.

### No incluye
- Métricas de navegador, de todos los casos de uso, ni etiquetas por usuario o filtro libre.
- Agregar métricas al JSON de `/api/admin/statistics` o introducir un endpoint público de métricas en la API.

## Contrato de telemetría

Los nombres siguientes son el contrato para F-038 según ADR-057. Todos los instrumentos usan la API OTel y exportan al mismo SDK. No contar dos veces combinando series automáticas y manuales.

### HTTP: contador e histograma

- **Contador:** `plancast.search.http.requests`, unidad `{request}`. Serie Prometheus esperada `plancast_search_http_requests_total`.
- **Histograma:** `plancast.search.http.duration`, unidad `s`. Serie base esperada `plancast_search_http_duration_seconds` con `_bucket`, `_sum`, `_count`.
- **Cuándo:** una observación de cada instrumento al finalizar cada `GET /api/activities`, incluidos 401, 400 y 500. Medir desde el ingreso a la cadena HTTP hasta el final del procesamiento síncrono de la respuesta. Excluir health, otros métodos, subrutas y exportación OTLP.
- **Atributos:** `operation=activities.search`, `method=GET`, `route=/api/activities`, `outcome=success|failure`. `success` significa HTTP 2xx; todo otro resultado es `failure`. No añadir status libre ni URL cruda.
- Un fallo manejado por Spring y transformado en 500 se clasifica por el status final, aunque no salga una excepción del filtro.

### Negocio: contador manual

- **Contador:** `plancast.search.completed`, unidad `{search}`; serie `plancast_search_completed_total`.
- **Cuándo:** sumar uno después de que `ActivityService.search` devuelve normalmente la lista de coincidencias. Una lista vacía es éxito. No sumar en 401, fallo de validación o excepción del repositorio. No es una garantía de recepción o renderizado en el navegador.
- **Atributos:** solo `operation=activities.search`.
- No contar desde el controller ni desde un `finally`; un reintento HTTP que completa el negocio es otra ejecución válida y suma uno.

### Persistencia: histograma

- **Histograma:** `plancast.search.db.duration`, unidad `s`; serie base `plancast_search_db_duration_seconds` con `_bucket`, `_sum`, `_count`.
- **Cuándo:** una observación por invocación real de `MongoTemplate.find` en `MongoActivityRepository.findByCriteria`, desde antes de llamar hasta devolver o lanzar; incluye espera del driver/red, excluye validación, autenticación, mapeo posterior a dominio y paginación de `PageResponse.of`.
- **Atributos:** `operation=activities.search`, `collection=activities`, `db_operation=find`, `outcome=success|failure`. Sin textos de consulta ni valores. Una futura búsqueda con varios accesos registra cada acceso separado, no una duración por request.
- No mezclar esta distribución con queries de `users`, monitor u otros endpoints. Una demora artificial anterior a Mongo debe tener span separado y no inflar este histograma.

### Histogramas y exportación

- Propuesta de límites en segundos para ambos histogramas: `0.005, 0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1, 2.5, 5, 10`; bucket `+Inf` generado por exportación.
- Intervalo local propuesto: exportar cada 5 s y scrape cada 5 s; registrar valores efectivos en el README. F-039 usa ventanas suficientemente largas.
- Versionar la traducción del exporter para obtener exactamente los nombres arriba; verificar `/metrics` del Collector. No agregar un segundo sufijo `_total` o `_seconds`. Si la versión elegida requiere otro nombre, actualizar este catálogo y F-038 juntos antes de cerrar la implementación.
- Recursos comunes definidos en F-034. No usar `traceId`, UUID, email, ubicación, fecha concreta, `page`, URL dinámica o texto libre como labels. Los contadores reinician con la JVM; usar `rate`, no tratarlos como histórico de negocio.

## Criterios de aceptación

- [x] Los cuatro instrumentos llegan al Collector por OTLP y aparecen en Prometheus con nombres, unidades y atributos documentados.
- [x] Una búsqueda exitosa produce una solicitud, una duración HTTP, un éxito de negocio y una duración de acceso a datos; resultado vacío también.
- [x] Un 401 o fecha inválida produce observaciones HTTP fallidas sin sumar negocio ni duración del acceso de búsqueda a `activities`.
- [x] Un fallo en `find` registra duración Mongo fallida y HTTP fallido, sin incrementar éxitos de negocio.
- [x] Los dos histogramas tienen buckets utilizables para p95, con unidades coherentes de punta a punta.
- [x] Tests inspeccionan los instrumentos manuales; una prueba real valida nombres/buckets después del exporter, sin duplicación ni atributos sensibles.

`ActivitySearchTelemetryTest` cubre la primera parte con un SDK en memoria en lugar del agente:
- incrementos exactos de los cuatro instrumentos para 200 (con resultado vacío y con una coincidencia), 400 por página y por fecha inválidas, 401 sin JWT y un fallo real de Mongo;
- ningún atributo con el texto de `location`, el email ni el JWT.

El fallo real se provoca con el failpoint `failCommand` de MongoDB, limitado al `find` de `activities` para que la autenticación siga andando. Para eso, el Mongo de Testcontainers arranca con `enableTestCommands`.

`SearchMetrics` crea los instrumentos una vez por cada `GlobalOpenTelemetry` vigente: con el agente, una sola vez. Así el SDK de los tests no depende del orden de ejecución, y cada request no pasa por el lock del registro de instrumentos del SDK. Pedirlos en cada registro costaba ~5 µs por búsqueda con 1 hilo y ~20 µs con 16; cacheados, ~0,6 y ~3 µs.

La segunda parte se verificó a mano el 15/11/2026 con el stack local y el agente, consultando la API de Prometheus después de cuatro búsquedas (200, 200, 400 y 401):
- los nombres tienen un solo sufijo (`plancast_search_http_requests_total`, `plancast_search_completed_total`, `plancast_search_http_duration_seconds_*`, `plancast_search_db_duration_seconds_*`);
- los buckets son los del código (0,005 a 10 s más `+Inf`);
- los labels son solo `operation`, `method`, `route` y `outcome`;
- los contadores dieron exactos: 2 exitosas, 2 fallidas y 2 búsquedas completadas.

No hay test automático de esta parte, porque necesita el agente y el Collector.

## Backend (Java 21 / Spring Boot)

- **Endpoints/Auth:** F-006, JWT sin cambios; un filtro de infraestructura incluye respuestas anteriores al controller.
- **Capa:** infraestructura HTTP y persistencia; aplicación para contador de éxito. Dominio sin dependencias OTel.
- **Puertos:** `ActivityRepository` sin cambios de contrato. **Scheduler:** sin job de negocio nuevo; exportación periódica del SDK. **Colecciones:** lectura de `activities`.

## Contratos API

Reutiliza F-006/F-035: `GET /api/activities`, JWT obligatorio, filtros y página sin cambios, errores 401 `AUTHENTICATION_REQUIRED`, 400 `INVALID_QUERY_PARAMETER` y 500 `INTERNAL_ERROR`. Sin endpoints HTTP nuevos en la API; `/metrics` del Collector pertenece al pipeline interno de F-034 y lo consume Prometheus.

## Casos de uso (Given / When / Then)

### Metricas_exitoOVacio — happy
**Given** instrumentos sin observaciones y Mongo devuelve una lista, incluso vacía
**When** finaliza una búsqueda HTTP válida
**Then** contador HTTP y negocio suben uno; histogramas HTTP y Mongo incorporan una observación exitosa en segundos.

### Metricas_rechazo — error
**Given** instrumentos sin observaciones
**When** una búsqueda devuelve 401 por falta de JWT, o 400 por fecha inválida antes de entrar al servicio
**Then** HTTP suma uno con `outcome=failure`, registra duración y negocio/Mongo de búsqueda no suman.

### Metricas_falloMongo — error
**Given** autenticación operativa y `find` de actividades falla
**When** la búsqueda termina con 500
**Then** HTTP y Mongo registran duración fallida; el contador de éxitos de negocio no sube.

### Metricas_aislamiento — edge
**Given** tráfico de health, login y detalle de actividad además de búsquedas
**When** se comparan las series específicas de búsqueda
**Then** solo las solicitudes exactas del recorrido y sus accesos `find` contribuyen a estos instrumentos.

## Frontend (React / Vite / shadcn)

Sin cambios de UI ni métricas web. F-036 explica caché/reintentos para interpretar diferencias entre interacciones y solicitudes backend.

## Modelo de datos (desnormalizado)

Sin nuevas colecciones; no persistir estos contadores en Mongo ni cambiar los de F-021/F-032.

## Dependencias

- **Features:** F-006, F-011, F-034, F-035.
- **Pendientes arquitectura:** ninguno para esta feature.

## Notas técnicas

Usar reloj monotónico para duraciones y scopes cerrados en excepción. El histograma automático de Mongo puede contener accesos ajenos a búsqueda: no usarlo sin filtro verificable. F-038 grafica exclusivamente las series específicas del catálogo.

En el Compose aislado, un fallo de MongoDB acotado al find de activities incrementó en uno los contadores de HTTP fallido y de observaciones fallidas del histograma Mongo. El contador de búsquedas exitosas quedó en uno.

## Trazabilidad

- TP5 US-2 / métricas, p. 5 → cuatro instrumentos backend y cardinalidad acotada.
