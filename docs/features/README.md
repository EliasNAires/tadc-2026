# Features — PlanCast

Índice de features técnicas implementables. Mantenido por la skill `features-writer`.

## Stack decidido

| Capa | Tecnología |
|------|------------|
| Backend | Java 21 (LTS) + Spring Boot 4.1.1 (servicio único) — ADR-018 |
| Build | Maven exclusivamente — wrapper `mvnw` / `mvnw.cmd` versionado (ADR-018) |
| Workers | Spring `@Scheduled` (Monitor, Notificador, cierre votaciones) |
| Frontend | React + Vite + shadcn/ui |
| Servidor | Nginx |
| Persistencia | **MongoDB** — DER desnormalizado ([der-denormalized.md](../arquitecture/diagrams/der-denormalized.md), ADR-017) |

## Modelo de datos (colecciones)

| Colección | Contenido embebido |
|-----------|-------------------|
| `users` | Perfil: `username`, `passwordHash`, `phone`, `email`, `role` (`USER` \| `ADMIN`), `weatherProvider` (`CURRENT` \| `LEGACY`, ADR-048) |
| `activities` | Reglas climáticas, política reprogramación, `participants[]` |
| `votings` | `options[]` |
| `votes` | — |
| `notifications` | — |
| `weatherObservations` | — Índice TTL sobre `fetchedAt`, 90 días (ADR-046) |
| `weatherUsageCounters` | Documento único: `total` y `bySource`. No se expone en la API (ADR-046) |

## Identidad

- Sesión **JWT** (`Authorization: Bearer`); claims: `sub` (= `User.id`, UUID), `role`, `iat`. **Sin `exp`** (ADR-022, ADR-040). El `role` es para el front; el backend lo resuelve desde base en cada request (ADR-041).
- Emisión: `POST /api/auth/login` (`email` + `password`) o `POST /api/auth/signup` (`email` + `password`; siempre `role: USER`) — ADR-027, ADR-039.
- Contraseña: longitud &gt; 2; persistida como `passwordHash`. Sin cambio/recuperación ni update de usuario en estas entregas.
- Recursos en API por `externalId` (UUID), salvo `User`, que tiene un único `id` (UUID) expuesto tal cual (ADR-037).
- Invitación: link `/api/activities/{externalId}/join`.

## Contratos API

Cada feature incluye **Contratos API** (si hay HTTP) y **Casos de uso (Given / When / Then)** para armar tests 1:1. JWT, Request, Response. Todos los endpoints funcionales usan `/api` (ADR-023); solo health `/actuator/**` y documentación `/man/**` quedan fuera. Errores: `{ "code", "message" }` según el catálogo normativo [`error_catalog.md`](../arquitecture/error_catalog.md). `id` interno no se expone. Naming **camelCase** (ADR-021). Swagger: F-004.

## Estados SDD

| Estado | Significado |
|--------|-------------|
| **Draft** | La especificación todavía contiene decisiones, contratos o dependencias funcionales abiertas. |
| **Ready** | La especificación está cerrada y puede implementarse cuando sus dependencias estén disponibles. No significa que ya esté programada. |
| **In Progress** | La implementación está en curso. |
| **Done** | Implementación, tests, contrato OpenAPI y documentación cumplen la Definition of Done. |

## Índice de features

