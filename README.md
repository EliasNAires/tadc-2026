# PlanCast — Backend

Repositorio del **backend** de **PlanCast** (TP TACS 2026-C2, consigna *404 Sol not found*): API y lógica de dominio para organizar actividades colaborativas con evaluación climática, reprogramación y votaciones.

El código de aplicación irá acá (entregas: esqueleto + API en memoria → **MongoDB** → despliegue en nube). La planificación del sistema vive en `docs/` y se mantiene con skills de agente en `.claude/skills/`.

## Stack previsto

| Capa | Tecnología |
|------|------------|
| Backend | Java 21 (LTS) + Spring Boot 4.1 |
| Build | Maven (con wrapper `mvnw`) |
| Workers | Spring `@Scheduled` |
| Persistencia E1 | En memoria |
| Persistencia E2+ | MongoDB (DER desnormalizado) |

Detalle del backlog y stack: [`docs/features/README.md`](docs/features/README.md).

## Estado actual

Este repo concentra documentación de diseño y planificación. La implementación del servicio Spring Boot se irá agregando según las features de `docs/features/`.

---

## Wiki — Cómo planificamos el proyecto

Usamos documentos versionados y skills de IA (Cursor / Claude Code) para diseñar antes de codificar. El flujo es: **consigna → arquitectura → UI → features → implementación**.

### Documentos

| Ruta | Para qué sirve |
|------|----------------|
| [`docs/sources/TP TACS 2026C2.pdf`](docs/sources/TP%20TACS%202026C2.pdf) | Consigna oficial (fuente primaria) |
| [`docs/sources/tacs_2026c2_especificacion.md`](docs/sources/tacs_2026c2_especificacion.md) | Especificación funcional de apoyo |
| [`docs/arquitecture/arquitecture.md`](docs/arquitecture/arquitecture.md) | Arquitectura viva: actores, casos de uso, componentes, flujos |
| [`docs/arquitecture/arquitecture_decisions.md`](docs/arquitecture/arquitecture_decisions.md) | ADRs (decisiones cerradas y su contexto) |
| [`docs/arquitecture/data_model.md`](docs/arquitecture/data_model.md) | Modelo de datos e identificadores |
| [`docs/arquitecture/diagrams/backend-class-diagram.md`](docs/arquitecture/diagrams/backend-class-diagram.md) | Diagrama de clases lógico del backend |
| [`docs/arquitecture/diagrams/`](docs/arquitecture/diagrams/) | DER normalizado (referencia) y **desnormalizado** (elegido) |
| [`docs/frontend/brandbook.md`](docs/frontend/brandbook.md) | Identidad visual PlanCast |
| [`docs/frontend/design/`](docs/frontend/design/) | Propuesta HTML navegable de pantallas |
| [`docs/frontend/frontend-decisions.md`](docs/frontend/frontend-decisions.md) | Decisiones de UI (FED) |
| [`docs/features/`](docs/features/) | Features técnicas implementables por entrega |

Ante conflicto entre PDF y especificación markdown, **priorizamos el PDF** y dejamos el punto abierto en la arquitectura hasta acordarlo.

### Skills

Las skills están en [`.claude/skills/`](.claude/skills/) (compatibles con Cursor y Claude Code). Se invocan con `/nombre-skill` en el chat del agente.

| Skill | Rol |
|-------|-----|
| `/architecture-designer` | Escribe y actualiza arquitectura, DER y ADRs a partir de la consigna |
| `/frontend-designer` | Brandbook + propuesta HTML y decisiones de UI (PlanCast) |
| `/features-writer` | Descompone arquitectura + frontend en features con stack definido |

Orden habitual:

1. **Architecture designer** — qué hace el sistema y cómo se estructura (sin acoplar detalles de implementación innecesarios en la vista lógica).
2. **Frontend designer** — pantallas alineadas a los casos de uso de la arquitectura.
3. **Features writer** — backlog técnico (Spring Boot, JWT, workers, NoSQL, etc.) listo para implementar en este backend.

Cada cambio relevante queda en ADRs / FEDs / archivos de feature, no solo en el chat.

### Cómo contribuir a la planificación

1. Leer la consigna y la arquitectura vigente.
2. Si cambia diseño de sistema → `/architecture-designer` y, si corresponde, un ADR nuevo.
3. Si cambia UI → `/frontend-designer` y una entrada FED.
4. Si el cambio ya tiene stack claro → `/features-writer` para actualizar o crear features.
5. Implementar en código siguiendo el orden del índice en `docs/features/README.md`.
