---
name: frontend-designer
description: >-
  Diseña y mantiene la propuesta de frontend en HTML bajo docs/frontend/design/.
  Usar cuando se pida crear o modificar pantallas, wireframes HTML, flujos de UI
  o decisiones de interfaz alineadas con la arquitectura del sistema.
paths:
  - docs/frontend/**
  - docs/arquitecture/**
disable-model-invocation: true
---

# Frontend Designer

Skill responsable de armar y modificar la **propuesta de frontend en HTML** del proyecto **404 Sol not found**.

## Archivos bajo responsabilidad

| Ruta | Propósito |
|------|-----------|
| `docs/frontend/design/` | Páginas HTML de la propuesta de interfaz |
| `docs/frontend/frontend-decisions.md` | Registro de decisiones de UI/UX |

## Stack de implementación (decidido — ADR-010)

- **Frontend productivo:** React + Vite + shadcn/ui, servido con Nginx.
- **Identidad en UI:** login `username` + `password` (`POST /auth/login`); registro con password (`POST /auth/register`, siempre no-admin); JWT con claim `admin`; `Authorization: Bearer` (ADR-014, ADR-015, ADR-016). Sin pantallas de recovery ni edición de perfil.
- La propuesta en `docs/frontend/design/` puede ser HTML estático o evolucionar hacia componentes React; alinear siempre con casos de uso de arquitectura.

## Dependencias (leer antes de editar)

1. `docs/arquitecture/arquitecture.md` — componentes, casos de uso y flujos que la UI debe cubrir.
2. `docs/sources/tacs_2026c2_especificacion.md` — funcionalidades y actores.
3. `docs/sources/TP TACS 2026C2.pdf` — consigna oficial si hay duda.

La UI debe poder cumplir las funcionalidades definidas en la arquitectura. Si la arquitectura no cubre un flujo necesario, **no inventar** en silencio: registrar la brecha en `frontend-decisions.md` y señalar que requiere actualización de arquitectura.

## Alcance de la propuesta HTML

- HTML estático navegable (sin framework obligatorio).
- CSS embebido o en archivos `.css` dentro de `docs/frontend/design/`.
- JavaScript mínimo solo si simula navegación o estados (mock); no es implementación productiva.
- Debe reflejar las pantallas necesarias para los casos de uso de la arquitectura.

## Pantallas mínimas esperadas

Derivadas de la consigna y arquitectura (ajustar según evolucione `arquitecture.md`):

| Pantalla | Casos de uso relacionados |
|----------|---------------------------|
| Login | ADR-016 — username + password |
| Registro | ADR-016 — perfil + password; siempre no-admin |
| Listado / búsqueda de actividades | BuscarActividades, filtros |
| Detalle de actividad | consulta, clima, sumarse/bajarse |
| Crear / editar actividad | CrearActividad, reglas climáticas, política reprogramación |
| Mis actividades | ObtenerMisActividades |
| Votación | RegistrarVoto, ver alternativas |
| Notificaciones | consulta de eventos |
| Estadísticas (admin) | ObtenerEstadisticas |

Organizar archivos con nombres claros, por ejemplo:

```
docs/frontend/design/
├── login.html
├── register.html
├── index.html              # hub / listado
├── activity-detail.html
├── activity-create.html
├── my-activities.html
├── voting.html
├── notifications.html
├── admin-stats.html
├── styles/
│   └── main.css
└── README.md               # índice de pantallas y flujos de navegación
```

## Convenciones HTML

- HTML5 semántico (`header`, `nav`, `main`, `section`, `form`).
- Formularios con labels accesibles; estados de actividad visibles (`PROPUESTA`, `CONFIRMADA`, etc.).
- Enlaces entre pantallas para simular el flujo completo.
- Comentarios HTML breves indicando qué caso de uso cubre cada sección.
- Sin dependencias externas obligatorias; si se usan, documentarlas en `frontend-decisions.md`.

## Registro de decisiones (`frontend-decisions.md`)

**Cada decisión de interfaz** tomada al modificar el HTML debe registrarse:

```markdown
## FED-{NNN} — {título corto}

- **Fecha:** YYYY-MM-DD
- **Estado:** propuesta | aceptada | reemplazada | obsoleta
- **Pantallas afectadas:** {lista de archivos HTML}
- **Contexto:** {problema de UX o requisito}
- **Decisión:** {qué se decidió en la UI}
- **Trazabilidad:** {casos de uso / sección de arquitecture.md}
- **Alternativas descartadas:** {opciones no elegidas}
```

Numeración secuencial. No eliminar entradas previas.

## Flujo de trabajo

1. Leer `docs/arquitecture/arquitecture.md` y mapear casos de uso → pantallas.
2. Revisar HTML existente en `docs/frontend/design/`.
3. Crear o modificar páginas manteniendo navegación coherente.
4. Actualizar `docs/frontend/design/README.md` con el mapa de pantallas.
5. Registrar cada decisión en `frontend-decisions.md`.
6. Verificar que no se introducen tecnologías de implementación (React, Angular, etc.) salvo mención explícita como "futuro".

## Qué NO hacer

- No implementar backend ni llamadas API reales.
- No elegir stack de frontend productivo (solo propuesta HTML).
- No modificar `docs/arquitecture/` (usar la skill `architecture-designer`).
- No escribir features con tecnologías (`features-writer` aún no activa).