| ID | Archivo | Entrega | Estado | Casos de uso / foco |
|----|---------|---------|--------|---------------------|
| F-001 | [e1-bootstrap-spring-boot.md](e1-bootstrap-spring-boot.md) | 1 | Done | Capas, contenedor, health |
| F-002 | [e1-auth-session-jwt.md](e1-auth-session-jwt.md) | 1 | Done | Login, registro, JWT (`admin`) |
| F-003 | [e1-repositorios-memoria.md](e1-repositorios-memoria.md) | 1 | Done | Puertos + adaptador memoria |
| F-004 | [e1-openapi-contratos.md](e1-openapi-contratos.md) | 1 | Done | springdoc + `/man/swagger` |
| F-005 | [e1-crear-actividad.md](e1-crear-actividad.md) | 1 | Done | HU-01–04; creación y confirmación automática inicial (ADR-024) |
| F-006 | [e1-buscar-actividades.md](e1-buscar-actividades.md) | 1 | Done | HU-05 |
| F-007 | [e1-participantes-actividad.md](e1-participantes-actividad.md) | 1 | Done | HU-06; plazos join/leave (ADR-031) |
| F-008 | [e1-consultar-pronostico.md](e1-consultar-pronostico.md) | 1 | Done | HU-07; coords obligatorias (ADR-034) |
| F-009 | [e2-spa-react-nginx.md](e2-spa-react-nginx.md) | 2 | Done | React + Vite + shadcn + Nginx |
| F-010 | [e2-ui-actividades-core.md](e2-ui-actividades-core.md) | 2 | Draft | HU-01–07 UI; CA React ok; pendiente polish wireframe |
| F-011 | [e2-adaptador-nosql.md](e2-adaptador-nosql.md) | 2 | Done | Persistencia MongoDB |
| F-012 | [e2-monitor-clima-votacion.md](e2-monitor-clima-votacion.md) | 2 | Done | HU-08–09; ventana `warningAnticipation` (ADR-032); límites alternativas §10 (defaults E2); horarios en hora de Buenos Aires (ADR-047); alternativa manual también en `/votings/:id` (FED-035) |
| F-013 | [e2-votaciones.md](e2-votaciones.md) | 2 | Done | HU-10–11; empate → cancelar (ADR-030); pendiente UI KEEP |
| F-014 | [e2-notificaciones.md](e2-notificaciones.md) | 2 | Done | HU-13; UI + Telegram stub (ADR-033); badge unread (`unread-count`) |
| F-015 | [e2-mis-actividades.md](e2-mis-actividades.md) | 2 | Done | HU-12; `GET /api/users/me/activities` + listado |
| F-016 | [e3-despliegue-nube.md](e3-despliegue-nube.md) | 3 | Done | Oracle Always Free o EC2 t4g.small (Nginx+API always-on) + Atlas; compose local con Mongo |
| F-017 | [e3-estadisticas-admin.md](e3-estadisticas-admin.md) | 3 | Done | HU-14; métricas admin + pantalla `/admin` |
| F-018 | [e3-telegram.md](e3-telegram.md) | 3 | Done | Bot API + canal notificaciones (ADR-006, ADR-033) |
| F-019 | [e3-admin-usuarios.md](e3-admin-usuarios.md) | 3 | Done | Asignar/quitar `ADMIN`; listado `/admin/users` |
| F-020 | [e3-editar-actividad.md](e3-editar-actividad.md) | 3 | Done | `PUT /api/activities/{externalId}`; organizador o `ADMIN` |
| F-021 | [e3-retencion-observaciones.md](e3-retencion-observaciones.md) | 3 | Done | TTL 90 días de observaciones; contador acumulado (ADR-046) |
| F-022 | [e3-log-errores-no-anticipados.md](e3-log-errores-no-anticipados.md) | 3 | Ready | Log del `500 INTERNAL_ERROR` |
| F-023 | [e3-prettier-frontend.md](e3-prettier-frontend.md) | 3 | Done | Prettier en `tadc-2026-frontend` (FED-033) |
| F-024 | [e3-log-errores-cliente.md](e3-log-errores-cliente.md) | 3 | Done | `WARN` en los handlers 4xx de `GlobalExceptionHandler` |
| F-025 | [e3-access-log-trace-id.md](e3-access-log-trace-id.md) | 3 | Done | Access log + `traceId` por request (MDC y `X-Trace-Id`) |
| F-026 | [e3-react-hook-form.md](e3-react-hook-form.md) | 3 | Done | Alta/edición, login y registro con `react-hook-form` (FED-034) |
| F-027 | [e3-react-query.md](e3-react-query.md) | 3 | Ready | Lecturas y mutaciones de la SPA con TanStack Query + caché (FED-031) |
| F-028 | [e4-host-proveedor-legacy.md](e4-host-proveedor-legacy.md) | 4 | Done | Réplicas del binario detrás de `legacy-lb` (ADR-050) y documento `docs/legacy-weather-provider.md` con lo reproducido |
| F-029 | [e4-preferencia-proveedor-clima.md](e4-preferencia-proveedor-clima.md) | 4 | Done | Toggle por usuario: proveedor actual o legacy. Valor inicial `CURRENT` (ADR-048) |
| F-030 | [e4-adaptador-clima-legacy.md](e4-adaptador-clima-legacy.md) | 4 | Done | `POST /rpc` → `Forecast`; la consulta usa la preferencia. Monitor bloqueado por ADR |
| F-031 | [e4-resiliencia-clima-legacy.md](e4-resiliencia-clima-legacy.md) | 4 | Done | Timeout, retry, breaker y rate limit por cliente HTTP (ADR-049); el legacy cae a la cadena actual |
| F-032 | [e4-estadisticas-proveedores-clima.md](e4-estadisticas-proveedores-clima.md) | 4 | Done | Breaker por cliente HTTP, hit ratio de las dos cachés y serie en `/admin` |
| F-033 | [e4-load-test-proveedor-legacy.md](e4-load-test-proveedor-legacy.md) | 4 | Done | k6 con legacy en marcha y con legacy caído |
| F-034 | [e5-stack-observabilidad.md](e5-stack-observabilidad.md) | 5 | Draft | Collector, Prometheus, Grafana y Jaeger en el Compose local, con un solo comando. Bloqueada por ADR-053 |
| F-035 | [e5-trazas-backend-busqueda.md](e5-trazas-backend-busqueda.md) | 5 | Draft | HTTP y Mongo automáticos + span manual `activities.search`; `traceId` de OTel en logs (ADR-055). Bloqueada por ADR-052 |
| F-036 | [e5-metricas-backend-busqueda.md](e5-metricas-backend-busqueda.md) | 5 | Draft | Las 4 métricas del recorrido, con atributos acotados. Bloqueada por ADR-052 |
| F-037 | [e5-trazas-frontend-busqueda.md](e5-trazas-frontend-busqueda.md) | 5 | Ready | Span `ui.activities.search` en el front, `traceparent` al backend, export por `/otlp/` de Nginx |
| F-038 | [e5-dashboard-grafana.md](e5-dashboard-grafana.md) | 5 | Draft | Los 5 paneles con su PromQL, provisionados y versionados. Espera los nombres de ADR-056 |
| F-039 | [e5-carga-y-analisis.md](e5-carga-y-analisis.md) | 5 | Draft | k6 `baseline` y `high` con el mismo seed, demora opcional y análisis en el README |

