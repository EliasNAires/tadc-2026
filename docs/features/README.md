# Features — PlanCast

Índice de features técnicas implementables. Mantenido por la skill `features-writer`.

## Stack decidido

| Capa | Tecnología |
|------|------------|
| Backend | Java 21 (LTS) + Spring Boot 4.1 (servicio único) — ADR-018 |
| Build | Maven — wrapper `mvnw` versionado (ADR-018) |
| Workers | Spring `@Scheduled` (Monitor, Notificador, cierre votaciones) |
| Frontend | React + Vite + shadcn/ui |
| Servidor | Nginx |
| Persistencia E1 | En memoria |
| Persistencia E2+ | **MongoDB** — DER desnormalizado ([der-denormalized.md](../arquitecture/diagrams/der-denormalized.md), ADR-017) |

## Modelo de datos (colecciones)

| Colección | Contenido embebido |
|-----------|-------------------|
| `users` | Perfil: `username`, `password_hash`, `phone`, `email`, `external_id`, `admin` (boolean) |
| `activities` | Reglas climáticas, política reprogramación, `participants[]` |
| `votings` | `options[]` |
| `votes` | — |
| `notifications` | — |
| `weather_observations` | — |

## Identidad

- Sesión **JWT** (`Authorization: Bearer`); claims: `sub`, `username`, `phone`, `email`, `admin` (boolean).
- Emisión: `POST /auth/login` (`username` + `password`) o `POST /auth/register` (perfil + `password`; siempre `admin: false`).
- Contraseña: longitud &gt; 2; persistida como `password_hash`. Sin cambio/recuperación ni update de usuario en estas entregas.
- Recursos en API por `external_id` (UUID).
- Invitación: link `/activities/{external_id}/join`.

## Índice de features

| ID | Archivo | Entrega | Estado | Casos de uso / foco |
|----|---------|---------|--------|---------------------|
| F-001 | [e1-bootstrap-spring-boot.md](e1-bootstrap-spring-boot.md) | 1 | lista | Capas, contenedor, health |
| F-002 | [e1-auth-session-jwt.md](e1-auth-session-jwt.md) | 1 | lista | Login, registro, JWT (`admin`) |
| F-003 | [e1-repositorios-memoria.md](e1-repositorios-memoria.md) | 1 | lista | Puertos + adaptador memoria |
| F-004 | [e1-openapi-contratos.md](e1-openapi-contratos.md) | 1 | lista | OpenAPI E1 |
| F-005 | [e1-crear-actividad.md](e1-crear-actividad.md) | 1 | lista | HU-01–04 |
| F-006 | [e1-buscar-actividades.md](e1-buscar-actividades.md) | 1 | lista | HU-05 |
| F-007 | [e1-participantes-actividad.md](e1-participantes-actividad.md) | 1 | lista | HU-06 |
| F-008 | [e1-consultar-pronostico.md](e1-consultar-pronostico.md) | 1 | lista | HU-07 |
| F-009 | [e2-spa-react-nginx.md](e2-spa-react-nginx.md) | 2 | lista | React + Vite + shadcn + Nginx |
| F-010 | [e2-ui-actividades-core.md](e2-ui-actividades-core.md) | 2 | lista | HU-01–07 UI |
| F-011 | [e2-adaptador-nosql.md](e2-adaptador-nosql.md) | 2 | lista | Persistencia MongoDB |
| F-012 | [e2-monitor-clima-votacion.md](e2-monitor-clima-votacion.md) | 2 | lista | HU-08–09, `@Scheduled` Monitor |
| F-013 | [e2-votaciones.md](e2-votaciones.md) | 2 | lista | HU-10–11 |
| F-014 | [e2-notificaciones.md](e2-notificaciones.md) | 2 | lista | HU-13 (+ entrega HU-08) |
| F-015 | [e2-mis-actividades.md](e2-mis-actividades.md) | 2 | lista | HU-12 |
| F-016 | [e3-despliegue-nube.md](e3-despliegue-nube.md) | 3 | lista | Cloud + compose local |
| F-017 | [e3-estadisticas-admin.md](e3-estadisticas-admin.md) | 3 | lista | HU-14 |
| F-018 | [e3-telegram-opcional.md](e3-telegram-opcional.md) | 3 | borrador | ADR-006 promoción |

## Orden sugerido de implementación

```mermaid
flowchart LR
  subgraph E1["Entrega 1 — API"]
    F001[F-001 Bootstrap]
    F003[F-003 Repos memoria]
    F002[F-002 Auth JWT]
    F005[F-005 Crear actividad]
    F006[F-006 Buscar]
    F007[F-007 Participantes]
    F008[F-008 Pronóstico]
    F004[F-004 OpenAPI]
    F001 --> F003 --> F002
    F002 --> F005 --> F006
    F005 --> F007
    F005 --> F008
    F008 --> F004
  end

  subgraph E2["Entrega 2 — UI + MongoDB + Workers"]
    F009[F-009 SPA]
    F010[F-010 UI core]
    F011[F-011 MongoDB]
    F012[F-012 Monitor]
    F013[F-013 Votaciones]
    F014[F-014 Notificaciones]
    F015[F-015 Mis actividades]
    F009 --> F010
    F011 --> F012 --> F013 --> F014
    F007 --> F015
  end

  subgraph E3["Entrega 3 — Nube"]
    F016[F-016 Deploy]
    F017[F-017 Admin]
    F018[F-018 Telegram]
    F016 --> F017
    F014 --> F018
  end

  E1 --> E2 --> E3
```

## Trazabilidad UI

Wireframes HTML en [`../frontend/design/`](../frontend/design/) — migrados a React en F-009/F-010/F-015:

| Wireframe | Feature(s) |
|-----------|------------|
| `login.html` | F-002, F-010 |
| `register.html` | F-002, F-010 |
| `index.html` | F-006, F-010 |
| `activity-create.html` | F-005, F-010 |
| `activity-detail.html` | F-007, F-008, F-010, F-012 |
| `activity-join.html` | F-007, F-010 |
| `my-activities.html` | F-015 |
| `voting.html` | F-013 |
| `notifications.html` | F-014 |
| `admin-stats.html` | F-017 |

## Pendientes UI (wireframe — no cerrados en mock)

Mantener como **Pendiente UI** en la feature afectada hasta actualizar el HTML:

| Feature | Gap |
|---------|-----|
| F-012 | UI organizador: agregar alternativa manual |
| F-014 | Badge unread en navbar |
| F-017 | Métricas clima y notificaciones en admin |
| F-006 / F-010 | Paginación y estados empty/loading/error en explorar |
| F-008 / F-010 | Badges veredicto clima + estado UNAVAILABLE |

## Pendientes arquitectura (no decidir en features)

Registrar en cada feature afectada; resolver vía `architecture-designer`:

- §10 Votaciones: quórum, duración, desempate, cambio de voto
- §10 Actividades: PROPUESTA → CONFIRMADA, plazos join/leave
- §10 Monitoreo: frecuencia, fallo proveedor
- §10 Caché clima: proveedor, grilla, TTL
- Conflicto PDF: opción "mantener" en votación

## Convención de nombres

- Archivo: `docs/features/e{N}-{nombre-kebab}.md`
- ID interno: `F-{NNN}` secuencial

Ver plantilla completa en `.claude/skills/features-writer/SKILL.md`.
