---
name: features-implementer
description: >-
  Implementa features de PlanCast definidas en docs/features/ (código Java/Spring,
  React, contratos API). Actualiza el estado en el .md de la feature. Pregunta
  si algo no está claro. Usar cuando se pida implementar, codear, desarrollar
  F-00N, e1-*, e2-*, o “siguiente feature”.
paths:
  - docs/features/**
  - src/**
  - backend/**
  - frontend/**
  - app/**
disable-model-invocation: true
---

# Features Implementer

Skill responsable de **implementar** features de **PlanCast** (TP TACS 2026-C2) según `docs/features/`. No redefine features (eso es `features-writer`). No redefine arquitectura (eso es `architecture-designer`).

## Archivos

| Archivo | Uso |
|---------|-----|
| `docs/features/README.md` | Orden de implementación, índice, estados |
| `docs/features/e{N}-*.md` | Alcance, CA, contratos API, GWT, pendientes |
| Código del repo | Backend Java 21 / Spring Boot; frontend React cuando aplique |

## Antes de tocar código

1. Leer `docs/features/README.md` — **Orden de implementación**.
2. Identificar la feature (ID `F-00N` o archivo). Si el usuario no indica cuál: proponer la **siguiente** en el orden cuyo estado no sea `hecha`; no implementar varias a la vez salvo pedido explícito.
3. Leer **completa** la feature (alcance, no incluye, CA, contratos, GWT, pendientes).
4. Leer dependencias listadas (`Features: F-00X`). Si una dependencia no está `hecha`, **preguntar** si continuar o parar.
5. Si hay **Pendientes arquitectura (§10)** o **Pendiente UI** que bloquean el comportamiento: **preguntar**. No inventar reglas de negocio ni pantallas.

### Preguntar (obligatorio)

Parar y preguntar al usuario, en español, si:

- El contrato API, JWT o un código de error no alcanza para implementar.
- Hay conflicto entre feature, ADR y código existente.
- Un CA es ambiguo o depende de §10 (quórum, TTL, confirmación, etc.).
- Falta un archivo de proyecto (Maven vs Gradle, paquetes) y no está en F-001.
- El alcance UI no coincide con el wireframe o hay “Pendiente UI” que el usuario espera cerrado.
- No está claro si marcar `hecha` (tests fallando, CA parcial).

No rellenar huecos con “lo típico”. Una pregunta concreta > una suposición.

## Implementar

- Respetar **Incluye / No incluye**. No refactorizar ni “mejorar” fuera de la feature.
- Contratos API: path, JWT, request y response **tal cual** la sección Contratos API. camelCase en JSON y persistencia (ADR-021). Errores `{ code, message }`. No exponer `id` interno.
- Capas ADR-001: dominio sin Spring Web / driver Mongo / HTTP de clima. Objetos por capa ADR-029 (DTO → Command → agregado; mapper persistencia obligatorio).
- Persistencia: puertos; `plancast.persistence` = `memory` \| `mongodb` (F-003 / F-011).
- Clima: puerto `WeatherProvider`; failover de 3 adapters (F-008).
- Auth: username + password, hash, JWT claims; sin recovery/update user.
- UI: wireframes `docs/frontend/design/` + FEDs; no HU/endpoints en copy visible.
- Tests: **un escenario por bloque Given / When / Then** de la feature (más CA que no tengan GWT). No exigir cobertura de todo el sistema.

Estado al **empezar** a codear: en el `.md` de la feature y en la tabla del README, poner **`en progreso`**.

## Cerrar la feature

Cuando los CA de **esta** feature estén cumplidos (los que no estén marcados como pendiente de arquitectura/UI):

1. Tildar `- [x]` solo los CA realmente verificados.
2. Dejar sin tildar CA bloqueados por pendientes documentados.
3. **Estado** del encabezado:
   - `hecha` — CA implementables cumplidos; lo pendiente está explícito y no bloquea el alcance de esta entrega.
   - `en progreso` — quedó a medias o hay preguntas abiertas.
   - No volver a `lista` si ya hay código.
4. Actualizar **Estado** en `docs/features/README.md` (columna del índice).
5. No marcar `hecha` si el proyecto no arranca o los tests de la feature fallan.

No commitear a menos que el usuario lo pida.

## Qué no hacer

- No reescribir el cuerpo de la feature (salvo estado, checkboxes, y una línea en notas si hace falta registrar un hallazgo de implementación).
- No crear features nuevas (usar `features-writer`).
- No cambiar ADRs / DER.
- No implementar la siguiente feature “de yapa”.
- No exponer Swagger en prod (F-004).
- No acoplar casos de uso a Mongo ni a un proveedor de clima concreto.

## Orden E1→E3 (recordatorio)

Ver tabla en `docs/features/README.md`. Resumen: F-001 → F-003 → F-002 → F-004 → F-005 → F-006 → F-007 → F-008 → F-009 → F-010 → F-015 → F-011 → F-014 → F-012 → F-013 → F-016 → F-017 → F-018.
