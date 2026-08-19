---
name: ia-audit
description: >-
  Registra cada interacción con el agente en docs/ia-audit/. Usar al finalizar
  cualquier respuesta del agente, sin excepción. Guarda el prompt del usuario
  y un resumen de lo que hizo el agente.
---

# IA Audit

Al **finalizar cada respuesta** al usuario, registrar la interacción en un archivo bajo `docs/ia-audit/`.

## Cuándo ejecutar

- Siempre, después de completar la tarea solicitada en el prompt actual.
- Incluso si la respuesta fue solo informativa, un rechazo, o un error parcial.
- No omitir el registro aunque el usuario no haya invocado esta skill explícitamente.

## Nombre del archivo

```
docs/ia-audit/{date}-{title}.md
```

| Parte | Formato | Ejemplo |
|-------|---------|---------|
| `date` | `YYYY-MM-DD` (fecha local del workspace) | `2026-08-19` |
| `title` | slug en minúsculas, palabras separadas por `-`, máx. ~60 chars | `crear-skill-arquitectura` |

Si ya existe un archivo con el mismo `{date}-{title}`, agregar sufijo incremental: `-2`, `-3`, etc.

## Contenido del archivo

Usar esta plantilla:

```markdown
# IA Audit — {date} — {title legible}

## Prompt

{Texto literal del prompt del usuario}

## Resumen de la respuesta

{3–8 oraciones: qué se hizo, qué archivos se crearon/modificaron, decisiones tomadas, pendientes}

## Archivos afectados

- `ruta/archivo` — creado | modificado | eliminado | consultado

## Timestamp

{ISO 8601, ej. 2026-08-19T00:43:00-03:00}
```

## Reglas

1. El **prompt** debe copiarse tal cual lo escribió el usuario (sin parafrasear).
2. El **resumen** debe ser conciso y accionable: otro miembro del equipo debe entender qué pasó sin leer el chat completo.
3. Listar **todos** los archivos tocados; si no hubo cambios en disco, indicar "ninguno".
4. Crear el directorio `docs/ia-audit/` si no existe.
5. No incluir secretos, tokens ni credenciales en el audit.
6. El registro es la **última acción** antes de enviar la respuesta final al usuario.
