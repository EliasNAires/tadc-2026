---
name: features-writer
description: >-
  [INACTIVA] Describirá features técnicas a partir de arquitectura y frontend.
  No usar hasta que el stack tecnológico esté definido.
disable-model-invocation: true
---

# Features Writer

> **Estado: INACTIVA** — Esta skill existe como placeholder. **No ejecutar** hasta nueva indicación del equipo.

## Motivo de inactividad

Las features deben salir con **tecnologías ya definidas** (lenguaje, framework, base NoSQL concreta, despliegue). Hoy la arquitectura es agnóstica y el frontend es propuesta HTML estática. Escribir features ahora generaría especificaciones prematuras o contradictorias.

## Comportamiento esperado si se invoca

1. Informar al usuario que la skill **no está activa**.
2. Explicar qué falta para activarla (definición de stack).
3. Sugerir usar `/architecture-designer` y `/frontend-designer` mientras tanto.
4. **No** crear ni modificar archivos en `docs/features/`.

## Cuando se active (futuro)

Responsabilidades previstas:

| Archivo / carpeta | Propósito |
|-------------------|-----------|
| `docs/features/` | Features implementables, ordenadas por entrega o épica |

### Entradas

- `docs/arquitecture/arquitecture.md`
- `docs/arquitecture/arquitecture_decisions.md`
- `docs/frontend/design/`
- `docs/frontend/frontend-decisions.md`
- Documento de **stack tecnológico** (a crear cuando el equipo lo defina)

### Salida esperada por feature

```markdown
## Feature: {nombre}

- **Entrega:** 1 | 2 | 3
- **Tecnologías:** {stack acordado}
- **Descripción:** {qué construir}
- **Criterios de aceptación:** {lista verificable}
- **Dependencias:** {features o ADRs previos}
- **Trazabilidad:** {casos de uso + pantallas HTML}
- **Notas técnicas:** {APIs, modelos, migraciones}
```

### Condición de activación

Actualizar el frontmatter de esta skill eliminando `[INACTIVA]` de la description y agregando un ADR o documento `docs/features/STACK.md` con el stack acordado.
