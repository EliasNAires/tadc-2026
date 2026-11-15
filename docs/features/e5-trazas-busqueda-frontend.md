# Feature: Traza de búsqueda desde el navegador

- **ID:** F-036
- **Entrega:** 5
- **Estado:** In Progress
- **Casos de uso:** `SeguirBusquedaCompleta` (HU-05; TP5 US-1)
- **ADR relacionados:** ADR-006, ADR-010, ADR-023; FED-003, FED-029, FED-031, ADR-051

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
- [ ] El span UI comienza al aplicar la búsqueda y termina cuando la respuesta nueva está procesada, aunque se muestren datos anteriores por `keepPreviousData`.
- [ ] Un resultado servido completamente desde caché puede terminar un span UI con `plancast.search.source=cache`, sin inventar HTTP/backend/Mongo. La demostración completa usa una query sin caché o un refetch comprobado.
- [x] Los reintentos existentes son intentos HTTP distintos bajo la misma operación UI; no se duplican spans cliente por interceptores e instrumentación automática simultánea.
- [ ] Un refetch de fondo sin interacción tiene operación propia; dos búsquedas simultáneas conservan contextos separados. Una cancelación finaliza su span y no se registra como error servidor.
- [x] Un error definitivo de búsqueda marca el span UI como error con código seguro; se puede localizar el fallo dentro de la misma traza de backend cuando lo hubo.
- [ ] No se propagan headers a terceros ni se instrumenta la propia exportación `/otel/**`; JWT, filtros libres, query strings y datos personales quedan fuera de la telemetría.
- [ ] Con telemetría deshabilitada o Collector caído, filtros, resultados y manejo de errores siguen funcionando según F-006/F-027.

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
