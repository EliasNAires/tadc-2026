# Decisiones de frontend (FED)

Registro de decisiones de UI/UX para la propuesta HTML y la futura implementación React.

---

## FED-001 — Propuesta HTML estática como entregable de diseño

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Pantallas afectadas:** todas en `docs/frontend/design/`
- **Contexto:** Se necesita una primera interfaz navegable alineada con arquitectura y ADRs, sin implementar backend ni framework productivo aún.
- **Decisión:** Mantener la propuesta como HTML5 estático con CSS compartido (`styles/main.css`), enlaces entre pantallas y datos mock. JavaScript mínimo reservado para fases posteriores.
- **Trazabilidad:** Skill `frontend-designer`; ADR-010 (stack futuro React + Vite + shadcn).
- **Alternativas descartadas:** Prototipo directo en React en esta etapa; Figma sin artefactos en repo.

---

## FED-002 — Login y registro separados (sin contraseña)

- **Fecha:** 2026-08-19
- **Estado:** reemplazada (ver FED-010)
- **Pantallas afectadas:** ~~`session.html`~~
- **Contexto:** ADR-009 y ADR-014 definían un único formulario de sesión.
- **Decisión:** *(obsoleta)* Pantalla única `session.html` con username + phone + email.
- **Trazabilidad:** ADR-009, ADR-014.
- **Alternativas descartadas:** —

---

## FED-010 — Login por teléfono y registro no-admin

- **Fecha:** 2026-08-19
- **Estado:** reemplazada (ver FED-011)
- **Pantallas afectadas:** `login.html`, `register.html`, header autenticado, `activity-join.html`
- **Contexto:** ADR-015 separaba login/registro; login era solo por teléfono.
- **Decisión:** *(obsoleta)* `login.html` solo teléfono; `register.html` sin contraseña.
- **Trazabilidad:** ADR-015; F-002, F-010.
- **Alternativas descartadas:** —

---

## FED-011 — Login username + contraseña; registro con password

- **Fecha:** 2026-08-20
- **Estado:** reemplazada (ver FED-012 / FED-013)
- **Pantallas afectadas:** `login.html`, `register.html`
- **Contexto:** ADR-016; layout anterior sin brand split.
- **Decisión:** *(obsoleta en layout)* Login username+password; sin recovery.
- **Trazabilidad:** ADR-016
- **Alternativas descartadas:** —

---

## FED-012 — Brandbook PlanCast y limpieza de la propuesta UI

- **Fecha:** 2026-08-20
- **Estado:** aceptada
- **Pantallas afectadas:** todas en `docs/frontend/design/`
- **Contexto:** El producto se llama PlanCast; hay logo y colores de marca; la propuesta HTML mezclaba referencias técnicas (HU, endpoints, JWT).
- **Decisión:**
  - Brandbook en `docs/frontend/brandbook.md` (logo `brand/logo.png`, `#001840`, `#0078F0`).
  - Nombre **PlanCast** en toda la UI.
  - Sin HU, endpoints ni detalles de backend en HTML/copy visible.
  - Skill `frontend-designer` obliga a leer el brandbook siempre.
- **Trazabilidad:** Pedido de producto; brand assets.
- **Alternativas descartadas:** Mantener nombre de consigna en UI; comentarios técnicos en HTML.

---

## FED-013 — Auth split, calendario home y navbar PlanCast

- **Fecha:** 2026-08-20
- **Estado:** aceptada
- **Pantallas afectadas:** `login.html`, `register.html`, `my-activities.html`, navbar global
- **Contexto:** Se requiere identidad visual fuerte en auth y home tipo calendario.
- **Decisión:**
  - Login/registro: panel izquierdo con degradé + logo centrado; formulario a la derecha.
  - Post-login: `my-activities.html` como calendario estilo Google Calendar; botón “Crear actividad” arriba a la derecha.
  - Navbar: logo izq.; Mis Actividades / Explorar / Notificaciones al centro; username + Salir a la derecha.
