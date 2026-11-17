# Feature: Trazas de búsqueda en backend y MongoDB

- **ID:** F-035
- **Entrega:** 5
- **Estado:** Done
- **Casos de uso:** `TrazarBusquedaBackend` (HU-05; TP5 US-1)
- **ADR relacionados:** ADR-001, ADR-018, ADR-025, ADR-029, ADR-041, ADR-047, ADR-057

## Descripción

Instrumentar `GET /api/activities` para seguir recepción HTTP, búsqueda de negocio y accesos Mongo dentro de la misma traza. La instrumentación automática se complementa con un span manual creado mediante la API de OpenTelemetry. Fuente: TP5, pp. 3–4.

## Alcance

### Incluye
- Span servidor HTTP con propagación W3C y spans de accesos Mongo desde el cliente de la aplicación.
- Span manual `activities.search` en la capa de aplicación que cubra validación y ejecución de `ActivityService.search`, con cierre en éxito y excepción.
- Atributos seguros: `plancast.operation=activities.search`, presencia booleana de filtros (`plancast.filter.type.present`, `.location.present`, `.date.present`), `plancast.search.result_count` en éxito y código de error acotado cuando corresponda.
- Ejecución exitosa, sin resultados, inválida y con fallo de persistencia; no hace falta instrumentar internamente el servidor Mongo.
- Continuidad del contexto entrante del navegador, sin depender del UUID de F-025.

### No incluye
- Cambiar filtros, paginación, DTOs, reglas de disponibilidad o índices para optimizar antes de medir.
- Reemplazar los logs de F-022/F-024/F-025 ni instrumentar todos los jobs o endpoints.

## Recorrido actual verificado

`ActivityController.search` → `ActivityService.search` → `ActivityRepository.findByCriteria` → `MongoActivityRepository.findByCriteria` → `MongoTemplate.find` → mapeo a dominio → mapeo a resumen → `PageResponse.of`.

El repositorio filtra estados y filtros opcionales, ordena por `scheduledAt` y devuelve todas las coincidencias; `PageResponse.of` pagina después en memoria. No afirmar que Mongo ejecuta `limit/skip`. La autenticación también puede consultar `users` antes del span manual: distinguirla del acceso a `activities`.

## Criterios de aceptación

- [x] Una búsqueda con `traceparent` válido conserva el trace ID OTel entrante y su relación de parentesco; sin contexto crea una raíz, y un header inválido no rompe el request.
- [x] Jaeger muestra span HTTP servidor, span manual `activities.search` y acceso a `activities` descendiente del span manual. Las consultas de autenticación no se atribuyen al negocio.
- [x] La respuesta vacía es éxito; el span manual registra cero coincidencias y finaliza correctamente.
- [x] Un fallo Mongo marca el span de acceso y el span manual como error; HTTP conserva `500 INTERNAL_ERROR` sin filtrar detalles técnicos al cliente.
- [x] Un parámetro inválido conserva `400 INVALID_QUERY_PARAMETER`; si falla antes de entrar a `ActivityService.search`, no se inventan spans de negocio o Mongo.
- [x] Ningún span registra filtros libres, documentos, comandos Mongo con valores, contraseñas, JWT, email, identificadores personales ni URL con query string; sanitizar también atributos automáticos y mensajes de excepción.
  - Verificado a mano el 15/11/2026 con el stack local y el agente. Se revisaron 136 spans de `plancast-api` y las trazas de `plancast-web` en la API de Jaeger, después de búsquedas con 200, 400 y 401 y con un texto de ubicación conocido.
  - No aparecen el texto buscado, el email, el JWT ni la query string. Los spans de Mongo llevan colección y operación, sin el comando, porque el Collector borra `db.statement` y `db.query.text`.
  - El span manual lo cubre además `ActivitySearchTelemetryTest`. El saneamiento del Collector no tiene test automático.
- [x] Tests verifican parentesco, estado, atributos seguros y cierre de spans, además del contrato existente de F-006.

`ActivitySearchTelemetryTest` verifica, para el span manual `activities.search`:
- estado `UNSET` en éxito y `ERROR` con `plancast.error.code` en 400 y en un fallo real de Mongo (failpoint `failCommand` sobre el `find` de `activities`);
- que el span termina y no lleva eventos de excepción;
- que no hay span de negocio con 401;
- que ningún atributo tiene el texto de `location`, el email ni el JWT.

El parentesco con los spans HTTP y Mongo no se puede probar ahí, porque esos spans los crea el agente, que no corre en los tests. Sigue verificado a mano en Jaeger. El saneamiento de atributos automáticos y mensajes de excepción lo hace el Collector (`attributes/redact`, `transform/sanitize_errors`) y tampoco tiene test automático.

## Backend (Java 21 / Spring Boot)

