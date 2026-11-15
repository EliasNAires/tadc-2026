# Feature: Traza de búsqueda desde el navegador

- **ID:** F-036
- **Entrega:** 5
- **Estado:** In Progress
- **Casos de uso:** `SeguirBusquedaCompleta` (HU-05; TP5 US-1)
- **ADR relacionados:** ADR-006, ADR-010, ADR-023; FED-003, FED-029, FED-031, ADR-057

## Descripción

Instrumentar la búsqueda de Explorar en `tadc-2026-frontend` para que Jaeger muestre una única traza desde el inicio de la operación web hasta que la respuesta esté procesada y disponible para mostrar. Incluir solicitud HTTP cliente, recepción backend, negocio y Mongo de F-035. Fuente: TP5, p. 4.

## Alcance

### Incluye
- Inicializar una sola vez el SDK web y exportar spans OTLP al Collector por la ruta local definida en F-034.
- Span manual web `activities.search.ui` para la interacción de búsqueda y span HTTP cliente hijo por cada intento real de Axios/XHR.
- Propagación W3C hacia `/api/activities`; preservación explícita del contexto al cruzar promesas y los reintentos de TanStack Query.
- Finalizar tras procesar la respuesta disponible para el estado de la query, o al terminar con error/cancelación; no esperar al pintado del DOM.
- Distinguir respuestas de caché y refetch; conservar los comportamientos existentes de filtros, datos anteriores y respuestas fuera de orden.

### No incluye
- Instrumentar navegación completa, login, detalle, renderizado o métricas del navegador.
- Desactivar globalmente la caché o los reintentos para producir trazas más simples.
- Mostrar herramientas técnicas nuevas en la UI de producto.

## Criterios de aceptación

- [x] Una búsqueda que llega a red muestra en Jaeger un árbol coherente: `plancast-web` / `activities.search.ui` → HTTP cliente → HTTP servidor `plancast-api` → `activities.search` → Mongo.
- [x] El span UI comienza al aplicar la búsqueda y termina cuando la respuesta nueva está procesada, aunque se muestren datos anteriores por `keepPreviousData`.
  - Lo cubre el test `keepPreviousData` de `activitySearchTelemetry.test.ts`, con un `QueryObserver` real. Mientras la búsqueda nueva está en vuelo, se muestran los datos anteriores y su span sigue abierto. Cierra recién cuando llega su respuesta.
  - Con una mutación que cierra el span apenas se crea, el test falla.
- [x] Un resultado servido completamente desde caché puede terminar un span UI con `plancast.search.source=cache`, sin inventar HTTP/backend/Mongo. La demostración completa usa una query sin caché o un refetch comprobado.
- [x] Los reintentos existentes son intentos HTTP distintos bajo la misma operación UI; no se duplican spans cliente por interceptores e instrumentación automática simultánea.
- [x] Un refetch de fondo sin interacción tiene operación propia; dos búsquedas simultáneas conservan contextos separados. Una cancelación finaliza su span y no se registra como error servidor.
- [x] Un error definitivo de búsqueda marca el span UI como error con código seguro; se puede localizar el fallo dentro de la misma traza de backend cuando lo hubo.
- [x] No se propagan headers a terceros ni se instrumenta la propia exportación `/otel/**`; JWT, filtros libres, query strings y datos personales quedan fuera de la telemetría.
- [x] Con telemetría deshabilitada o Collector caído, filtros, resultados y manejo de errores siguen funcionando según F-006/F-027.

### Verificación (15/11/2026)

**Tests automáticos** (`src/lib/activitySearchTelemetry.test.ts`, 11 casos, sin Collector): reemplazan el exportador OTLP por uno en memoria y cubren:
- telemetría deshabilitada;
- API en otro origen, sin `traceparent`;
- búsqueda exitosa, con el intento HTTP como hijo y el `traceparent` del intento;
- Collector caído;
- error 500;
- cancelación de axios y de React Query;
- dos búsquedas simultáneas, cada una con su traza;
- refetch con interacción propia;
- caché;
- atributos sin filtros, query string ni token.