## Orden de implementación

Hacer **una feature a la vez**, en este orden. No saltar dependencias (p. ej. clima antes de crear actividad).

### Entrega 1 — API

| # | ID | Por qué va acá |
|---|-----|----------------|
| 1 | **F-001** Bootstrap | Proyecto, `.properties`, health, Security deny-all |
| 2 | **F-003** Repos memoria | Puertos; Auth y actividades los necesitan |
| 3 | **F-002** Auth JWT | Login/register; el resto de `/api` lleva Bearer |
| 4 | **F-004** springdoc | `/man/swagger`; se va completando al agregar cada controller |
| 5 | **F-005** Crear actividad | Agregado `activities` |
| 6 | **F-006** Buscar | Listado sobre lo creado |
| 7 | **F-007** Participantes | Join/leave + preview público |
| 8 | **F-008** Pronóstico | 3 adapters + failover; hace falta lat/lng de F-005 |

### Entrega 2 — UI + Mongo + workers

| # | ID | Por qué va acá |
|---|-----|----------------|
| 9 | **F-009** SPA + Nginx | Shell React, proxy `/api`, interceptor JWT |
| 10 | **F-010** UI core | Login, explorar, crear, detalle, join (API E1) |
| 11 | **F-015** Mis actividades | Listado; API `GET /api/users/me/activities` |
| 12 | **F-011** MongoDB | Única implementación de los puertos de persistencia |
| 13 | **F-014** Notificaciones | Modelo + bandeja **antes** del monitor (el job escribe acá) |
| 14 | **F-012** Monitor | Reusa `WeatherProvider` de F-008; abre votaciones |
| 15 | **F-013** Votaciones | Voto + cierre `@Scheduled`; notifica vía F-014 |

### Entrega 3 — Nube

| # | ID | Por qué va acá |
|---|-----|----------------|
| 16 | **F-016** Deploy | VM Azure + Cloudflare Tunnel (Nginx+API) + Atlas; compose local Nginx+API+Mongo |
| 17 | **F-017** Admin stats | JWT `admin`; métricas sobre datos E2 |
| 18 | **F-019** Admin usuarios | Listar usuarios y asignar/quitar `ADMIN`; después de F-017 |
| 19 | **F-018** Telegram | Bot API (webhook) + `TelegramChannel`; mismos casos de uso que la API; después de F-014 |
| 20 | **F-020** Editar actividad | `PUT` de los datos del alta; organizador o `ADMIN` en base |
| 21 | **F-021** Retención clima | TTL de observaciones y contador que no baja (ADR-046); después de F-017 |
| 22 | **F-022** Log de 500 | `handleUnexpected` deja stack en el log y el body sigue genérico |
| 23 | **F-023** Prettier | Config y scripts de formato en el frontend; pasada en commit propio |
| 24 | **F-024** Log 4xx | `WARN` sin stack en los handlers de errores anticipados; después de F-022 |
| 25 | **F-025** Access log + traceId | Filtro que correlaciona todos los logs de una request |
| 26 | **F-026** react-hook-form | Formularios de alta/edición, login y registro; independiente de F-027 |
| 27 | **F-027** TanStack Query | Caché y refetch de todas las lecturas; migración por pantalla |

