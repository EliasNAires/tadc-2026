---
name: frontend-designer
description: >-
  Diseña y mantiene la propuesta de frontend en HTML bajo docs/frontend/design/
  y el brandbook de PlanCast. Usar cuando se pida crear o modificar pantallas,
  wireframes HTML, flujos de UI, branding o decisiones de interfaz.
paths:
  - docs/frontend/**
disable-model-invocation: true
---

# Frontend Designer

Skill responsable de armar y modificar la **propuesta de frontend** del producto **PlanCast** (TP TACS 2026-C2).

**Fuente de verdad:** todo el diseño UI vive en este repo bajo `docs/frontend/`. El repo `tadc-2026-frontend` solo implementa React en `src/`; no mantener copias de wireframes ni FEDs allí.

## Archivos bajo responsabilidad

| Ruta | Propósito |
|------|-----------|
| `docs/frontend/brandbook.md` | Brandbook obligatorio (identidad visual) |
| `docs/frontend/brand/` | Assets de marca (p. ej. `logo.png`) |
| `docs/frontend/design/` | Páginas HTML de la propuesta de interfaz |
| `docs/frontend/frontend-decisions.md` | Registro de decisiones de UI/UX (FED) |

## Brandbook (obligatorio)

**Antes de crear o modificar cualquier pantalla o CSS**, leer y respetar `docs/frontend/brandbook.md`.

- Logo: `docs/frontend/brand/logo.png` (auth); `docs/frontend/brand/logo-navbar.png` (navbar)
- Colores principales: `#001840` (navy) y `#0078F0` (azul)
- Nombre del producto en UI: **PlanCast** (no usar "404 Sol not found" en pantallas)

Si el brandbook no existe o está desactualizado, crearlo/actualizarlo **antes** de tocar HTML.

## Qué NO debe aparecer en el HTML de propuesta

En `docs/frontend/design/*.html` y CSS visible al usuario:

- No mencionar historias de usuario (HU-xx), casos de uso técnicos ni ADRs.
- No mencionar endpoints, JWT, MongoDB, colecciones, payloads ni cómo persiste el backend.
- No comentarios HTML tipo `<!-- HU-05 -->` o `<!-- POST /auth/login -->`.
- La trazabilidad técnica va solo en `frontend-decisions.md` y en docs de arquitectura/features.

## Layouts canónicos

### Auth (login / registro)

- Pantalla partida: **izquierda** panel de marca (fondo degradé navy → azul, logo centrado); **derecha** formulario.
- Login: username + password.
- Registro: username, password, phone, email.
- Sin recovery ni edición de perfil.

### App autenticada

- **Navbar:** logo PlanCast a la izquierda; centro: Mis Actividades, Explorar, Notificaciones (+ **Admin** solo si el usuario es administrador); derecha: username (abre popover).
- **Popover de usuario:** al tocar el username → menú anclado debajo con Cerrar sesión (no hay Salir en el navbar).
- **Home / Mis Actividades:** vista tipo **calendario** (estilo Google Calendar) con las actividades del usuario; botón **Crear actividad** arriba a la derecha.
- Tras login/registro exitoso → `my-activities.html`.

## Dependencias (contexto de producto, no para mostrar en UI)

1. `docs/frontend/brandbook.md`
2. `docs/arquitecture/arquitecture.md` — solo para saber qué pantallas hacen falta
3. Consigna PDF / especificación si hay duda de alcance funcional

Si falta una pantalla que la arquitectura exige → registrar en `frontend-decisions.md` sin inventar reglas de negocio en el HTML.

## Alcance de la propuesta HTML

- HTML5 estático navegable + CSS en `docs/frontend/design/styles/`.
- JS mínimo solo para mocks de navegación si hace falta.
- Tokens CSS alineados al brandbook.

## Pantallas mínimas

| Archivo | Propósito |
|---------|-----------|
| `login.html` | Auth split |
| `register.html` | Auth split |
| `my-activities.html` | Calendario + crear |
| `index.html` | Explorar |
| `activity-detail.html` | Detalle |
| `activity-create.html` | Crear |
| `activity-join.html` | Invitación |
| `voting.html` | Votación |
| `notifications.html` | Notificaciones |
| `admin-stats.html` | Admin (si aplica) |

## Registro de decisiones (`frontend-decisions.md`)

Cada decisión de UI → entrada `FED-{NNN}` (fecha, pantallas, contexto, decisión, alternativas).

La sección **Trazabilidad** del FED puede citar HU/ADR; el HTML no.

## Flujo de trabajo

1. Leer brandbook.
2. Revisar HTML/CSS existentes.
3. Aplicar cambios respetando layouts canónicos y marca PlanCast.
4. Actualizar `docs/frontend/design/README.md`.
5. Registrar FED.
6. Verificar que no queden referencias técnicas ni nombre viejo del producto en la UI.

## Qué NO hacer

- No implementar backend ni llamadas API reales.
- No modificar `docs/arquitecture/` ni `docs/features/` (otras skills).
- No ignorar el brandbook.
