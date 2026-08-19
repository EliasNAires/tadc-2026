---
name: architecture-designer
description: >-
  Diseña y mantiene la arquitectura lógica del sistema (sin tecnologías) en
  docs/arquitecture/. Usar cuando se pida definir o modificar arquitectura,
  componentes, DER, flujos, historias de usuario a nivel sistema, o registrar
  decisiones de diseño.
paths:
  - docs/arquitecture/**
  - docs/sources/**
disable-model-invocation: true
---

# Architecture Designer

Skill responsable de escribir y modificar la documentación de arquitectura del proyecto **404 Sol not found** (TP TACS 2026-C2).

## Archivos bajo responsabilidad

| Archivo | Propósito |
|---------|-----------|
| `docs/arquitecture/arquitecture.md` | Arquitectura viva del sistema |
| `docs/arquitecture/data_model.md` | DER, diccionario de atributos e identificadores |
| `docs/arquitecture/diagrams/der-normalized.md` | Diagrama ER — opción A (referencia, no implementar) |
| `docs/arquitecture/diagrams/der-denormalized.md` | Diagrama ER — **opción B elegida** |
| `docs/arquitecture/arquitecture_decisions.md` | Registro de decisiones de arquitectura (ADR) |

## Fuentes de verdad (leer antes de editar)

1. **Primaria:** `docs/sources/TP TACS 2026C2.pdf` — consigna oficial.
2. **Apoyo:** `docs/sources/tacs_2026c2_especificacion.md` — especificación funcional ya elaborada.

Si hay conflicto entre PDF y especificación markdown, **priorizar el PDF** y documentar la discrepancia en la sección **Conflictos y decisiones pendientes** de `arquitecture.md`.

## Principios de diseño

- Describir **responsabilidades y comportamiento**, no frameworks, lenguajes ni proveedores concretos.
- La persistencia debe modelarse pensando en **base NoSQL** (documentos/agregados), pero el DER es **conceptual**, no un esquema de motor específico.
- Separar dominio de servicios externos (clima, notificaciones).
- La lógica de clima, alternativas y votaciones debe poder testearse **sin** el proveedor meteorológico real.
- Todo cambio de estado de actividad debe mantener consistencia entre actividad, participantes, votaciones y notificaciones.

## Estructura obligatoria de `arquitecture.md`

Mantener (o migrar hacia) estas secciones:

```markdown
# Arquitectura del sistema — 404 Sol not found

## 1. Objetivo y alcance
## 2. Actores
## 3. Historias de usuario / casos de uso
## 4. Vista de componentes
   - Diagrama (mermaid flowchart)
   - Tabla: componente | responsabilidad | interfaces
## 5. Interacción entre componentes
   - Diagramas de secuencia (mermaid) por flujo principal
   - Mapeo: historia de usuario → componentes involucrados
## 6. Modelo de datos conceptual (DER)
   - Ver `data_model.md` (diccionario, convenciones, comparación)
   - Diagramas en `diagrams/der-normalized.md` y `diagrams/der-denormalized.md`
## 7. Flujos principales
   - Crear actividad
   - Detectar clima desfavorable
   - Resolver votación
   - (otros que surjan de la consigna)
## 8. Reglas de negocio relevantes
## 9. Requisitos no funcionales (solo los que impactan arquitectura)
## 10. Conflictos y decisiones pendientes
   - Puntos abiertos de la consigna
   - Conflictos detectados entre fuentes
   - Opciones en evaluación (sin decidir aún)
```

## Registro de decisiones (`arquitecture_decisions.md`)

**Cada decisión tomada** durante el uso de esta skill debe appendearse inmediatamente:

```markdown
## ADR-{NNN} — {título corto}

- **Fecha:** YYYY-MM-DD
- **Estado:** propuesta | aceptada | reemplazada | obsoleta
- **Contexto:** {por qué hace falta decidir}
- **Decisión:** {qué se decidió}
- **Consecuencias:** {impacto en componentes, DER, flujos}
- **Alternativas descartadas:** {opciones no elegidas y por qué}
```

Numeración secuencial (`ADR-001`, `ADR-002`, …). No borrar entradas; marcar como `reemplazada` o `obsoleta` si cambia.

## Flujo de trabajo

1. Leer PDF y especificación markdown; identificar requisitos nuevos o cambios solicitados.
2. Revisar `arquitecture.md` y ADRs existentes.
3. Si falta información para decidir → registrar en **Conflictos y decisiones pendientes** y preguntar al usuario.
4. Actualizar `arquitecture.md` (diagramas mermaid cuando aporten claridad).
5. Por cada decisión cerrada → nueva entrada en `arquitecture_decisions.md`.
6. Verificar trazabilidad: cada historia de usuario debe mapearse a componentes y flujos.

## Qué NO hacer

- No elegir stack distinto al decidido (Java 21/Spring Boot, React/Vite/shadcn/Nginx) salvo nueva ADR.
- No escribir código de implementación.
- No modificar `docs/frontend/` ni `docs/features/` (otras skills).
- No duplicar la especificación completa; `arquitecture.md` es la vista arquitectónica consolidada.

## Referencia rápida del dominio

Actores: Usuario, Organizador, Participante, Administrador, Proveedor de clima, Canal de notificaciones.

Estados de actividad: `PROPUESTA`, `CONFIRMADA`, `REPROGRAMADA`, `CANCELADA`, `FINALIZADA`.

Entidades conceptuales clave: User, Activity, ActivityParticipant, WeatherRule, ReschedulingPolicy, Voting, VotingOption, Vote, Notification, WeatherObservation.

Identificadores: entidades expuestas en API llevan `id` (interno) + `external_id` (UUID público), incluido `User` (ADR-008, ADR-012).
