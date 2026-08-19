# IA Audit — 2026-08-19 — crear-skills-proyecto

## Prompt

Quiero que armes las siguientes skills:
- IA audit: Todo prompt que se haga y un resumen de lo que hizo como respuesta del prompt se debe de guardar en docs/ia-audit/{date}-{title}.
- Arquitecture designer: Encargado de escribir y modificar el documento de arqutiectura en docs/arquitecture/arquitecture.md. El archivo debe de contener la arquitectura del sistema sin tener en cuenta la tecnologia a usar, definiendo un posible DER (teniendo en cuenta que se debe de usar una base no sql para guardar la informacion), los componentes necesarios para hacer el sistema y como deben de interactuar para cumplir con las historias de usuario. Todo conflicto o decision que se deba tomar, dejala en una seccion aparte. Cada decision que se toma junto a esta skill debe de ser escrita en el archivo arquitecture_decisions.md. Utiliza como fuente de verdad el archivo @docs/sources/TP TACS 2026C2.pdf y se apoya de lo escrito en @docs/sources/tacs_2026c2_especificacion.md .
- Frontend designer:  Encargado de armar y modificar la  propuesta de frontend en html que se escribe en docs/frontend/design/. Debe de tener la capacidad de cumplir con las funcionalidades esperadas en lo definido en la arquitectura del sistema. Cada decision que se tome para cambiar junto el html debe de ser escrita en docs/frontend/frontend-decisions.
- Features writer: Utiliza lo descrito en docs/arquitecture y en docs/frontend para describir las features que se deben de hacer para armar el sistema. Las features ya tienen que tener definidas las tecnologias a usar, por lo que por ahora no va a funcionar la skill

## Resumen de la respuesta

Se crearon cuatro skills en `.claude/skills/` (compatibles con Cursor y Claude Code): `ia-audit`, `architecture-designer`, `frontend-designer` y `features-writer` (marcada como inactiva). Se definió la estructura inicial de documentación en `docs/ia-audit/`, `docs/arquitecture/`, `docs/frontend/design/` y archivos de decisiones ADR/FED. La skill de auditoría quedó configurada para ejecutarse al final de cada respuesta; las de diseño requieren invocación explícita con `/`.

## Archivos afectados

- `.claude/skills/ia-audit/SKILL.md` — creado
- `.claude/skills/architecture-designer/SKILL.md` — creado
- `.claude/skills/frontend-designer/SKILL.md` — creado
- `.claude/skills/features-writer/SKILL.md` — creado
- `docs/arquitecture/arquitecture.md` — creado
- `docs/arquitecture/arquitecture_decisions.md` — creado
- `docs/frontend/frontend-decisions.md` — creado
- `docs/frontend/design/README.md` — creado
- `docs/ia-audit/README.md` — creado
- `docs/ia-audit/2026-08-19-crear-skills-proyecto.md` — creado

## Timestamp

2026-08-19T00:43:00-03:00