**Corrección:** el test de cancelación de React Query encontró que el span de interacción nunca terminaba. React Query restaura el estado anterior sin pasar por `success` ni `error`. Ahora el span termina cuando la query deja de buscar (`fetchStatus === 'idle'`).

**Entorno local con Chrome:**
- Las búsquedas inicial, por tipo y por ubicación generaron cada una una sola traza: `activities.search.ui` → `GET /api/activities` (web) → `GET /api/activities` (API) → `activities.search` → `find plancast.activities`.
- Volver a un filtro ya consultado generó solo `activities.search.ui` con `plancast.search.source=cache`.
- Con el Collector detenido, la búsqueda respondió 200 y la pantalla mostró el resultado; `/otel/v1/traces` respondió 502 sin afectar la UI.
- Ninguna traza contiene el texto de ubicación buscado ni la query string.

**Sin red ralentizada no se reproducen en el navegador**, porque contra la API local las respuestas tardan milisegundos: la cancelación por cambio de filtro en vuelo y dos búsquedas simultáneas. Los cubren los tests (`Explorar_cambioEnVuelo` y los de cancelación de `activitySearchTelemetry.test.ts`). La prueba manual de abajo los reproduce con la red ralentizada.

### Prueba manual (GUI)

Con el entorno local arriba (`README.md` § Observabilidad local) y un usuario logueado, en Explorar (`http://127.0.0.1/`):

1. **Recorrido completo:** elegir un tipo que no se haya buscado. En Jaeger (`http://127.0.0.1:16686`), servicio `plancast-web`, la traza más reciente tiene `activities.search.ui` como raíz y debajo HTTP web, HTTP API, `activities.search` y `find plancast.activities`.
2. **Caché:** volver a un tipo ya buscado. En Jaeger aparece una traza con solo `activities.search.ui` y `plancast.search.source=cache`.
3. **Cambio de filtro en vuelo:** en DevTools → Network, poner *3G* (antes "Slow 3G"; DevTools tiene que quedar abierto). Elegir un tipo y, antes de que llegue la respuesta, elegir otro. En Network la primera request aparece como *(canceled)*. En Jaeger, la interacción de la primera termina sin error y la segunda tiene su propia traza completa. Volver a *No throttling*.
   - Desde el 15/11/2026, el `queryFn` pasa a axios la señal de React Query, así que la búsqueda que queda sin uso se aborta (test `Explorar_cambioEnVuelo`).
   - Antes de ese cambio, la prueba del 15/11 mostró las dos requests completas: trazas `59e63659…` y `9be2bcba…`, ~2 s cada una, 7 spans, sin error.
   - Repetido con la imagen nueva el 15/11/2026: la request de Techada se abortó a los ~360 ms, sin respuesta. Su traza `2480284e…` cierra `activities.search.ui` sin error y el intento HTTP sin status; los spans de la API están porque la request ya había llegado al servidor. La de Mixta (`03b43d6c…`) terminó con 200 en ~2 s.
4. **Collector caído:** `docker compose --env-file deploy/.env -f deploy/compose.local.yml stop otel-collector`, buscar, y comprobar que los resultados se muestran y que en Network `/otel/v1/traces` da 502. Después, `start otel-collector`.
5. **Datos sensibles:** buscar por una ubicación inventada. En Jaeger, ningún span ni tag contiene ese texto.

**Resultado de la prueba manual (15/11/2026, Chrome):** los cinco pasos pasaron.
- Paso 1: traza `6baec4c7…`, 7 spans, del navegador a Mongo.
- Paso 2: span de caché `2c4712e8…`, más una recarga de fondo con traza propia `f502377b…`, porque los datos ya eran viejos para React Query.
- Paso 3: dos trazas separadas, sin error. Con 3G, la API tardó ~7 ms de 2,04 s: el resto fue red.
- Paso 4: con el Collector detenido, la búsqueda respondió 200 y `/otel/v1/traces` dio 502. La traza de esa búsqueda se pierde, como se espera.
- Paso 5: el buscador de la traza `ed9bdb45…` da 0 coincidencias para el texto de ubicación y 1 para `location.present`.

## Backend (Java 21 / Spring Boot)

