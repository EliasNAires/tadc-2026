# Feature: Buscar actividades

- **ID:** F-006
- **Entrega:** 1
- **Estado:** Done
- **Casos de uso:** `BuscarActividades` (HU-05)
- **ADR relacionados:** ADR-008, ADR-013, ADR-036, ADR-047

## Descripción

Listado paginado y autenticado de actividades disponibles con filtros opcionales por tipo, ubicación y fecha.

## Alcance

### Incluye
- `GET /api/activities` con query params: `type`, `location`, `date`, `page`, `size`
- Respuesta con resumen: título, `externalId`, `scheduledAt`, `locationName`, status, conteo participantes
- Orden por fecha ascendente por defecto

### No incluye
- Búsqueda full-text avanzada
- Filtro por estado del clima
- Mapa geográfico

## Criterios de aceptación

- [x] Sin filtros devuelve actividades en estado `PROPUESTA`, `CONFIRMADA` o `REPROGRAMADA`; excluye `CANCELADA` y `FINALIZADA`
- [x] Filtro por `activityType` reduce resultados correctamente (comparación exacta sobre el catálogo cerrado `AIRE_LIBRE` \| `TECHADA` \| `MIXTA`, ADR-036)
- [x] Filtro por fecha compara el día calendario UTC de `scheduledAt` *(regla reemplazada por ADR-047: ver CA siguiente)*
- [x] Filtro por fecha compara el día calendario de Buenos Aires (`America/Argentina/Buenos_Aires`) de `scheduledAt`: una actividad a las 22:00 de Buenos Aires del día D aparece al filtrar por D, aunque en UTC sea D+1 (ADR-047)
- [x] Filtro por ubicación compara `locationName` por coincidencia parcial sin distinguir mayúsculas/minúsculas
- [x] Cada ítem expone `externalId` y badge-compatible `status`
- [x] Respuesta vacía → 200 con array vacío, no 404
- [ ] `ActivitySummaryResponse` expone `activityType` y `organizerUsername` (hoy no vienen; `ActivityCard` ya tiene las props listas pero quedan sin mostrar) — **coordinar con F-015**, que tiene el mismo hueco en `MyActivityItemResponse`; resolver los dos listados juntos para no dejarlos inconsistentes entre sí
- [x] Cada acción del usuario sobre los filtros (pill de tipo, Buscar, Limpiar, Anterior/Siguiente) dispara exactamente una búsqueda, derivada del estado; los handlers no llaman a la API directamente
- [x] Una respuesta de una búsqueda anterior no pisa los resultados de una búsqueda más nueva (sin race condition)
- [x] Reglas de los filtros: un pill de tipo busca al instante aplicando también lo escrito en ubicación y fecha (como antes del refactor); "Buscar" (botón o Enter) aplica ubicación y fecha; cambiar de tipo o buscar vuelve a la página 0; Anterior/Siguiente recorren la búsqueda aplicada sin tomar borradores sin aplicar; "Limpiar" resetea todo y vuelve a la página 0
- [x] Tests de frontend de los filtros de Explorar (tipo, ubicación, fecha, limpiar, paginación, estado vacío y error)
- [x] Los pills exponen su selección con `aria-pressed` (accesibilidad; sin cambio visual)
- [x] Paginación: oculta si el resultado entra en una sola página; "Anterior" deshabilitado en la primera y "Siguiente" en la última; texto "Página X de Y"
- [x] Mientras busca: se muestra "Cargando…" y "Buscar" queda deshabilitado; un error previo se limpia al iniciar una búsqueda nueva

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/activities` |
| Auth | JWT requerido |
| Capa | application (SearchActivitiesQuery), infra (ActivityRepository) |
| Puertos | `ActivityRepository.findByCriteria` |
| Scheduler | no |
| Colección(es) | `activities` — lectura |

## Contratos API

### `GET /api/activities`

| | |
|--|--|
| **JWT** | sí, requerido |
| **Request** | query opcional: `type` (uno de `AIRE_LIBRE` \| `TECHADA` \| `MIXTA`, ADR-036), `location`, `date` (día ISO `YYYY-MM-DD` interpretado como día calendario de Buenos Aires sobre `scheduledAt`, ADR-047; el formato del parámetro no cambia), `page` (default 0), `size` (default 20); header Bearer |
| **Response 200** | `{ "items": [ { "externalId", "title", "scheduledAt", "locationName", "status", "participantsCount", "maxParticipants", "activityType", "organizerUsername" } ], "page", "size", "total" }` — `items` vacío si no hay resultados (no 404). `activityType`: `AIRE_LIBRE` \| `TECHADA` \| `MIXTA` (ADR-036). `organizerUsername`: string, nullable — username del organizador. **Pendiente:** la API todavía no devuelve `activityType` ni `organizerUsername` (ver CA abierto y nota técnica 2026-10-12) |
| **Errores** | 401 si falta o es inválido el JWT; 400 query inválida |

Orden default: `scheduledAt` ascendente.

## Casos de uso (Given / When / Then)

### BuscarActividades — happy

**Given** actividades persistidas en estados activos y terminales
**When** `GET /api/activities` con JWT y sin filtros
**Then** 200; incluye solo `PROPUESTA`, `CONFIRMADA` y `REPROGRAMADA`; `items` paginado; orden `scheduledAt` asc; cada ítem tiene `externalId` y `status`

### BuscarActividades_filtroTipo — happy

**Given** actividades de distintos `activityType`
**When** `GET /api/activities?type=...`
**Then** 200 solo del tipo pedido

### BuscarActividades_tipoYOrganizador — happy (pendiente de implementación)

**Given** actividades de distintos organizadores y distintos `activityType`
**When** `GET /api/activities` con JWT
**Then** 200; cada ítem trae su `activityType` y el `organizerUsername` de su organizador

### BuscarActividades_vacio — happy

**Given** ningún resultado para los filtros
**When** `GET /api/activities?...`
**Then** 200 `{ "items": [], "page", "size", "total": 0 }` (no 404)

### BuscarActividades_fechaLocal — happy (ADR-047)

**Given** una actividad activa con `scheduledAt` = `2026-11-15T01:00:00Z` (22:00 del 14/11 en Buenos Aires) y otra con `scheduledAt` = `2026-11-14T02:00:00Z` (23:00 del 13/11 en Buenos Aires)
**When** `GET /api/activities?date=2026-11-14` con JWT
**Then** 200; `items` incluye la primera y no la segunda (el día se corta en `2026-11-14T03:00:00Z` – `2026-11-15T03:00:00Z`); `scheduledAt` sigue viniendo en UTC con `Z`

### BuscarActividades_sinJwt — error

**Given** una request sin `Authorization`
**When** `GET /api/activities`
**Then** 401

### Casos de UI — `ExplorePage` (tests de frontend, `searchActivities` mockeado)

### Explorar_cargaInicial — happy

**Given** el usuario autenticado entra a `/`
**When** se monta `ExplorePage`
**Then** una sola llamada a `searchActivities` sin filtros y `page` 0; se listan los ítems devueltos

### Explorar_pillTipo — happy

**Given** la carga inicial terminó
**When** el usuario toca el pill "Techada"
**Then** exactamente una llamada nueva con `type` `TECHADA` y `page` 0; el pill "Techada" queda con `aria-pressed=true` y "Todos" con `aria-pressed=false`

### Explorar_pillConBorrador — happy

**Given** el usuario escribió "Palermo" en ubicación sin tocar "Buscar"
**When** toca el pill "Techada"
**Then** exactamente una búsqueda con `type` `TECHADA`, `location` "Palermo" y `page` 0

### Explorar_ubicacionYFechaAlBuscar — happy

**Given** la carga inicial terminó
**When** el usuario escribe una ubicación y elige una fecha, sin tocar "Buscar"
**Then** no hay llamadas nuevas; al tocar "Buscar", exactamente una llamada con esa `location`, esa `date` y `page` 0

### Explorar_enterBusca — happy

**Given** el usuario escribió una ubicación
**When** presiona Enter en el input
**Then** una búsqueda con esa `location` y `page` 0

### Explorar_limpiar — happy

**Given** hay filtros aplicados
**When** el usuario toca "Limpiar"
**Then** los inputs de ubicación y fecha quedan vacíos, el pill "Todos" queda con `aria-pressed=true` y hay exactamente una llamada sin filtros y `page` 0

### Explorar_paginacion — happy

**Given** el resultado tiene más de una página
**When** el usuario toca "Siguiente" y después "Anterior"
**Then** una llamada con `page` 1 y otra con `page` 0, en ese orden

### Explorar_cambioDeFiltroVuelveAPagina0 — happy

**Given** el usuario está en la página 2 (`page` 1) de un resultado de varias páginas
**When** toca un pill, o toca "Buscar"
**Then** la búsqueda sale con `page` 0

### Explorar_paginacionNoTomaBorradores — happy

**Given** hay varias páginas y el usuario escribió en ubicación sin tocar "Buscar"
**When** toca "Siguiente"
**Then** la búsqueda usa la ubicación aplicada (no el borrador) y `page` 1

### Explorar_paginacionLimites — happy

**Given** un resultado de una sola página
**Then** la paginación no se muestra

**Given** un resultado de varias páginas
**Then** en la primera página "Anterior" está deshabilitado, en la última "Siguiente" está deshabilitado, y se muestra "Página X de Y"

### Explorar_respuestaViejaNoPisa — edge

**Given** el usuario toca "Techada" y enseguida "Mixta"
**When** la respuesta de "Techada" llega después que la de "Mixta"
**Then** se muestran los resultados de "Mixta"; la respuesta vieja se descarta

### Explorar_vacioYError — error

**Given** `searchActivities` devuelve `items` vacío, o falla
**When** termina la búsqueda
**Then** se muestra "No hay actividades para esos filtros." o el mensaje de error, respectivamente

### Explorar_cargando — happy

**Given** una búsqueda en curso
**Then** se ve "Cargando…" y "Buscar" está deshabilitado

### Explorar_errorSeLimpia — happy

**Given** se mostró un error de búsqueda
**When** una búsqueda nueva responde bien
**Then** el mensaje de error desaparece y se listan los resultados

### Explorar_tarjetaTipoYOrganizador — happy (pendiente de implementación)

**Given** `searchActivities` devuelve un ítem con `activityType` `TECHADA` y `organizerUsername` "ana"
**When** se renderiza `ExplorePage`
**Then** la tarjeta muestra el pill "Techada" y "Organizado por ana"

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/` |
| Componentes | Filtros por pills de tipo + ubicación/fecha (`ExplorePage`), lista de `ActivityCard`, paginación Anterior / Siguiente (FED-029); botón Buscar. `ExplorePage` mantiene un estado único de filtros aplicados `{ type, location, date, page }` más borradores para ubicación y fecha; la búsqueda es `useSearchActivities` (react-query, F-027) con los filtros aplicados como clave de la query |
| API consumida | `GET /api/activities?...` |