### Entrega 4 — Proveedor de clima legacy

Las seis están en **Done**. Los ADR que las bloqueaban quedaron cerrados (ADR-048, ADR-049, ADR-050). Sigue abierto, fuera de estas features, de quién es la preferencia que usa el monitor (ver pendientes de arquitectura).

| # | ID | Por qué va acá |
|---|-----|----------------|
| 28 | **F-028** Host + documento | Login con `@frba.utn.edu.ar`, Compose, y `docs/legacy-weather-provider.md` con el contrato y las fallas que se reproduzcan. Bloquea los umbrales. |
| 29 | **F-029** Preferencia | No necesita el binario. ADR-048 fija `CURRENT` para el alta y para los documentos sin el campo, sin migrar. Campo, los dos endpoints y el toggle en `/settings`. |
| 30 | **F-030** Adaptador | Rutea la consulta (SPA y `/clima`) según F-029. El monitor sigue en F-008 hasta el ADR de “de quién es la preferencia”. |
| 31 | **F-031** Resiliencia | Policy por cliente HTTP (ADR-049). Si el legacy falla, la consulta sigue por la cadena actual. |
| 32 | **F-032** Stats de proveedores | Un breaker por cliente HTTP, hit ratio de las dos cachés y la serie de cambios en `/admin`. |
| 33 | **F-033** Load test | Dos corridas k6. El escenario caído demuestra F-031. |

### Entrega 5 — Observabilidad

Un solo recorrido instrumentado: la búsqueda de actividades (ADR-051). Están en **Draft** las que dependen de las decisiones abiertas del grupo: el mecanismo de instrumentación del backend (ADR-052), el armado del Compose (ADR-053) y los nombres de métricas y spans (ADR-056). F-037 ya está en **Ready**.

| # | ID | Por qué va acá |
|---|-----|----------------|
| 34 | **F-034** Stack de observabilidad | Primero que llegue una métrica y una traza a Grafana y Jaeger (recomendación de la consigna). Bloquea a todas las demás. |
| 35 | **F-035** Trazas backend | La parte central de la traza: HTTP, negocio y Mongo. Necesita ADR-052. |
| 36 | **F-036** Métricas backend | Comparte el punto de instrumentación con F-035; se puede hacer en paralelo. |
| 37 | **F-037** Traza frontend | Independiente del mecanismo del backend; para ver la traza entera hace falta F-035. |
| 38 | **F-038** Dashboard | Necesita las series reales de F-036 en Prometheus. |
| 39 | **F-039** Carga y análisis | Al final: necesita el dashboard y las trazas para comparar los escenarios. |

```mermaid
flowchart TB
  subgraph E1["Entrega 1"]
    F001[F-001 Bootstrap] --> F003[F-003 Repos memoria]
    F003 --> F002[F-002 Auth JWT]
    F002 --> F004[F-004 Swagger]
    F004 --> F005[F-005 Crear]
    F005 --> F006[F-006 Buscar]
    F005 --> F007[F-007 Participantes]
    F005 --> F008[F-008 Clima failover]
  end

  subgraph E2["Entrega 2"]
    F009[F-009 SPA] --> F010[F-010 UI core]
    F010 --> F015[F-015 Mis actividades]
    F003 --> F011[F-011 MongoDB]
    F011 --> F014[F-014 Notificaciones]
    F008 --> F012[F-012 Monitor]
    F014 --> F012
    F011 --> F012
    F012 --> F013[F-013 Votaciones]
  end

  subgraph E3["Entrega 3"]
    F016[F-016 Deploy] --> F017[F-017 Admin]
    F017 --> F019[F-019 Admin usuarios]
    F019 --> F020[F-020 Editar actividad]
    F017 --> F021[F-021 Retención clima]
    F014 --> F018[F-018 Telegram]
    F022[F-022 Log 500]
    F023[F-023 Prettier]
    F022 --> F024[F-024 Log 4xx]
    F025[F-025 Access log + traceId]
    F026[F-026 react-hook-form]
    F027[F-027 TanStack Query]
  end

  subgraph E4["Entrega 4"]
    F028[F-028 Host legacy] --> F030[F-030 Adaptador]
    F029[F-029 Preferencia] --> F030
    F030 --> F031[F-031 Resiliencia]
    F031 --> F032[F-032 Stats proveedores]
    F031 --> F033[F-033 Load test]
  end

  subgraph E5["Entrega 5"]
    F034[F-034 Stack observabilidad] --> F035[F-035 Trazas backend]
    F034 --> F036[F-036 Métricas backend]
    F034 --> F037[F-037 Traza frontend]
    F035 --> F037
    F036 --> F038[F-038 Dashboard]
    F035 --> F039[F-039 Carga y análisis]
    F038 --> F039
  end

  F008 --> F009
  F007 --> F015
  F001 --> F022
  F001 --> F025
  F009 --> F023
  F010 --> F026
  F020 --> F026
  F010 --> F027
  F020 --> F027
  F016 --> F028
  F008 --> F030
  F018 --> F030
  F017 --> F032
  F006 --> F035
  F025 --> F035
  F016 --> F034
  F033 --> F039
  E1 --> E2 --> E3 --> E4 --> E5
```