- **Trazabilidad:** Brandbook; skill frontend-designer layouts canónicos.
- **Alternativas descartadas:** Lista simple como home; Crear en el navbar central.

---

## FED-014 — Popover de usuario y Admin condicional en navbar

- **Fecha:** 2026-08-20
- **Estado:** aceptada
- **Pantallas afectadas:** navbar global autenticada, `admin-stats.html`
- **Contexto:** Salir no debe ocupar el navbar; Admin solo para administradores.
- **Decisión:**
  - Username a la derecha abre un **popover** anclado debajo (no modal a pantalla completa) con Cerrar sesión.
  - Nav central: Mis Actividades · Explorar · Notificaciones · Admin *(visible solo si admin)*.
- **Trazabilidad:** Brandbook navbar; skill frontend-designer.
- **Alternativas descartadas:** Modal centrado; Salir permanente en navbar; Admin siempre visible.

---

## FED-015 — Crear actividad en grupos; ubicación con mapa

- **Fecha:** 2026-08-20
- **Estado:** aceptada
- **Pantallas afectadas:** `activity-create.html`
- **Contexto:** La ubicación no debía pedirse como lat/lng manuales; el usuario elige lugar o punto en mapa.
- **Decisión:**
  - Formulario separado en grupos: Datos generales, Ubicación, Clima, Reprogramación.
  - Ubicación: toggle “Buscar por lugar” / “Seleccionar en el mapa”, buscador arriba, mapa con pin.
  - Latitud y longitud se derivan en campos ocultos a partir de la búsqueda o del click en el mapa.
  - Mapa con **Leaflet + tiles CARTO Voyager** en la propuesta HTML.
- **Trazabilidad:** Brandbook / skill frontend-designer.
- **Alternativas descartadas:** Inputs visibles de lat/lng; mapa mock CSS; un solo bloque monolítico de formulario.

---

## FED-016 — Notificaciones con accionables por tipo

- **Fecha:** 2026-08-20
- **Estado:** aceptada
- **Pantallas afectadas:** `notifications.html`
- **Contexto:** Solo cuatro tipos de aviso; cada uno con acción clara salvo cancelación.
- **Decisión:**
  - Por empezar → botón “Ver actividad”
  - Reprogramada → botón “Ver actividad”
  - Cancelada → sin accionable
  - Clima desfavorable / votación (automática o del organizador) → botón “Ir a votar”
  - Filtro **No vistas** (default) / **Vistas**; selección por checkbox y botón “Marcar como leídas” para las seleccionadas.
- **Trazabilidad:** Consigna HU-08/13; propuesta UI.
- **Alternativas descartadas:** Enlaces solo en el título; marcar todas sin selección.

---

## FED-017 — Calendario: rol, votación abierta y filtro (sin tabs)

- **Fecha:** 2026-08-21
- **Estado:** aceptada
- **Pantallas afectadas:** `my-activities.html`
- **Contexto:** Consigna §3.13 pide consultar actividades que organiza, a las que se sumó, votaciones abiertas y estado; no prescribe tabs. F-015 había propuesto tabs Organizo/Participo.
- **Decisión:**
  - Mantener calendario (FED-013).
  - Cada evento muestra en meta: **Organizo** o **Participo**, estado (o **Votar** si hay votación abierta) y ubicación cuando aplica.
  - Votación abierta: estilo destacado + link a `voting.html`.
  - Filtro liviano **Todas / Organizo / Participo**; botón **Crear actividad** a la derecha del filtro (sin leyenda de colores).
- **Trazabilidad:** §3.13; HU-12; F-015 alineada.
- **Alternativas descartadas:** Tabs Organizo/Participo como secciones separadas; leyenda de colores junto al filtro.

---

## FED-003 — Navegación global en header sticky

