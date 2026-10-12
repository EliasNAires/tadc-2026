# Feature: Manejo de requests con TanStack Query

- **ID:** F-027
- **Entrega:** 3
- **Estado:** Done
- **Casos de uso:** todos los que la SPA consume (HU-01–14, F-019, F-020) — sin cambios de comportamiento de negocio; cambia cómo la SPA pide, cachea y refresca datos (devolución del profesor)
- **ADR relacionados:** ADR-010, ADR-020, ADR-041; FED-031

## Descripción

La SPA deja de manejar a mano `loading` / `error` / `data` con `useState`, `useEffect` y `try/catch/finally`, y pasa a usar `@tanstack/react-query`. Las lecturas son `useQuery` y las escrituras `useMutation`, que después invalidan las lecturas afectadas. Los datos quedan en caché: si el usuario vuelve a una pantalla que ya visitó, ve al instante lo último que se trajo y la app lo actualiza en segundo plano, con un indicador chico de “Actualizando…” en vez del loader de pantalla completa. Desaparecen las banderas `cancelled` y el polling manual de notificaciones.

## Alcance

### Incluye
- Dependencia `@tanstack/react-query` (v5) en `tadc-2026-frontend`
- `QueryClient` en `src/lib/queryClient.ts` y `QueryClientProvider` en `main.tsx`, envolviendo `App`
- Claves de query centralizadas en `src/lib/queryKeys.ts`
- Hooks por recurso en `src/hooks/queries/`, que llaman a las funciones de `src/lib/api.ts` (que no cambian):

  | Hook | Función de `api.ts` | Clave |
  |------|---------------------|-------|
  | `useSearchActivities(filters)` | `searchActivities` | `['activities', 'search', filters]` |
  | `useActivity(externalId)` | `getActivity` | `['activities', externalId]` |
  | `useActivityWeather(externalId)` | `getActivityWeather` | `['activities', externalId, 'weather']` |
  | `useOpenVoting(externalId)` | `getOpenVoting` | `['activities', externalId, 'openVoting']` |
  | `useJoinPreview(externalId)` | `getJoinPreview` | `['activities', externalId, 'joinPreview']` |
  | `useMyActivities(role)` | `getMyActivities` | `['me', 'activities', role]` |
  | `useVotingDetail(externalId)` | `getVotingDetail` | `['votings', externalId]` |
  | `useVotingResults(externalId)` | `getVotingResults` | `['votings', externalId, 'results']` |
  | `useNotifications(read)` | `getNotifications` | `['me', 'notifications', read]` |
  | `useUnreadCount()` | `getUnreadNotificationsCount` | `['me', 'notifications', 'unreadCount']` |
  | `useAdminStatistics()` | `getAdminStatistics` | `['admin', 'statistics']` |
  | `useAdminUsers(params)` | `listAdminUsers` | `['admin', 'users', params]` |

- Mutaciones con sus invalidaciones:

  | Mutación | Invalida |
  |----------|----------|
  | `createActivity`, `updateActivity` | `['activities']`, `['me', 'activities']` |
  | `joinActivity`, `leaveActivity`, `cancelActivity` | `['activities', externalId]`, `['activities', 'search']`, `['me', 'activities']` |
  | `addReschedulingOption` | `['activities', externalId, 'openVoting']` |
  | `castVote` | `['votings', externalId]`, `['votings', externalId, 'results']` |
  | `markNotificationAsRead`, `markNotificationsAsReadBulk` | `['me', 'notifications']` |
  | `assignUserRole` | `['admin', 'users']` |

