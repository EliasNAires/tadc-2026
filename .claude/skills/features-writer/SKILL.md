---
name: features-writer
description: >-
  Escribe features técnicas implementables en docs/features/ a partir de
  arquitectura, ADRs, modelo desnormalizado y frontend. Usar cuando se pida
  definir features, backlog, historias técnicas o descomponer entregas.
paths:
  - docs/features/**
  - docs/arquitecture/**
  - docs/frontend/**
disable-model-invocation: true
---

# Features Writer

Skill responsable de describir **features técnicas implementables** del proyecto **PlanCast** (TP TACS 2026-C2).

## Archivos bajo responsabilidad

| Archivo / carpeta | Propósito |
|-------------------|-----------|
| `docs/features/README.md` | Índice, stack, convenciones y backlog de alto nivel |
| `docs/features/*.md` | Una feature por archivo (o épica con sub-features) |

## Fuentes de verdad (leer antes de escribir)

1. `docs/arquitecture/arquitecture.md` — casos de uso, flujos, contratos API, entregas.
2. `docs/arquitecture/arquitecture_decisions.md` — ADRs cerrados.
3. `docs/arquitecture/data_model.md` — diccionario de atributos e identificadores.
4. `docs/arquitecture/diagrams/der-denormalized.md` — **DER elegido** (opción B).
5. `docs/frontend/design/` y `frontend-decisions.md` — pantallas y flujos UI.
6. `docs/sources/TP TACS 2026C2.pdf` — consigna oficial ante dudas.

Si falta información para una feature → registrar en la feature como **Pendiente** y no inventar reglas de negocio no documentadas en arquitectura §10.

---

## Decisiones cerradas que toda feature debe respetar

### Stack (ADR-010, ADR-011)

| Capa | Tecnología |
|------|------------|
| Build | **Maven** — wrapper `mvnw` versionado; comandos en features usan `./mvnw` |
| Backend | **Java 21 (LTS) + Spring Boot 4.1** — API REST, dominio, adaptadores, **Spring Security + JWT** |
| Workers | **`@Scheduled`** en el **mismo servicio** (Monitor, Notificador, cierre votaciones) |
| Frontend | **React + Vite + shadcn/ui** |
| Servidor | **Nginx** — estáticos + reverse proxy `/api` |
| Entrega 1 | Persistencia **en memoria** (puertos intercambiables) |
| Entrega 2+ | Persistencia **MongoDB** (mismo contrato de repositorios; ADR-017) |

### Modelo de datos — DER desnormalizado (ADR-013)

Usar **opción B** (`der-denormalized.md`) sobre **MongoDB** (ADR-017). Colecciones:

| Colección | Documento | Embebido |
|-----------|-----------|----------|
| `users` | User | — |
| `activities` | Activity | reglas climáticas, política reprogramación, `participants[]` |
| `votings` | Voting | `options[]` |
| `votes` | Vote | — |
| `notifications` | Notification | — |
| `weatherObservations` | WeatherObservation | — |

**Índice obligatorio:** `activities.participants.userId` (multikey) para HU-12.

**Identificadores (ADR-008, ADR-012):**

- Recursos API: `id` (interno) + `externalId` (UUID en URLs y JSON). Naming **camelCase** en API y persistencia (ADR-021).
- `User`: `username`, `passwordHash`, `phone` (E.164), `email` — `username`/`phone`/`email` UK.
- FK internas apuntan a `id`; API traduce `externalId`.
- Autenticación: **`Authorization: Bearer <JWT>`** con claims del usuario; claim **`admin`** booleano (ADR-014, ADR-015, ADR-016). JWT **sin `exp`** (ADR-022).

### Identidad y flujos clave (ADR-012, ADR-014, ADR-015, ADR-016)

- Login: `username` + `password` (hash); registro con password; `admin: false` en registro.
- Validación password: longitud **> 2**; sin recovery ni update de usuario en estas entregas.
- Campo `User.admin` (boolean); promoción solo en BD.
- Organizador = `sub` del JWT al crear actividad.
- Invitación = link con `externalId` (UUID) de la actividad.
- Voto referencia `optionExternalId` (opciones embebidas en `Voting`).

### Arquitectura lógica (ADR-001, ADR-005)

- Capas: Presentación → Aplicación → Dominio → Puertos/adaptadores.
- Dominio de clima/votaciones **testeable sin red** (puerto de clima mockeable).
- Monitor idempotente; no duplicar votaciones/notificaciones.

---

## Estructura de una feature

Un archivo por feature en `docs/features/` con nombre kebab-case:

```
docs/features/{entrega}-{nombre-corto}.md
```

Ejemplo: `docs/features/e1-crear-actividad.md`

### Plantilla obligatoria

```markdown
# Feature: {nombre legible}

- **ID:** F-{NNN}
- **Entrega:** 1 | 2 | 3
- **Estado:** borrador | lista | en progreso | hecha
- **Casos de uso:** `{CasoDeUso}` (HU-XX) — nombres de dominio; el detalle GWT va en la sección homónima
- **ADR relacionados:** ADR-00X, ...

## Descripción

{Qué construir en términos de comportamiento observable}

## Alcance

### Incluye
- ...

### No incluye
- ...

## Criterios de aceptación

- [ ] {Verificable, sin ambigüedad}
- [ ] ...

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `{METHOD} /api/...` — JWT requerido salvo rutas públicas |
| Auth | Filtro JWT; claims: `sub`, `username`, `phone`, `email`, `admin`; **sin `exp`** (ADR-022) |
| Capa | aplicación / dominio / infraestructura |
| Puertos | {interfaces a implementar o consumir} |
| Scheduler | sí/no — componente `@Scheduled` |
| Colección(es) | {activities, users, ...} — campos tocados |

## Contratos API

**Obligatorio.** Prefijo `/api` salvo health y `/man/*`. JSON **camelCase** (ADR-021). Errores `{ "code", "message" }`. No exponer `id` interno.

Si no hay HTTP propio: una línea `Sin endpoints HTTP.` (o “reutiliza contratos de F-00X”).

Por cada operación, una subsección `### {METHOD} /api/...` con tabla **JWT / Request / Response / Errores**.

## Casos de uso (Given / When / Then)

**Obligatorio.** Un bloque = un test. Given = precondiciones; When = acción; Then = resultado alineado al contrato.

Ejemplo de bloque:

- Título: `{NombrePascal}` — happy|error
- **Given** {precondición}
- **When** {acción}
- **Then** {status, body camelCase, persistencia o UI}

Cubrir happy path y errores de los CA (401, 400, 409, 403). Jobs: Given datos; When tick del scheduler; Then persistencia/notificación.

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/...` |
| Componentes | {pantallas o componentes shadcn} |
| API consumida | {endpoints} — incluir header `Authorization: Bearer` |

## Modelo de datos (desnormalizado)

{Qué documento(s) se leen/escriben; arrays embebidos afectados}

## Dependencias

- **Features:** F-00X, ...
- **Pendientes arquitectura:** {§10 si aplica}

## Notas técnicas

{Idempotencia, concurrencia, tests sugeridos, edge cases}

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-XX | {ruta o wireframe} |
```

---

## Backlog sugerido por entrega

Usar como guía al crear features; numerar `F-001`, `F-002`, … secuencialmente.

### Entrega 1 — Esqueleto backend + API

| Feature (borrador) | HU | Foco |
|--------------------|-----|------|
| Bootstrap Spring Boot + capas + contenedor + JWT | — | ADR-001, ADR-011, ADR-014 |
| Auth — login, registro + filtro JWT | — | ADR-014, ADR-015 |
| Crear actividad (agregado `activities`) | HU-01–04 | Reglas y política embebidas |
| Buscar actividades | HU-05 | Filtros |
| Sumarse / bajarse (`participants[]`) | HU-06 | Concurrencia capacidad |
| Consultar pronóstico bajo demanda | HU-07 | Puerto clima + caché (stub) |
| Repositorios en memoria | — | Puertos intercambiables |
| OpenAPI / contratos REST | — | §9 arquitecture |

### Entrega 2 — UI + MongoDB

| Feature (borrador) | HU | Foco |
|--------------------|-----|------|
| SPA React + Vite + shadcn + Nginx | — | ADR-010 |
| Pantallas actividad / búsqueda / join link | HU-01–06, 12 | frontend-designer |
| Adaptador MongoDB desnormalizado | — | ADR-013, ADR-017 |
| Monitor `@Scheduled` clima desfavorable | HU-08–09 | Idempotencia |
| Votaciones + votos | HU-10–11 | `votings` + `votes` |
| Notificaciones | HU-13 | `notifications` + Notificador |
| Mis actividades (índice participantes) | HU-12 | multikey index |

### Entrega 3 — Nube

| Feature (borrador) | HU | Foco |
|--------------------|-----|------|
| Despliegue cloud + local reproducible | — | Contenedor, env vars |
| Estadísticas admin | HU-14 | `weatherObservations` |
| Canal Telegram (Bot API) | HU-05–07, HU-12–13 | ADR-006, ADR-033 |

---

## Flujo de trabajo

1. Leer arquitectura, ADRs y DER desnormalizado.
2. Verificar si la feature toca un punto **pendiente** de `arquitecture.md` §10 → marcarlo en la feature, no decidirlo.
3. Crear o actualizar archivo en `docs/features/` **con Contratos API y GWT**.
4. Actualizar `docs/features/README.md` (tabla índice con ID, entrega, estado).
5. Si la feature cierra una decisión de §10 → pedir actualización vía `architecture-designer`, no decidir en silo.

## Qué NO hacer

- No usar el DER normalizado (opción A) salvo nueva ADR.
- No microservicios ni workers en procesos separados (ADR-011).
- No omitir **Contratos API** ni **Casos de uso (Given / When / Then)**.
- No omitir `passwordHash` / validación longitud &gt; 2 en features de auth (ADR-016).
- No inventar flujos de recovery/cambio de password ni update de usuario.
- No acoplar dominio al driver MongoDB ni al motor en reglas de negocio (solo infraestructura).
- No duplicar `arquitecture.md`; la feature es **implementación**, no rediseño.
- No modificar `docs/arquitecture/` salvo correcciones explícitas del usuario.

## Referencia rápida ADRs

| ADR | Tema |
|-----|------|
| 001 | Capas + puertos/adaptadores |
| 002 | Agregados NoSQL |
| 003 | Monitor desacoplado (lógico) |
| 004 | Votaciones independientes |
| 005 | Clima normalizado en dominio |
| 006 | UI y Telegram misma API |
| 008 | id + externalId |
| 010 | Stack Java/React/Nginx |
| 011 | Servicio único + `@Scheduled` |
| 012 | User: username, phone, email |
| 013 | DER desnormalizado (opción B) |
| 014 | JWT con claims del usuario |
| 015 | `admin` booleano; login/registro separados |
| 016 | Login username + password (hash); sin recovery/update user |
| 017 | MongoDB como base NoSQL |
| 018 | Java 21 LTS + Spring Boot 4.1 + `mvnw` |
| 019 | Votación: mantener, quórum absoluto, un voto con cambio |
| 020 | Caché clima geohash 5 / TTL 1 h; monitor 10 min |
| 021 | camelCase API + persistencia (Jackson default) |
| 022 | JWT sin expiración (`iat`, sin `exp`) |
| 023 | Prefijo `/api` en endpoints funcionales |
| 029 | DTO / Command / dominio / documento + mappers acotados |