- **Endpoints:** `GET /api/activities` existente. **Auth:** JWT sin cambios (ADR-040/041).
- **Capa:** aplicación para span manual; infraestructura para agente/driver. No OTel en entidades o puertos de dominio.
- **Puertos:** `ActivityRepository` existente. **Scheduler:** no. **Colecciones:** lectura de `activities`; auth puede leer `users`.

## Contratos API

### GET /api/activities

- **JWT:** requerido, usuario vigente en base; claims `sub`, `role`, `iat`, sin `exp`.
- **Request:** filtros opcionales `type`, `location`, `date` (YYYY-MM-DD), `page` (default 0), `size` (default 20), según F-006. Header opcional W3C `traceparent` y `tracestate` válido; no reemplazan autorización.
- **Response 200:** contrato de F-006 con `items`, `page`, `size`, `totalElements`, `totalPages` y alias `total`; sin IDs internos. `X-Trace-Id` sigue siendo UUID de F-025, independiente del trace ID OTel.
- **Errores:** 401 `AUTHENTICATION_REQUIRED`; 400 `INVALID_QUERY_PARAMETER`; 500 `INTERNAL_ERROR`. Body existente `{ "code", "message" }`.

## Casos de uso (Given / When / Then)

### Busqueda_contextoEntrante — happy
**Given** JWT válido, datos en Mongo y un contexto W3C válido
**When** se busca por `GET /api/activities`
**Then** 200 con el contrato de F-006 y spans HTTP, negocio y Mongo conectados dentro de ese trace ID OTel.

### Busqueda_sinCoincidencias — happy
**Given** JWT válido y filtros sin coincidencias
**When** se ejecuta la búsqueda
**Then** 200 con `items: []`, span manual finalizado sin error y `plancast.search.result_count=0`.

### Busqueda_parametroInvalido — error
**Given** JWT válido
**When** se solicita `GET /api/activities?date=no-es-fecha`
**Then** 400 `INVALID_QUERY_PARAMETER`, span HTTP con status code 400, sin span de búsqueda ni acceso a `activities`.

### Busqueda_mongoFalla — error
**Given** JWT válido y una prueba de integración que fuerza un fallo real del comando Mongo de búsqueda a `activities`, conservando la autenticación
**When** se realiza la búsqueda
**Then** 500 `INTERNAL_ERROR`, error localizable en los spans Mongo y `activities.search`, y ningún span abierto ni datos sensibles exportados.

### Busqueda_contextoAusenteOInvalido — edge
**Given** JWT válido y header W3C ausente o mal formado
**When** se busca
**Then** responde según F-006 y se crea una nueva traza válida sin excepción de propagación.

### Busqueda_sinJwt — error
**Given** request sin Bearer
**When** se busca
**Then** 401 `AUTHENTICATION_REQUIRED` y span servidor, sin span manual ni consulta de búsqueda a `activities`.

## Frontend (React / Vite / shadcn)

Reutiliza Explorar `/`; F-036 incorpora el padre web y el span HTTP cliente. Sin cambios visuales.

## Modelo de datos (desnormalizado)

Sin escrituras ni cambios de esquema. Conservar filtros de F-006 y día de Buenos Aires de ADR-047.

## Dependencias

- **Features:** F-006, F-011, F-025, F-034.
- **Pendientes arquitectura:** ninguno para esta feature.

Validación final del 17/11/2026: suite completa del backend con 261 tests aprobados, incluido ActivitySearchTelemetryTest. El parentesco HTTP/Mongo automático se verificó previamente en Jaeger y se conserva como evidencia manual. La suite del frontend aprobó sus 128 tests y el build de producción.

## Notas técnicas

Usar la API OTel manual sobre SDK del agente, sin mezclar otro SDK/tracer. Verificar y documentar instrumentación efectiva de Servlet/Spring/Mongo con las versiones elegidas. En tests usar exportador en memoria o Collector de prueba; no usar Jaeger como única comprobación automatizada. El fallo controlado del acceso a datos se define y documenta en F-039, nunca mediante un endpoint público nuevo.

Se verificaron en Jaeger el parentesco HTTP → negocio → Mongo, el conteo cero, los 400 por fecha y página inválidas, el 401 sin JWT y la ausencia del valor del filtro de prueba. Un header malformado devolvió 200. También se verificó una traza raíz sin contexto entrante. En el Compose aislado se verificó un rechazo real del comando find de activities mediante failCommand de MongoDB, con autenticación exitosa. La API devolvió 500 INTERNAL_ERROR, ambos spans quedaron en error y al desactivar el failpoint la búsqueda volvió a responder 200. Queda la cobertura automatizada.

## Trazabilidad

- HU-05 → F-006 / Explorar `/`.
- TP5 US-1 y trazas, pp. 3–4 → HTTP servidor, negocio manual, acceso Mongo y ejecución fallida.