- Migrar a esos hooks: `ExplorePage`, `MyActivitiesPage`, `JoinActivityPage`, `EditActivityPage`, `useActivityDetail` (detalle de actividad), `VotingPage`, `NotificationContext` / `NotificationsPage`, `AdminStatsTab`, `AdminUsersTab`, y el submit de `CreateActivityPage` (alta y edición, que invalidan listados). Login y registro siguen con el submit de react-hook-form (F-026): no leen datos cacheados ni invalidan nada
- Política de caché por defecto: `staleTime` 30 s, `gcTime` 5 min, `refetchOnWindowFocus: true`, `retry: 1` y sin reintento ante respuestas 4xx
- Excepción de caché: pronóstico con `staleTime` 10 min (el backend ya cachea 1 h, ADR-020)
- Notificaciones: `useUnreadCount` con `refetchInterval: 30_000` siempre que haya sesión; la lista solo se pide con la bandeja montada (`enabled`) y, mientras está montada, también se refresca cada 30 s como hoy. Reemplaza el `setInterval` y los listeners de `focus` / `visibilitychange` de `NotificationContext`
- Paginación de Explorar y de `/admin/users` con `placeholderData: keepPreviousData`: al cambiar de página se sigue viendo la anterior hasta que llega la nueva
- Indicador “Actualizando…” chico (sin bloquear la pantalla) cuando `isFetching && !isPending`; loader o skeleton solo cuando `isPending` (no hay nada en caché)
- El indicador va pegado al bloque cuyos datos pueden cambiar por acciones de otros usuarios, no en un lugar fijo de la app:

  | Pantalla | Ubicación |
  |----------|-----------|
  | Explorar | A la derecha de la barra de filtros, antes de “Limpiar” / “Buscar” |
  | Mis actividades | A la derecha de la barra de filtros de rol y estado |
  | Detalle de actividad | En `ActivityHero`, junto al estado (solo la query de la actividad) |
  | Votación | Junto al título del bloque de resultados |
  | Notificaciones | A la derecha de las pestañas “No vistas” / “Vistas” |
  | Admin usuarios | En lugar de “N personas registradas” mientras refresca |
  | Admin estadísticas | Arriba de las métricas, donde hoy está “Cargando métricas…” |

- Sin indicador: editar actividad (formulario), unirse por link (pantalla de paso), badge del header (refresca cada 30 s) y submits (ya deshabilitan el botón)
- Componente `RefreshingIndicator`: `Loader2` con `animate-spin` + “Actualizando…” en `text-xs text-muted-foreground`, con `role="status"`. Cuando no está activo queda `invisible` (ocupa su lugar) para que la barra no se mueva
- `queryClient.clear()` en `login` y `logout` de `AuthProvider`, para que un usuario nunca vea datos cacheados de otro
- Helper de tests `renderWithProviders` en `src/test/` que crea un `QueryClient` nuevo por test con `retry: false`

### No incluye
- RTK Query ni Redux
- Persistir la caché en `localStorage`
- Updates optimistas: las mutaciones invalidan y esperan el refetch
- React Query Devtools
- Cambios de endpoints, contratos o textos de error
- Formularios con react-hook-form (F-026). Esta feature no depende de esa

## Criterios de aceptación

- [x] `@tanstack/react-query` figura en `dependencies` con versión fija en `package-lock.json`
- [x] Ninguna página ni hook de `src/` usa `useEffect` para pedir datos al API: todas las lecturas pasan por `useQuery`
- [x] Desaparecen las banderas `let cancelled` y los `useState` de `loading` / `error` de las lecturas migradas
- [x] Volver a una pantalla ya visitada muestra los datos cacheados sin el loader de pantalla completa y dispara un refetch en segundo plano si pasaron más de 30 s
- [x] Durante ese refetch se ve “Actualizando…” en la ubicación definida para esa pantalla y los datos anteriores siguen visibles
- [x] Un refetch en segundo plano no pisa lo que el usuario está escribiendo en editar actividad
- [x] Sumarse, bajarse o cancelar en el detalle actualiza el detalle, Explorar y Mis actividades sin recargar la página
- [x] Votar actualiza el detalle y los resultados de la votación
- [x] Marcar notificaciones como leídas actualiza la bandeja y el badge del header
- [x] El badge del header se actualiza solo cada 30 s y al volver a la pestaña
- [x] Cerrar sesión e ingresar con otro usuario no muestra datos del anterior
- [x] Un 403 `ADMIN_REQUIRED` en admin sigue mostrando `AdminForbidden` y no se reintenta
- [x] Un error de red o 5xx se reintenta una vez y después muestra el mismo mensaje que hoy
- [x] Los tests existentes pasan usando `renderWithProviders`; se suman los casos de abajo
- [x] `npm run lint`, `npm run build`, `npm run test:run` y `npm run format:check` terminan con exit code 0

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | — Reutiliza los existentes |
| Auth | — |
| Capa | — |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Contratos API

