# PlanCast — Backend

Repositorio del **backend** de **PlanCast** (TP TACS 2026-C2, consigna *404 Sol not found*): API y lógica de dominio para organizar actividades colaborativas con evaluación climática, reprogramación y votaciones.

El código de aplicación irá acá (entregas: esqueleto + API en memoria → **MongoDB** → despliegue en nube). La planificación vive en `docs/` y se mantiene con skills en `.claude/skills/`. La implementación de cada feature la hace `/features-implementer`.

## Stack previsto

| Capa | Tecnología |
|------|------------|
| Backend | Java 21 (LTS) + Spring Boot 4.1.1 |
| Build | Maven exclusivamente, mediante el wrapper versionado (`mvnw` / `mvnw.cmd`) |
| Workers | Spring `@Scheduled` |
| Persistencia E1 | En memoria (`plancast.persistence=memory`) |
| Persistencia E2+ | MongoDB (`plancast.persistence=mongodb`) |
| Frontend (E2) | React + Vite + shadcn; Nginx reverse proxy `/api` |
| Clima | Puerto `WeatherProvider` + 3 adapters con failover (F-008) |
| API docs (dev) | springdoc — `/man/swagger` |
| Rutas HTTP | Endpoints funcionales bajo `/api/**`; excepciones técnicas `/actuator/**` y `/man/**` |

Backlog y **orden de implementación**: [`docs/features/README.md`](docs/features/README.md).

### Comandos oficiales de backend

El backend se construye únicamente con Maven Wrapper desde `spring-boot-app/`. No se usa Gradle ni el Maven instalado globalmente.

```powershell
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

En Linux/macOS, usar `./mvnw` en lugar de `.\mvnw.cmd`.

## Estado actual

Documentación de diseño y esqueleto inicial de Spring Boot versionados. La aplicación se implementa feature por feature siguiendo los estados SDD y el orden del backlog.

---

## Wiki — Cómo planificamos el proyecto

Flujo: **consigna → arquitectura → UI → features → implementación**.

### Documentos

| Ruta | Para qué sirve |
|------|----------------|
| [`docs/sources/TP TACS 2026C2.pdf`](docs/sources/TP%20TACS%202026C2.pdf) | Consigna oficial (fuente primaria) |
| [`docs/sources/tacs_2026c2_especificacion.md`](docs/sources/tacs_2026c2_especificacion.md) | Especificación funcional de apoyo |
| [`docs/arquitecture/arquitecture.md`](docs/arquitecture/arquitecture.md) | Arquitectura viva: actores, casos de uso, componentes, flujos |
| [`docs/arquitecture/arquitecture_decisions.md`](docs/arquitecture/arquitecture_decisions.md) | ADRs (decisiones cerradas y su contexto) |
| [`docs/arquitecture/data_model.md`](docs/arquitecture/data_model.md) | Modelo de datos e identificadores |
| [`docs/arquitecture/error_catalog.md`](docs/arquitecture/error_catalog.md) | Catálogo normativo de errores HTTP y códigos de API |
| [`docs/arquitecture/diagrams/backend-class-diagram.md`](docs/arquitecture/diagrams/backend-class-diagram.md) | Diagrama de clases lógico del backend |
| [`docs/arquitecture/diagrams/`](docs/arquitecture/diagrams/) | DER normalizado (referencia) y **desnormalizado** (elegido) |
| [`docs/frontend/`](docs/frontend/) | **Documentación canónica de UI** (brandbook, wireframes HTML, FEDs); no duplicar en `tadc-2026-frontend` |
| [`docs/frontend/brandbook.md`](docs/frontend/brandbook.md) | Identidad visual PlanCast |
| [`docs/frontend/design/`](docs/frontend/design/) | Propuesta HTML navegable de pantallas |
| [`docs/frontend/frontend-decisions.md`](docs/frontend/frontend-decisions.md) | Decisiones de UI (FED) |
| [`docs/features/`](docs/features/) | Features técnicas por entrega + orden de armado |
| [`docs/postman/`](docs/postman/) | Colecciones Postman organizadas por feature para testear la API |

Ante conflicto entre PDF y especificación markdown, **priorizamos el PDF** y dejamos el punto abierto en la arquitectura hasta acordarlo.

### Skills

Las skills están en [`.claude/skills/`](.claude/skills/) (Cursor y Claude Code). Invocar con `/nombre-skill`.

| Skill | Rol |
|-------|-----|
| `/architecture-designer` | Arquitectura, DER y ADRs a partir de la consigna |
| `/frontend-designer` | Brandbook, HTML de pantallas y FEDs |
| `/features-writer` | Features técnicas (alcance, contratos API, CA) |
| `/features-implementer` | Implementa una feature, pregunta si hay duda, actualiza estado (`lista` → `en progreso` → `hecha`) |

Orden habitual:

1. **Architecture designer** — qué hace el sistema y cómo se estructura.
2. **Frontend designer** — pantallas alineadas a los casos de uso.
3. **Features writer** — backlog (Spring Boot, JWT, workers, Mongo, etc.).
4. **Features implementer** — código según el orden de `docs/features/README.md`. Si un CA o §10 no está cerrado, **pregunta**; no inventa reglas.

Cada cambio relevante queda en ADRs / FEDs / archivos de feature, no solo en el chat.

### Cómo contribuir

1. Leer la consigna y la arquitectura vigente.
2. Diseño de sistema → `/architecture-designer` y ADR si corresponde.
3. UI → `/frontend-designer` y FED.
4. Backlog → `/features-writer`.
5. Código → `/features-implementer` (una feature por vez).

### Uso de IA (consigna)

Herramientas: **Cursor** (agente + skills en `.claude/skills/`). Sirven para arquitectura, UI, features e implementación. Todo lo entregado es responsabilidad del grupo; cada integrante debe poder explicar el diseño y el código.