- **Endpoints/Auth:** reutiliza F-006, JWT existente; no se modifica Spring Security.
- **Capa:** F-035 recibe el contexto. **Puertos:** ninguno nuevo. **Scheduler:** no. **Colecciones:** ninguna nueva.

## Contratos API

Reutiliza `GET /api/activities` de F-035/F-006: JWT obligatorio, filtros y respuesta paginada sin cambios; errores 401/400/500 con `{ code, message }`. Agrega únicamente headers de transporte W3C válidos, sin usar `X-Trace-Id` para propagarlos. Exportación OTLP por la ruta local de F-034, sin Bearer de PlanCast.

## Casos de uso (Given / When / Then)

### Explorar_trazaCompleta — happy
**Given** usuario autenticado, SDK habilitado y query sin caché
**When** aplica una búsqueda y llegan los resultados
**Then** resultados disponibles en la UI y una única traza con span UI finalizado, HTTP cliente/servidor, negocio y acceso Mongo conectados.

### Explorar_cache — edge
**Given** una query vigente de TanStack Query
**When** una búsqueda se satisface enteramente con esos datos
**Then** el span UI indica `cache` y no se agregan spans de red ficticios ni suben los contadores backend.

### Explorar_retry — edge
**Given** una consulta cuyo primer intento devuelve 500 y cuyo reintento permitido devuelve 200
**When** la query termina
**Then** un span UI exitoso contiene dos intentos HTTP diferenciados, con el primero fallido; el tiempo UI incluye la espera y no se duplica el segundo intento.

### Explorar_errorDefinitivo — error
**Given** búsqueda sin datos cacheados y fallo persistente en el acceso a `activities` del entorno de demo
**When** termina el último intento permitido
**Then** la UI muestra su error existente, el span UI termina en error y la traza permite ubicar el fallo de backend/Mongo.

### Explorar_busquedasSuperpuestas — edge
**Given** dos búsquedas con filtros distintos en curso
**When** termina primero la más nueva y luego la anterior o su cancelación
**Then** los spans finalizan con contextos independientes y la respuesta vieja no reemplaza la nueva.

### Explorar_exportadorCaido — error
**Given** Collector no disponible
**When** una búsqueda funciona
**Then** se muestran resultados sin esperar a la exportación y no queda una promesa o span de búsqueda abierto.

## Frontend (React / Vite / shadcn)

- **Ruta:** `/`, `ExplorePage.tsx`, UI de F-006 sin cambios de diseño.
- **Puntos actuales:** `hooks/queries/activities.ts` (`useSearchActivities`), `lib/api.ts`, `lib/apiClient.ts`, `lib/httpClientFactory.ts` (Axios) y `lib/queryClient.ts`.
- **Política existente verificada:** `staleTime` 30 s, un reintento ante red/5xx, sin retry de 4xx y refetch al recuperar foco. Instrumentar ese comportamiento, sin contabilizar renders React como búsquedas.
- **Configuración propuesta:** flag Vite para habilitar telemetría y endpoint OTLP del mismo origen; build sin flag conserva operación habitual.

## Modelo de datos (desnormalizado)

Sin cambios; spans web no almacenan el contenido de los resultados ni la identidad del usuario.

## Dependencias

- **Features:** F-006, F-009, F-034, F-035. Usa la implementación efectiva de TanStack Query; F-027 figura Ready en el índice aunque el código del repo frontend inspeccionado ya la usa. Conciliar ese estado al implementar, sin marcarla Done desde esta tarea.
- **Pendientes arquitectura:** ninguno para esta feature.

## Notas técnicas

Crear un span HTTP manual por intento en el cliente Axios de búsqueda e inyectar el contexto W3C explícitamente. No confiar solo en contexto global después de `await`: verificar explícitamente parentesco con el cliente Axios real. Comprobar StrictMode, cache hit, retry, refetch y descarte de respuestas viejas con tests frontend y una prueba real en Jaeger.

## Trazabilidad

- HU-05 / TP5 US-1 → Explorar `/`, buscar, cambiar filtro, limpiar y paginar.
- TP5 trazas, p. 4 → inicio web, HTTP cliente y respuesta disponible, continuidad con backend y error.
