# Feature: Traza del frontend en la búsqueda de actividades

- **ID:** F-037
- **Entrega:** 5
- **Estado:** Ready
- **Casos de uso:** `BuscarActividades` (HU-05) observado; historia 1 de la Entrega 5
- **ADR relacionados:** ADR-051, ADR-054, ADR-055, ADR-056 (nombres; el de este span puede ajustarse sin cambiar el diseño)

## Descripción

La SPA abre la traza de la búsqueda con un span manual `ui.activities.search`, que dura desde que arranca la consulta hasta que los datos están disponibles para mostrarse. La request de axios genera un span automático de cliente HTTP, hijo del anterior, y propaga `traceparent` al backend. Así la traza del front y la de la API son la misma (ADR-055). Los spans se exportan por OTLP/HTTP a `/otlp/` del mismo origen, y Nginx los pasa al Collector (ADR-054).

Solo se instrumenta esta interacción: ni el resto de la navegación, ni el renderizado, ni métricas del navegador.

## Alcance

### Incluye
- SDK web de OpenTelemetry (`@opentelemetry/sdk-trace-web` o equivalente) inicializado una vez, con `service.name = plancast-frontend`, exportador OTLP/HTTP a `/otlp/v1/traces` y propagador W3C.
- Instrumentación de XHR (axios usa XHR en el browser) que propaga `traceparent` solo a las URLs de la propia API (`/api/`).
- Span manual `ui.activities.search` alrededor de `searchActivities` dentro del `queryFn` de `useSearchActivities`, con la request de axios dentro de su contexto. Atributos acotados: `search.filter.type`, `search.filter.has_location`, `search.filter.has_date`, `search.page` y, al terminar, `search.results.returned`.
- Estado `ERROR` en `ui.activities.search` cuando la request falla, con el código de error de la API como atributo (`error.code`, por ejemplo `INVALID_QUERY_PARAMETER`), sin el mensaje libre.
- Activación por variable de build (por ejemplo `VITE_OTEL_ENABLED`): encendida en la imagen de la Entrega 5 y apagada por defecto, para no afectar la imagen de producción.
- `location /otlp/` en la configuración de Nginx que proxea a `otel-collector:4318`, sin romper el arranque de Nginx donde no hay Collector (ADR-054).

### No incluye
- Instrumentar otras pantallas, la navegación, el renderizado o Web Vitals.
- Métricas desde el browser.
- Generar carga desde navegadores: la carga de F-039 va contra el backend.

## Criterios de aceptación

- [ ] Una búsqueda en `/explore` genera en Jaeger una sola traza con `ui.activities.search` (servicio `plancast-frontend`) como raíz, el span de cliente HTTP como hijo y los spans de la API (F-035) debajo.
- [ ] El `X-Trace-Id` de la respuesta coincide con el trace id del span del front.
- [ ] `ui.activities.search` termina cuando la respuesta ya está parseada y disponible para el componente, no al enviar la request.
- [ ] Ningún atributo contiene el texto de `location`, el JWT ni datos del usuario. El header `Authorization` no aparece en los spans.
- [ ] Una búsqueda que la API rechaza deja `ui.activities.search` en `ERROR` con `error.code`.
- [ ] Con la variable de build apagada no se carga el SDK ni se hacen requests a `/otlp/`.
- [ ] Nginx arranca igual con la configuración que se usa en la nube, donde no existe `otel-collector`.
- [ ] Siguen pasando los tests de `ExplorePage` y de la búsqueda. Si se agrega un test del span, usa un exportador en memoria, sin Collector.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | consume `GET /api/activities` (F-006) |
| Auth | `Authorization: Bearer`, como hoy |
| Capa | — |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Contratos API

Sin endpoints HTTP nuevos en la API. Nuevo camino en Nginx, solo local:

### `POST /otlp/v1/traces` (Nginx → Collector, no es API de PlanCast)

| | |
|--|--|
| **JWT** | no |
| **Request** | OTLP/HTTP (protobuf o JSON) que arma el SDK web |
| **Response** | la del Collector (`200`) |
| **Errores** | `502` si el Collector no está; el SDK lo ignora y la app sigue funcionando |

## Casos de uso (Given / When / Then)

### TrazaFront_busqueda — happy

**Given** el entorno de F-034 con la imagen del front con OTel activado, y un usuario logueado
**When** el usuario busca en `/explore` con tipo `AIRE_LIBRE`
**Then** Jaeger muestra una traza con raíz `ui.activities.search` (`plancast-frontend`), un hijo de cliente HTTP `GET` y, debajo, el span HTTP de la API, `activities.search` y Mongo

### TrazaFront_sinDatosPersonales — happy

**Given** un usuario logueado
**When** busca con ubicación `Palermo`
**Then** `ui.activities.search` tiene `search.filter.has_location = true`, y ningún span del front contiene `Palermo` ni el JWT

### TrazaFront_errorApi — error

**Given** una búsqueda que la API responde con 4xx o 5xx (por ejemplo con la API caída o una página inválida forzada en la request)
**When** termina la request
**Then** `ui.activities.search` queda en `ERROR` con `error.code`, y la pantalla muestra el error como hoy

### TrazaFront_desactivada — happy

**Given** la imagen construida sin la variable de OTel
**When** el usuario busca
**Then** no hay requests a `/otlp/` y la búsqueda funciona igual

### Nginx_sinCollector — error

**Given** la configuración de Nginx que se usa en la nube, sin servicio `otel-collector`
**When** arranca el contenedor
**Then** Nginx arranca y sirve la SPA; un `POST /otlp/v1/traces` responde 502

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/explore` |
| Componentes | sin cambios visuales. Inicialización del SDK en el entrypoint (`main.tsx`), span en `useSearchActivities` (`src/hooks/queries/activities.ts`) o en `searchActivities` (`src/lib/api.ts`) |
| API consumida | `GET /api/activities` con `Authorization: Bearer` y `traceparent`; `POST /otlp/v1/traces` |

## Modelo de datos (desnormalizado)

No cambia.

## Dependencias

- **Features:** F-006, F-010 (pantalla de explorar), F-027 (TanStack Query), F-034 (Collector), F-035 (para ver la traza completa).
- **Pendientes arquitectura:** ninguno que la bloquee. Los nombres de ADR-056 pueden cambiar sin rediseñar.

## Notas técnicas

- TanStack Query cachea: si una búsqueda sale de la caché (`keepPreviousData`, `staleTime`), el `queryFn` no corre y no hay request. Por eso el span va dentro del `queryFn`: mide la búsqueda que realmente va al backend. Para la demo conviene una búsqueda nueva o invalidar la caché.
- `propagateTraceHeaderCorsUrls` (o su equivalente) debe limitarse a la API: no hace falta mandar `traceparent` a los tiles del mapa ni a otros orígenes.
- Las variables `VITE_*` se resuelven en el build (Dockerfile del front), no en runtime. La imagen con OTel activado es la que se construye en el compose de la Entrega 5.
- `ExplorePage` dispara la búsqueda al cambiar los filtros (`setFilters`), así que el span arranca cuando corre el `queryFn` y no en el submit del formulario. Si el grupo quiere medir desde el click, el span se abre en `handleSearch`, pero hay que pasar su contexto al `queryFn`.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| Entrega 5, historia 1 | `/explore` → Jaeger |