### Pendiente UI (React)
- Estado vacío / sin resultados: resuelto, tanto en el mock como en `ExplorePage.tsx` (`"No hay actividades para esos filtros."`).

## Modelo de datos (desnormalizado)

Lectura de `activities`; conteo `participants.length` para cupo.

## Dependencias

- **Features:** F-005, F-004
- **Pendientes arquitectura:** —
- **Pendiente cross-feature:** agregar `activityType`/`organizerUsername` a `ActivitySummaryResponse` (F-006) y a `MyActivityItemResponse` (F-015) — a coordinar con quien tenga F-015, ver CA y Notas técnicas. F-006 lo resuelve de su lado con el criterio de la nota 2026-10-12 (resolución de usernames en lote por página, `null` si no se encuentra), para que F-015 lo replique en `MyActivityItemResponse` y en `MyActivitiesPage` (que hoy no pasa `activityType`/`organizerUsername` a `ActivityCard`)

## Notas técnicas

- Wireframe: `index.html` (FED-003, FED-004).
- `location` se normaliza con `trim` y se compara parcialmente contra `locationName` sin distinguir mayúsculas/minúsculas.
- `date` se compara con el día calendario de Buenos Aires de `scheduledAt` (ADR-047; hasta la nota 2026-10-13 era el día UTC).
- En MongoDB E2: índices en `activityType`, `scheduledAt`, `locationName`.
- `type` filtra sobre el catálogo cerrado de `activityType` (`AIRE_LIBRE` \| `TECHADA` \| `MIXTA`, ADR-036). Un valor fuera del catálogo no es un error de esta feature (F-006 es solo lectura/filtro): simplemente no matchea ninguna actividad y devuelve `items: []`, igual que cualquier otro filtro sin resultados — la validación del catálogo vive en la creación (F-005).
- 2026-08-29: agregados tests de `ActivityFeaturesControllerTest` que faltaban para los CA ya tildados: filtro `location`, filtro `date`, paginación real (`page`/`size`) y 400 por query inválida.
- 2026-09-14: implementada la paginación real en `ExplorePage.tsx` (FED-029) — botones Anterior/Siguiente cableados a `page`/`size`, ocultos si el resultado entra en una sola página, mismo patrón ya usado en Admin usuarios.
- 2026-09-14 (revisión): `ActivitySummaryResponse` no incluye `activityType` ni `organizerUsername` — `ActivityCard` (componente compartido con F-015) ya tiene las props listas para mostrarlos (pill de tipo, "Organizado por…") pero nunca los recibe en Explorar; no rompe nada, solo quedan sin mostrarse. `MyActivityItemResponse` (F-015) tiene el mismo hueco — quedó como CA sin tildar arriba, a resolver coordinado entre F-006 y F-015 (mismo mapper/criterio en los dos DTOs para no dejarlos inconsistentes).
- 2026-09-29 (implementado — devolución Entrega 2; tests en `ExplorePage.test.tsx`, uno por cada caso de UI de arriba; el de race condition falla contra la versión anterior del componente y pasa con la nueva): en `ExplorePage.tsx` cada pill de tipo hacía `setType(val)` y además `void load({ type: val, ... })`, y "Limpiar" hacía 3 `setState` y además `load(...)`. `load()` recibía los valores nuevos por parámetro porque `setState` no actualiza el estado hasta el próximo render (stale closure): el dato viajaba duplicado (estado + argumento), cada handler tenía que acordarse de las dos cosas y quedaba una race condition (dos clicks rápidos disparan dos requests y la respuesta vieja puede pisar a la nueva).
  - **Solución elegida:** estado `filters` = filtros aplicados `{ type, location, date, page }` + borradores locales para ubicación y fecha. Cada handler hace un único `setFilters`; un único `useEffect([filters])` llama a `searchActivities`, con un flag `cancelled` en el cleanup (mismo patrón que `JoinActivityPage.tsx`) para descartar respuestas viejas. Desaparecen los parámetros-override de `load()`, el `eslint-disable` de la carga inicial y los `void`.
  - **Por qué se quitan los `void`:** marcan una promesa ignorada a propósito (estilo de la regla `no-floating-promises` de typescript-eslint), pero el proyecto usa oxlint sin esa regla y la búsqueda atrapa sus errores con try/catch, así que la promesa nunca rechaza: eran ruido.
  - **Alternativa descartada:** búsqueda "en vivo" (`useEffect` por campo + debounce en ubicación, sin botón Buscar). Cambia la UX respecto del wireframe/FED-029, necesita debounce y resetear la página con dos efectos es fuente de doble fetch.
  - **Alternativa a futuro:** react-query, sugerida por el profesor. No se implementa en este fix porque es una decisión de toda la SPA; queda documentada en FED-031 con lo que implicaría. El estado `filters` de la solución A queda como `queryKey` natural si se adopta.
  - **Hallazgo de revisión (implementado; 17 tests en `ExplorePage.test.tsx`):**
    - El refactor hacía que el pill ignorara el borrador de ubicación/fecha, a diferencia del comportamiento previo: la pantalla podía mostrar en el input un filtro que no se estaba aplicando. Se decide que el pill aplique también los borradores (un solo `setFilters` con `type`, `location`, `date` y `page` 0).
    - La paginación sigue usando **solo** los filtros aplicados, a propósito: en el código viejo tomaba lo escrito en los inputs, así que cambiar el texto y tocar "Siguiente" mostraba la página 2 de otra búsqueda. Eso se considera un bug y no se preserva.
    - Se agrega `aria-pressed` a los pills.
    - Seis líneas del componente se podían romper sin que fallara ningún test (reset de página en pill y en Buscar, `setError(null)`, `disabled={loading}`, condición `totalPages > 1`, límite de "Siguiente"); se agregan los casos de UI de arriba para cubrirlas.
  - **Actualización 2026-10-12:** con F-027 (`docs/features/e3-react-query.md`) el `useEffect([filters])` + flag `cancelled` se reemplazó por `useSearchActivities({ ...filters, size: PAGE_SIZE })` (`src/hooks/queries/activities.ts`). Las respuestas viejas las descarta react-query por clave de query (`filters` es la clave, como se preveía arriba). La alternativa react-query dejó de ser "a futuro" (ver FED-031 / F-027). El diseño de filtros aplicados + borradores, los handlers con un único `setFilters` y los 17 tests de `ExplorePage.test.tsx` (ahora con `renderWithProviders`) siguen igual.
