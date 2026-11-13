# Feature: Trazas del backend en la búsqueda de actividades

- **ID:** F-035
- **Entrega:** 5
- **Estado:** Draft
- **Casos de uso:** `BuscarActividades` (HU-05) observado; historia 1 de la Entrega 5
- **ADR relacionados:** ADR-051, **ADR-052** (propuesta: mecanismo), ADR-054, ADR-055, **ADR-056** (propuesta: nombres)

## Descripción

La API continúa la traza que abre el front y suma tres niveles bajo el mismo trace id:
- el span automático del servidor HTTP para `GET /api/activities`;
- un span manual `activities.search` para la operación de negocio;
- los spans de los accesos a Mongo de esa búsqueda.

Una búsqueda que falla deja el error marcado en el span donde ocurrió. El `traceId` de los logs y del header `X-Trace-Id` pasa a ser el de OpenTelemetry (ADR-055).

## Alcance

### Incluye
- Instrumentación automática de HTTP servidor y del driver de Mongo, con el mecanismo de ADR-052.
- Span manual `activities.search` en `ActivityService.search`, creado con la API de OpenTelemetry, como hijo del span HTTP.
- Atributos del span manual, de ADR-056:
  - `search.filter.type`, `search.filter.has_location`, `search.filter.has_date`;
  - `search.page`, `search.size`;
  - `search.results.total`, `search.results.returned`.
- Error en el span manual: estado `ERROR` y la excepción registrada cuando la búsqueda falla (`INVALID_QUERY_PARAMETER` o un error de Mongo).
- Propagación W3C: se acepta `traceparent` entrante.
- `traceId` del MDC y `X-Trace-Id` iguales al trace id de OpenTelemetry (ADR-055). Sin OpenTelemetry, se mantiene el UUID de F-025.

### No incluye
- Instrumentar otros endpoints a mano. Si el mecanismo automático los traza igual, no molesta, pero no se mide.
- Instrumentar el servidor de Mongo por dentro (la consigna lo deja afuera).
- Métricas (F-036).
- Cambiar la lógica de la búsqueda: la paginación en memoria se deja como está para poder medirla (§10 de arquitectura).

## Criterios de aceptación

- [ ] Un `GET /api/activities` con `traceparent` produce spans de la API dentro de ese mismo trace id; sin `traceparent`, la API abre una traza nueva.
- [ ] En Jaeger, `activities.search` es hijo del span HTTP del servidor, y los spans de Mongo son hijos de `activities.search`.
- [ ] `activities.search` lleva los atributos de ADR-056 y ninguno de los prohibidos: no aparecen el texto de `location`, ids de usuario ni de actividad, ni el JWT.
- [ ] Con `page=-1`, la respuesta es 400 `INVALID_QUERY_PARAMETER` y `activities.search` queda en `ERROR` con la excepción registrada; el span HTTP tiene status 400.
- [ ] Con Mongo detenido, el span de Mongo (o `activities.search`, si el driver no llega a abrir el suyo) queda en `ERROR`, y la respuesta es 500 `INTERNAL_ERROR`.
- [ ] El `X-Trace-Id` de la respuesta es el trace id que muestra Jaeger, y es el mismo `traceId` de las líneas de log de esa request.
- [ ] Hay tests sin Collector real para el span manual: un exportador en memoria del SDK de testing de OpenTelemetry verifica nombre, padre, atributos y estado de error.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/activities` (F-006), sin cambios de contrato |
| Auth | JWT, igual que F-006. El token nunca va a un atributo |
| Capa | aplicación (span de negocio en `ActivityService.search`) e infraestructura (configuración de OTel y filtro de F-025) |
| Puertos | `ActivityRepository.findByCriteria`, sin cambios |
| Scheduler | no |
| Colección(es) | `activities`, solo lectura |

## Contratos API

Sin endpoints HTTP nuevos; reutiliza `GET /api/activities` de F-006. La respuesta sigue teniendo `X-Trace-Id`, que ahora trae el trace id W3C (32 caracteres hex) en vez de un UUID.

## Casos de uso (Given / When / Then)

### Traza_busquedaCompleta — happy

**Given** el entorno de F-034 arriba y un JWT válido
**When** `GET /api/activities?type=AIRE_LIBRE` con un `traceparent` generado
**Then** Jaeger muestra bajo ese trace id el span HTTP del servidor, `activities.search` como hijo y al menos un span de Mongo como nieto; `search.filter.type = AIRE_LIBRE`

### Traza_sinDatosPersonales — happy

**Given** un JWT válido
**When** `GET /api/activities?location=Palermo`
**Then** `activities.search` tiene `search.filter.has_location = true`, y ningún atributo de ningún span contiene `Palermo`, el email del usuario ni el JWT

### Traza_errorDeValidacion — error

**Given** un JWT válido
**When** `GET /api/activities?page=-1`
**Then** 400 `INVALID_QUERY_PARAMETER`; `activities.search` en `ERROR` con la excepción registrada; no hay span de Mongo, porque la validación corta antes

### Traza_mongoCaido — error

**Given** el entorno arriba y `docker compose stop mongo`
**When** `GET /api/activities`
**Then** 500 `INTERNAL_ERROR`; en la traza, el error aparece en el acceso a la base y se propaga a `activities.search`

### TraceId_coincideConLogs — happy

**Given** un JWT válido
**When** `GET /api/activities`
**Then** el `X-Trace-Id` de la respuesta es igual al trace id de Jaeger y al `[traceId]` de la línea de access log de esa request

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — |
| API consumida | — |

El front que abre la traza es F-037.

## Modelo de datos (desnormalizado)

No cambia. Lee `activities`.

## Dependencias

- **Features:** F-006 (búsqueda), F-025 (filtro de `traceId`), F-034 (Collector y Jaeger).
- **Pendientes arquitectura:** **ADR-052** (mecanismo automático y cómo se obtiene el `Tracer`) y **ADR-056** (nombres y atributos).

## Notas técnicas

- El span manual se crea con la API (`Tracer` de `opentelemetry-api`), no con el SDK. El SDK lo provee el mecanismo de ADR-052. Esta separación hay que saber explicarla.
- `search.results.total` deja ver en la traza cuántos documentos se trajeron para devolver una página chica: es la evidencia de la hipótesis de §10 de arquitectura.
- La búsqueda de Telegram usa el mismo servicio y también generará `activities.search`, colgado de su propio span HTTP (el webhook). No es parte del recorrido medido.
- Al tocar el filtro de F-025 se mantiene el formato del access log; solo cambia de dónde sale el valor.
- Con Mongo detenido, el driver espera hasta el timeout de selección de servidor (30 s por defecto) antes de fallar. La traza de error va a mostrar esa espera; para la demo conviene saberlo, o bajar ese timeout en el perfil local.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| Entrega 5, historia 1 | Jaeger: traza de la búsqueda; arquitectura §7.6 |