Sin endpoints HTTP nuevos. Reutiliza sin cambios los contratos de F-002, F-005, F-006, F-007, F-008, F-013, F-014, F-015, F-017, F-019 y F-020.

## Casos de uso (Given / When / Then)

Un bloque = un test de componente (Vitest + Testing Library) con `renderWithProviders` y la API mockeada, salvo que se indique otra cosa.

### Explorar_cacheAlVolver — happy

**Given** `searchActivities` devuelve 2 actividades; el usuario entró a Explorar y la lista se cargó
**When** navega a Mis actividades y vuelve a Explorar antes de que pasen 30 s
**Then** las 2 actividades se ven al instante, sin “Cargando…”; `searchActivities` se llamó una sola vez

### Explorar_refetchEnSegundoPlano — happy

**Given** Explorar ya cargado; los datos tienen más de 30 s (`staleTime` vencido)
**When** el usuario vuelve a la pantalla
**Then** se ven los datos anteriores y el indicador “Actualizando…”; al resolver el refetch se ven los nuevos y el indicador desaparece

### Explorar_cambioDeFiltroUnaQuery — happy

**Given** Explorar cargado con filtros vacíos
**When** el usuario elige el tipo “Techada”
**Then** `searchActivities` se llama una vez con `type: "TECHADA"` y `page: 0`

### Explorar_paginaMantieneAnterior — happy

**Given** Explorar en la página 1 con resultados
**When** el usuario toca “Siguiente”
**Then** mientras llega la página 2 se siguen viendo los resultados de la página 1

### Detalle_sumarseInvalida — happy

**Given** el detalle de una actividad donde el usuario no participa
**When** toca “Sumarme a la actividad” y `joinActivity` responde OK
**Then** se vuelve a pedir `getActivity` para ese `externalId`; el detalle muestra al usuario como participante; las queries `['activities', 'search']` y `['me', 'activities']` quedan invalidadas

### Detalle_errorDeCarga — error

**Given** `getActivity` rechaza con `{ code: "ACTIVITY_NOT_FOUND", message: "…" }`
**When** se abre el detalle
**Then** se muestra ese `message` y no se reintenta (es 4xx)

### Votacion_votarActualizaResultados — happy

**Given** una votación abierta donde el usuario no votó
**When** elige una opción y `castVote` responde OK
**Then** se vuelven a pedir `getVotingDetail` y `getVotingResults`; se ve “¡Tu voto fue registrado exitosamente!”

### Notificaciones_marcarLeidaActualizaBadge — happy

**Given** la bandeja con 2 no leídas y el badge en 2
**When** el usuario marca una como leída
**Then** la bandeja muestra 1 y el badge del header muestra 1

### Notificaciones_pollingBadge — happy

**Given** sesión iniciada y timers falsos de Vitest; `getUnreadNotificationsCount` devuelve 0 y después 3
**When** pasan 30 s
**Then** el badge del header muestra 3

### Notificaciones_listaSoloConBandeja — happy

**Given** sesión iniciada en Explorar (sin la bandeja montada)
**When** pasan 30 s
**Then** se pidió `getUnreadNotificationsCount` y nunca `getNotifications`

### Admin_forbiddenSinReintento — error

**Given** `getAdminStatistics` rechaza con 403 `{ code: "ADMIN_REQUIRED" }`
**When** se abre `/admin`
**Then** se ve `AdminForbidden`; `getAdminStatistics` se llamó una sola vez

### Sesion_logoutLimpiaCache — happy

**Given** el usuario A cargó Mis actividades
**When** cierra sesión e ingresa el usuario B, que abre Mis actividades
**Then** antes de la respuesta para B no se ve ningún ítem de A; `getMyActivities` se vuelve a llamar

### ErrorDeRed_reintentaUnaVez — error