## Trazabilidad UI

Wireframes HTML en [`../frontend/design/`](../frontend/design/) — migrados a React en F-009/F-010/F-015. **Documentación canónica de UI:** solo en este repo (`docs/frontend/`); el repo `tadc-2026-frontend` no duplica wireframes ni FEDs.

| Wireframe | Feature(s) |
|-----------|------------|
| `login.html` | F-002, F-010 |
| `register.html` | F-002, F-010 |
| `index.html` | F-006, F-010 |
| `activity-create.html` | F-005, F-010 |
| `activity-detail.html` | F-007, F-008, F-010, F-012, F-020 |
| `activity-join.html` | F-007, F-010 |
| `my-activities.html` | F-015 |
| `voting.html` | F-013, F-012 (alternativa manual del organizador, FED-035) |
| `notifications.html` | F-014 |
| `admin-stats.html` | F-017 |
| `admin-users.html` | F-019 |

## Pendientes UI (wireframe — no cerrados en mock)

Mantener como **Pendiente UI** en la feature afectada hasta actualizar el HTML:

| Feature | Gap |
|---------|-----|
| F-012 | UI organizador: agregar alternativa manual |
| F-014 | Badge unread en navbar |
| F-017 | Métricas clima y notificaciones en admin |
| F-006 / F-010 | Estados empty/loading/error pulidos en explorar (React: básico; paginación ya en wireframe FED-029) |
| F-008 / F-010 | Badges veredicto clima + estado UNAVAILABLE |
| F-010 | Wireframe HTML: campos plazos/quórum + cancelar (React: ya implementado) |
| F-013 | Opción “mantener fecha original” en `voting.html` |
| F-029 | No hay wireframe del toggle de proveedor (`/settings` es provisorio) |
| F-032 | Bloque de estado de proveedores sobre `/admin`, sin mock |

## Pendientes arquitectura (no decidir en features)

Registrar en cada feature afectada; resolver vía `architecture-designer`:

- §10 Reprogramación: cantidad / granularidad / duración de slots automáticos
- §10 Monitoreo: política si clima falla cerca del horario tras failover
- Entrega 4 (no decidir en las features; cerrar con `architecture-designer`):
  - ~~Topología si el binario escucha solo en loopback (F-028)~~ — resuelto en ADR-050 (réplicas + `legacy-lb`)
  - De quién es la preferencia que usa el monitor cuando organizador y participantes difieren (F-030)
  - La serie de F-032 quedó cerrada en la feature: un punto por transición del breaker, colección `httpClientStatusPoints`, ventana default de 24 h.
- Entrega 5 (decisiones del grupo, ADR en estado `propuesta`):
  - Mecanismo de instrumentación del backend: Java agent, starter de Spring Boot 4 u OpenTelemetry Spring Boot starter (ADR-052). Bloquea F-035 y F-036.
  - Armado del Compose y comando único: override + profile para el legacy, todo en `compose.local.yml` o compose aparte (ADR-053). Bloquea F-034.
  - Nombres de servicios, spans, métricas y atributos (ADR-056). Bloquea F-038.

## Convención de nombres

- Archivo: `docs/features/e{N}-{nombre-kebab}.md`
- ID interno: `F-{NNN}` secuencial

Ver plantilla completa en `.claude/skills/features-writer/SKILL.md` (incluye Contratos API y Given / When / Then).