- **Fecha:** 2026-08-19
- **Estado:** reemplazada (ver FED-013 / FED-014)
- **Pantallas afectadas:** todas salvo `login.html`, `register.html` y `activity-join.html` (reducidas)
- **Contexto:** Varios casos de uso requieren acceso rápido entre explorar, mis actividades, crear, notificaciones y admin.
- **Decisión:** *(obsoleta)* Header fijo con enlaces: Explorar, Mis actividades, Crear, Notificaciones, Admin (visible en mock), chip de usuario y Salir.
- **Trazabilidad:** HU-05, HU-12, HU-13, HU-14.
- **Alternativas descartadas:** Menú lateral; rutas sin nav en pantallas autenticadas.

---

## FED-004 — Badges de color por estado de actividad

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Pantallas afectadas:** `index.html`, `activity-detail.html`, `my-activities.html`, `activity-join.html`
- **Contexto:** Estados `PROPUESTA`, `CONFIRMADA`, `REPROGRAMADA`, etc. son centrales en la consigna.
- **Decisión:** Clases CSS `.badge-*` con codificación cromática consistente en listados y detalle.
- **Trazabilidad:** Modelo de datos `activities.status`; arquitecture.md.
- **Alternativas descartadas:** Solo texto plano sin distinción visual.

---

## FED-005 — Formulario de creación unificado (reglas embebidas)

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Pantallas afectadas:** `activity-create.html`
- **Contexto:** DER desnormalizado (ADR-013) embebe reglas climáticas y política de reprogramación en el documento `activities`.
- **Decisión:** Un solo formulario con secciones: datos generales, reglas climáticas (HU-02), anticipación (HU-03), política reprogramación (HU-04). Sin pantalla separada de “configuración avanzada”.
- **Trazabilidad:** HU-01–04; ADR-013.
- **Alternativas descartadas:** Wizard multi-paso; pantallas distintas por tipo de regla.

---

## FED-006 — Landing de invitación antes de unirse

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Pantallas afectadas:** `activity-join.html`, `activity-detail.html` (bloque “Invitar”)
- **Contexto:** HU-06 contempla sumarse vía link compartido; el usuario puede no tener sesión.
- **Decisión:** `activity-join.html` muestra resumen de la actividad y CTAs hacia `login.html` y `register.html`; el organizador copia link desde el detalle.
- **Trazabilidad:** HU-06.
- **Alternativas descartadas:** Unirse anónimo sin JWT.

---

## FED-007 — Votación en pantalla dedicada con resultados parciales

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Pantallas afectadas:** `voting.html`, enlace desde `activity-detail.html` y `my-activities.html`
- **Contexto:** HU-09–11: alternativas, registro de voto y quórum.
- **Decisión:** Pantalla con radio buttons por opción, indicador de quórum y barras/texto de resultados parciales mock.
- **Trazabilidad:** HU-09, HU-10, HU-11; colección `votings`.
- **Alternativas descartadas:** Votación inline solo en detalle sin pantalla propia.

---

## FED-008 — Panel admin separado con guard por claim admin

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Pantallas afectadas:** `admin-stats.html`, nav global
- **Contexto:** HU-14 requiere acceso restringido; ADR-015 define `admin` booleano en JWT (asignado solo en BD).
- **Decisión:** Pantalla `admin-stats.html` con alerta informativa; en React ocultar enlace Admin si `admin !== true`. Promoción a admin solo vía base de datos.
- **Trazabilidad:** HU-14; ADR-015; F-017.
- **Alternativas descartadas:** Mezclar stats en listado público; UI de promoción admin.

---

## FED-009 — Tokens CSS tipo shadcn en CSS plano

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Pantallas afectadas:** `styles/main.css`, todas las pantallas
- **Contexto:** ADR-010 fija shadcn/ui para productivo; la propuesta HTML debe anticipar la estética.
- **Decisión:** Variables `:root` (--primary, --muted, --radius, etc.) y componentes utilitarios (.card, .btn, .badge) sin dependencias npm.
- **Trazabilidad:** ADR-010.
- **Alternativas descartadas:** CDN de Bootstrap/Tailwind en la propuesta estática.