**Given** `getMyActivities` rechaza dos veces con un error de red
**When** se abre Mis actividades (con un `QueryClient` de test con `retry: 1`)
**Then** `getMyActivities` se llamó 2 veces; se ve “No se pudieron cargar tus actividades”

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | Todas las que piden datos: `/`, `/activities/:externalId`, `/activities/:externalId/edit`, `/activities/:externalId/join`, `/votings/:externalId`, `/me/activities`, `/me/notifications`, `/admin`, `/admin/users` |
| Componentes | `QueryClientProvider` en `main.tsx`; hooks en `src/hooks/queries/`; `RefreshingIndicator` reutilizable (ubicación por pantalla en Alcance); `NotificationContext` se reduce a lo que no es request (pestaña activa, selección) o se reemplaza por los hooks |
| API consumida | Sin cambios — las mismas funciones de `src/lib/api.ts`, con `Authorization: Bearer` desde el interceptor de `apiClient` |
| Dependencia nueva | `@tanstack/react-query` |
| Wireframe | Sin cambios visuales salvo el indicador de refresco |

Configuración propuesta:

```ts
export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      gcTime: 5 * 60_000,
      refetchOnWindowFocus: true,
      retry: (failureCount, error) => !isClientError(error) && failureCount < 1,
    },
    mutations: { retry: false },
  },
})
```

`isClientError` mira el status de la respuesta de axios (400–499).

## Modelo de datos (desnormalizado)

No toca colecciones.

## Dependencias

- **Features:** F-009, F-010, F-006 (el estado `filters` de Explorar pasa a ser la clave de la query), F-013, F-014, F-015, F-017, F-019, F-020
- **Pendientes arquitectura:** —

## Notas técnicas

- Orden sugerido, un commit por paso: (1) provider, `queryClient`, `queryKeys`, `renderWithProviders` y limpieza en login/logout; (2) Explorar; (3) Mis actividades y join; (4) detalle y editar; (5) votación; (6) notificaciones; (7) admin; (8) submit de alta y edición con `useMutation`. Hasta el último paso conviven ambos estilos; la feature se cierra cuando no queda ninguna lectura con `useEffect`.
- Detalle: actividad, pronóstico y votación abierta pasan a ser tres queries independientes. Si falla el pronóstico, la actividad igual se muestra (hoy pasa lo mismo con los `try` separados de `useActivityDetail`). El pronóstico y la votación abierta se piden con `enabled: Boolean(activity)`.
- Editar actividad: la query que carga el formulario usa `refetchOnMount: 'always'` (siempre la versión actual al entrar, aunque haya caché del detalle), `staleTime: Infinity` y `refetchOnWindowFocus: false`. El form se muestra recién con `isFetchedAfterMount`, así nunca arranca con datos viejos y ningún refetch posterior lo reinicia.
- `currentUserId` hoy está en las dependencias del effect del detalle para volver a pedir al cambiar de usuario; con `queryClient.clear()` en login/logout eso ya no hace falta en la clave.
- `ALREADY_PARTICIPATING` y `PARTICIPATION_NOT_FOUND` se siguen tratando como éxito en join/leave: el `onError` de la mutación invalida el detalle igual que el `onSuccess`.
- `getOpenVoting` devuelve `null` cuando no hay votación; una query puede tener `null` como dato, no hace falta tratarlo como error.
- El mensaje de error se sigue armando con `getApiErrorMessage(error, '…')` a partir de `query.error`.
- En tests, un `QueryClient` compartido entre tests filtra caché de un caso al siguiente: siempre uno nuevo por render.
- Con la caché en 30 s, una actividad editada por otro usuario puede verse vieja hasta el próximo foco o refetch. Es aceptable: nada se decide en el cliente con esos datos y el backend sigue validando cada acción.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-05 | `/` (`index.html`) |
| HU-01–04, HU-06–07 | `/activities/:externalId`, `/activities/:externalId/join` |
| HU-10–11 | `/votings/:externalId` (`voting.html`) |
| HU-12 | `/me/activities` (`my-activities.html`) |
| HU-13 | `/me/notifications` y badge del header (`notifications.html`) |
| HU-14, F-019 | `/admin`, `/admin/users` |
| Devolución del profesor | FED-031 |
