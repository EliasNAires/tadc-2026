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
| F-034 | [e5-entorno-observabilidad.md](e5-entorno-observabilidad.md) | 5 | Done | Compose local: OTel Collector, Prometheus, Grafana y Jaeger; pipeline OTLP y smoke test |
| F-035 | [e5-trazas-busqueda-backend.md](e5-trazas-busqueda-backend.md) | 5 | In Progress | HTTP servidor, span manual `activities.search` y accesos Mongo en la misma traza |
| F-036 | [e5-trazas-busqueda-frontend.md](e5-trazas-busqueda-frontend.md) | 5 | In Progress | Explorar → HTTP → backend → Mongo; propagación W3C, caché, retry y error |
| F-037 | [e5-metricas-busqueda.md](e5-metricas-busqueda.md) | 5 | In Progress | Cuatro instrumentos OTel: solicitudes, duración HTTP, éxitos de negocio y duración Mongo |
| F-038 | [e5-dashboard-busqueda.md](e5-dashboard-busqueda.md) | 5 | In Progress | Grafana provisionado con RPS, errores, p95 HTTP, éxitos/s y p95 Mongo |
| F-039 | [e5-carga-analisis-busqueda.md](e5-carga-analisis-busqueda.md) | 5 | In Progress | Dos cargas locales comparables, demo web/error, evidencias, análisis y README de entrega |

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

### Entrega 5 — Observabilidad de la búsqueda

Fuente: [`TP TACS 2026C2 - TP5 Observability.pdf`](../sources/TP%20TACS%202026C2%20-%20TP5%20Observability.pdf), pp. 3–7. Alcance obligatorio: búsqueda de actividades disponibles (HU-05), desde Explorar hasta Mongo y vuelta al navegador. La entrega es local; no requiere instrumentar todos los casos de uso ni desplegar herramientas en la nube.

F-034 ya tiene el entorno local y la prueba inicial de señales. ADR-057 define la instrumentación, el transporte y el catálogo de señales. ADR-058 define los controles de fallo y demora para la demo local.

| # | ID | Por qué va acá |
|---|-----|----------------|
| 34 | **F-034** Entorno observable | Preparar Compose y verificar una traza y una métrica automáticas del agente. |
| 35 | **F-035** Trazas backend | Verificar HTTP, negocio y Mongo con una búsqueda, antes de agregar contexto web. |
| 36 | **F-036** Trazas frontend | Cerrar el recorrido completo con un usuario; distinguir caché y reintentos de TanStack Query. |
| 37 | **F-037** Métricas | Implementar los cuatro instrumentos del catálogo, validar unidades/nombres en Prometheus. |
| 38 | **F-038** Dashboard | Provisionar cinco paneles usando las series comprobadas, con p95 desde histogramas. |
| 39 | **F-039** Carga y análisis | Ejecutar dos cargas comparables, seleccionar trazas, documentar evidencia, limitaciones y mejora. |

#### Cobertura de la consigna TP5

- **US-1 / trazas:** F-035 + F-036; demostración exitosa y fallida en F-039. Debe existir una sola traza coherente web/HTTP/backend/negocio/Mongo.
- **US-2 / métricas y dashboard:** F-037 + F-038; contador manual de negocio mediante API OTel y cuatro métricas backend. La pantalla `/admin` y los contadores de clima no sustituyen este alcance.
- **US-3 / carga y análisis:** F-039; referencia y mayor concurrencia locales, mismos datos/configuración, ventanas anotadas y conclusiones sostenidas por métricas y trazas.
- **Infraestructura reproducible:** F-034; señales por OTLP al Collector, trazas a Jaeger, métricas expuestas para Prometheus y Grafana como cliente de Prometheus; configs y dashboard versionados, un comando de inicio.
- **Privacidad y cardinalidad:** F-035–F-037; sin contraseñas, JWT, datos personales, filtros libres o identificadores en labels. Revisar también la captura automática.
- **Entrega y uso de IA:** F-039; README/Wiki con comando, accesos, recorrido, métricas/atributos, reproducción, capturas, trazas y análisis; actualizar `docs/uso-de-ia.md`. Tag requerido `Entrega_05` antes de las 19 h del día pactado (fecha no indicada en el PDF).

#### Hallazgos del estado actual

- `AccessLogFilter` genera UUID en MDC y `X-Trace-Id` (F-025); no implementa propagación W3C ni tracing distribuido. ADR-057 conserva su contrato y usa contexto OTel separado.
- `ActivityService.search` llama a `findByCriteria`; Mongo trae todas las coincidencias ordenadas y `PageResponse.of` pagina en memoria. Es una hipótesis para analizar rendimiento, no un diagnóstico ya demostrado ni una optimización incluida.
- El frontend inspeccionado usa TanStack Query con caché/retry aunque F-027 figure Ready aquí. F-036 debe verificar la versión real y conciliar el estado antes de implementar; esta definición no certifica F-027 como Done.
- `deploy/k6/health.js` y F-033 no cubren el recorrido de búsqueda del TP5; F-039 lo adapta sin depender del legacy.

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
  E1 --> E2 --> E3 --> E4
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

## Convención de nombres

- Archivo: `docs/features/e{N}-{nombre-kebab}.md`
- ID interno: `F-{NNN}` secuencial

Ver plantilla completa en `.claude/skills/features-writer/SKILL.md` (incluye Contratos API y Given / When / Then).