- 2026-10-12 (pendiente de implementación): `ActivitySummaryResponse` suma `activityType` y `organizerUsername`. Los usernames se resuelven **en lote por página**: se juntan los `organizerId` distintos de los ítems y se buscan con una sola consulta, no una por ítem (evita N+1). Requiere un método nuevo en el puerto `UserRepository` para buscar varios usuarios por id, implementado en el adaptador Mongo. Si un organizador no se encuentra, `organizerUsername` es `null`. No cambian filtros, paginación ni orden.
- 2026-10-13 (ADR-047, implementado): el filtro `date` pasa a ser un día calendario de Buenos Aires. En `MongoActivityRepository.findByCriteria` los límites del rango pasan de `date.atStartOfDay(ZoneOffset.UTC)` / `date.plusDays(1).atStartOfDay(ZoneOffset.UTC)` a `atStartOfDay` en `America/Argentina/Buenos_Aires`, con la constante `BusinessTime.ZONE` del dominio (ADR-047; el adaptador la importa de `domain`). El parámetro sigue siendo `YYYY-MM-DD` y `scheduledAt` sigue en UTC: el contrato no cambia. El test de filtro `date` de `ActivityFeaturesControllerTest` (2026-08-29) que asumía días UTC se ajusta, y se suma el caso `BuscarActividades_fechaLocal` (`ActivityFeaturesControllerTest.buscarActividades_fechaLocal`; el test de filtro `date` existente no necesitó cambios), más `MongoPersistenceSwitchTest.findByCriteriaYCountActiveOnDay_cortanElDiaEnBuenosAires` sobre el adaptador. El front (`ExplorePage`) no cambia: manda el día que eligió el usuario.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-05 | `index.html` |
