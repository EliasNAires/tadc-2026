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
- **Estado:** parcialmente reemplazada (home: ver FED-027; auth y navbar siguen vigentes)
- **Pantallas afectadas:** `login.html`, `register.html`, `my-activities.html`, navbar global
- **Contexto:** Se requiere identidad visual fuerte en auth y home tipo calendario.
- **Decisión:**
  - Login/registro: panel izquierdo con degradé + logo centrado; formulario a la derecha.
  - ~~Post-login: `my-activities.html` como calendario estilo Google Calendar~~ → **listado** con cards (FED-027); botón “Crear actividad” arriba a la derecha.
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
- **Estado:** reemplazada (ver FED-027)
- **Pantallas afectadas:** `my-activities.html`
- **Contexto:** Consigna §3.13 pide consultar actividades que organiza, a las que se sumó, votaciones abiertas y estado; no prescribe tabs. F-015 había propuesto tabs Organizo/Participo.
- **Decisión:** *(obsoleta en layout)* Calendario con meta por evento. La SPA React adoptó **listado** con `ActivityCard`; el wireframe se alineó en FED-027.
  - ~~Mantener calendario (FED-013).~~
  - Cada ítem muestra rol, estado (o **Votar** si hay votación abierta) y ubicación — ahora en cards, no en celdas de calendario.
  - Filtro **Todas / Organizo / Participo** + filtro de **estado** (Activas por defecto).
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
- **Nota:** la UI de promoción quedó cubierta por FED-028 / F-019. El primer admin de un entorno vacío sigue creándose por seed.

---

## FED-009 — Tokens CSS tipo shadcn en CSS plano

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Pantallas afectadas:** `styles/main.css`, todas las pantallas
- **Contexto:** ADR-010 fija shadcn/ui para productivo; la propuesta HTML debe anticipar la estética.
- **Decisión:** Variables `:root` (--primary, --muted, --radius, etc.) y componentes utilitarios (.card, .btn, .badge) sin dependencias npm.
- **Trazabilidad:** ADR-010.
- **Alternativas descartadas:** CDN de Bootstrap/Tailwind en la propuesta estática.

---

## FED-018 — Copy técnico no visible en la app real (no solo en el mock)

- **Fecha:** 2026-08-29
- **Estado:** aceptada
- **Pantallas afectadas:** `register.html`, `activity-create.html`, `index.html`, `activity-detail.html` (y sus equivalentes React)
- **Contexto:** Revisión de la implementación React (`tadc-2026-frontend/src/pages`) encontró que, a diferencia del mock estático (que ya cumple la regla de "sin detalles de implementación" del brandbook), la app real mostraba: mención del rol admin en el registro, el formato `ISO-8601 Duration` en la anticipación de alerta, el endpoint `GET /api/activities/{externalId}/weather` en la card de Pronóstico, y los nombres de parámetro `type / location / date` en la descripción de Filtros.
- **Decisión:** Extender explícitamente la regla "sin HU/endpoints/detalles de implementación en copy visible" (ya vigente para `docs/frontend/design/*.html`) a la aplicación React real. Ninguna pantalla, mock o implementada, debe mostrar nombres de campo, formatos de datos (ISO-8601), verbos/rutas HTTP, ni menciones a roles/flags técnicos que el usuario no gestiona.
- **Trazabilidad:** Brandbook — "Qué NO debe aparecer en el HTML de propuesta"; "Tono de copy".
- **Alternativas descartadas:** Dejar la regla limitada solo al mock estático.

---

## FED-019 — Sección "Plazos y votación" en Crear actividad

- **Fecha:** 2026-08-29
- **Estado:** aceptada
- **Pantallas afectadas:** `activity-create.html`
- **Contexto:** Los campos `joinClosesHoursBefore`, `leaveClosesHoursBefore`, `votingClosesHoursBefore` y `requiredQuorum` existen en el contrato de F-005 pero nunca se diseñaron en el mock; la implementación React los agregó por su cuenta con labels iguales a los nombres de campo del backend ("Cierre join (horas antes)", etc.), sin pasar por diseño.
- **Decisión:** Nueva sección "4. Plazos y votación" (recorriendo "Reprogramación" a sección 5) con labels en español: "Cierre de inscripción (hs antes)", "Cierre de baja (hs antes)", "Cierre de votación (hs antes)", "Quórum requerido" + texto de ayuda "Cantidad mínima de votos para que la votación sea válida." Sin nombres de campo backend visibles.
- **Trazabilidad:** F-005 (`docs/features/e1-crear-actividad.md`); ADR-019 (quórum = cantidad absoluta).
- **Alternativas descartadas:** Mantener los labels con nombre de campo crudo; agrupar estos campos dentro de "Reprogramación".

---

## FED-020 — Veredicto climático como badge de 3 estados

- **Fecha:** 2026-08-29
- **Estado:** aceptada
- **Pantallas afectadas:** `activity-detail.html`
- **Contexto:** El mock solo mostraba el caso feliz ("Condiciones dentro de lo aceptable...") como texto libre, sin cubrir los tres estados reales de F-008 (`ACCEPTABLE` / `UNACCEPTABLE` / `UNAVAILABLE`). Coincide con el pendiente ya registrado en `docs/features/README.md`: "F-008/F-010 — Badges veredicto clima + estado UNAVAILABLE".
- **Decisión:** Reemplazar el texto libre por un badge de 3 estados: **Acorde** (verde, `.badge-clima-acorde`), **No acorde** (rojo, `.badge-clima-no-acorde`), **Sin datos disponibles** (gris, `.badge-clima-sin-datos`) — mismo patrón visual que los badges de estado de actividad.
- **Trazabilidad:** F-008 (`docs/features/e1-consultar-pronostico.md`); pendiente UI cerrado en `docs/features/README.md`.
- **Alternativas descartadas:** Mostrar el enum del backend (`ACCEPTABLE`/`UNACCEPTABLE`/`UNAVAILABLE`) sin traducir.

---

## FED-021 — Plazos como fecha/hora concreta, no horas relativas

- **Fecha:** 2026-08-29
- **Estado:** aceptada
- **Pantallas afectadas:** `activity-detail.html`
- **Contexto:** La implementación React mostraba "Join cierra Xh antes · Leave Xh antes" y la alerta climática como "PT24H" crudo — ambos son detalles de implementación, no información útil por sí sola para decidir si todavía se puede actuar.
- **Decisión:**
  - Inscripción/baja/votación: mostrar fecha y hora concreta de cierre, calculada en el cliente a partir de `scheduledAt` menos las horas configuradas (ej. "Podés sumarte hasta el 22 de agosto a las 20:00"). No requiere cambios de contrato backend.
  - Alerta climática: frase genérica "Te avisamos si el clima empeora, con N horas de anticipación" en vez del valor ISO-8601 crudo.
  - **Pendiente explícito:** la frase de alerta climática no incluye todavía el día/horario concreto del aviso ("...en tu horario de mañana a las 18:00") porque depende de cuándo corre el monitor de clima, que es F-012 (todavía no implementado). Retomar esta redacción cuando F-012 esté implementado.
- **Trazabilidad:** F-005 (campos de plazos); F-012 (monitor de clima, pendiente).
- **Alternativas descartadas:** Mantener el conteo relativo en horas; anticipar una fecha/horario de alerta concretos sin tener F-012 implementado (se descarta por inventar un dato que hoy no existe).

---

## FED-022 — Geocoding interino en Crear actividad mientras no exista el mapa real en React

- **Fecha:** 2026-08-29
- **Estado:** reemplazada (ver FED-026)
- **Pantallas afectadas:** ninguna del mock (ya cumple FED-015 con Leaflet real); aplica solo a la implementación React actual (F-010)
- **Contexto:** El mock (`activity-create.html`) ya integra Leaflet + búsqueda por lugar desde FED-015. La SPA React todavía no integró esa librería: hoy tiene un botón "Fijar punto en el mapa" que ignora el nombre de lugar tipeado y siempre fija las mismas coordenadas de Buenos Aires (CABA), por lo que cualquier actividad creada con un lugar distinto queda geográficamente mal ubicada.
- **Decisión:** Mientras F-010 no integre el mapa real, derivar lat/lng con un geocoding **determinístico** simple a partir del texto de `locationName` (ej. offset reproducible sobre una coordenada base a partir de un hash del string), para que lugares distintos no colapsen todos en el mismo punto. Es una medida interina explícita, no la solución final.
- **Trazabilidad:** FED-015 (mapa real, sigue siendo el objetivo); F-010 (SPA, deuda pendiente).
- **Alternativas descartadas:** Integrar Leaflet en React ahora mismo (excede el alcance de un cambio mínimo); dejar las coordenadas fijas de CABA sin avisar del problema.

---

## FED-023 — Confirmación de acciones destructivas con modal propio (decisión futura, no implementada)

- **Fecha:** 2026-08-29
- **Estado:** propuesta — no implementar todavía
- **Pantallas afectadas:** `activity-detail.html` (acción "Cancelar actividad" del organizador, aún no representada en el mock)
- **Contexto:** La implementación React usa `window.confirm()` nativo del navegador para confirmar la cancelación de una actividad, lo cual rompe la identidad visual de la app (aparece un diálogo del sistema operativo, no de PlanCast).
- **Decisión:** Se documenta la intención de reemplazarlo, en una iteración futura, por un componente de confirmación propio (ej. `AlertDialog` de shadcn/ui) consistente con el resto de la UI. No se implementa en este momento ni se agrega al mock estático.
- **Trazabilidad:** Brandbook — identidad visual consistente.
- **Alternativas descartadas:** Implementarlo ya (fuera de alcance del pedido actual, que lo marcó como innecesario por ahora).

---

## FED-024 — Tipo y organizador legibles en el detalle (constancia de un patrón ya vigente)

- **Fecha:** 2026-08-29
- **Estado:** aceptada
- **Pantallas afectadas:** `activity-detail.html` (y su equivalente React)
- **Contexto:** `activity-detail.html` ya mostraba desde su diseño original el patrón "Tipo: {texto legible}" (ej. "Tipo: al aire libre") y "Organiza **{username}**" — nunca un código de catálogo crudo (`AIRE_LIBRE`) ni un ID. La implementación React se había desviado (mostraba `AIRE_LIBRE` sin traducir y el `organizerExternalId` truncado) porque el backend no exponía el username del organizador; recién ahora F-005 agrega `organizerUsername` al contrato y React lo puede consumir. Esta FED no es una decisión nueva — dejaba sin registrar formalmente un patrón que el mock ya tenía, a diferencia de FED-018/020/021 que sí documentaron desvíos con decisión nueva de por medio.
- **Decisión:** Mantener el patrón ya vigente en el mock: `activityType` siempre se muestra traducido a texto legible (catálogo cerrado ADR-036: "Al aire libre" / "Techada" / "Mixta"), nunca el código crudo; el organizador se identifica por `username`, nunca por `externalId` ni ID interno.
- **Trazabilidad:** Mock original `activity-detail.html`; F-005 (`organizerUsername`, ADR-036 `activityType`).
- **Alternativas descartadas:** Ninguna — es la constancia de una decisión ya tomada en el diseño original, no una elección nueva entre opciones.

---

## FED-025 — Alternativa manual del organizador dentro de la votación abierta

- **Fecha:** 2026-08-29
- **Estado:** aceptada
- **Pantallas afectadas:** `activity-detail.html`
- **Contexto:** F-012 permite al organizador agregar una alternativa manual (fecha/hora propia) mientras hay una votación `OPEN`, pero el mock nunca tuvo ese bloque diseñado — quedaba marcado como "Pendiente UI" en `docs/features/e2-monitor-clima-votacion.md`. La sección "Votación abierta" solo mostraba el link a votar.
- **Decisión:** Agregar, dentro de la misma card "Votación abierta", un bloque separado por un divisor: título corto ("¿Organizás vos esta actividad?"), un único campo de fecha/hora (`datetime-local`) y un botón "Agregar alternativa". Sin validar visualmente el rango de la política de reprogramación en el mock (eso lo hace el backend) — el texto de ayuda solo menciona que la fecha debe estar dentro de la política del organizador. El bloque convive con el link "Ver alternativas y votar", no lo reemplaza.
- **Trazabilidad:** F-012 (`docs/features/e2-monitor-clima-votacion.md`) — CA "Organizador puede agregar alternativa manual mientras votación abierta"; `POST /api/activities/{externalId}/rescheduling-options`.
- **Alternativas descartadas:** Modal separado para la alternativa manual (se descarta por agregar un paso extra a una acción simple de un solo campo); mezclar el campo con el formulario de `activity-create.html` (son flujos distintos: alta vs. alternativa sobre una actividad ya existente).

---

## FED-026 — Ubicación en React: mapa Leaflet + reverse geocoding Nominatim (sin buscador)

- **Fecha:** 2026-08-31
- **Estado:** aceptada
- **Pantallas afectadas:** implementación React `CreateActivityPage` (F-010) y mock `activity-create.html` (alineado en 2026-08-31)
- **Contexto:** FED-022 usaba geocoding determinístico por hash del nombre de lugar — coords no reales y UX confusa (input de nombre + botón placeholder). FED-015 en HTML ya tenía Leaflet con dos modos (buscar / click). Para la SPA se simplifica a **solo click en mapa** y el nombre del lugar se obtiene por reverse geocoding externo.
- **Decisión:**
  - Integrar **Leaflet** (`react-leaflet`) en crear actividad con tiles **CARTO Voyager** (misma fuente que el mock).
  - El usuario **solo hace click** en el mapa para fijar el punto; no hay buscador mock ni input manual de `locationName`.
  - Tras el click, el cliente resuelve `locationName` vía un **puerto `ReverseGeocodeProvider`** en el frontend, orquestado por `ReverseGeocodeService` (failover entre proveedores en orden). Hoy solo está registrado el adaptador **Nominatim**; futuros proveedores (p. ej. CARTO Geocoding) se agregan sin tocar el mapa.
  - Adaptador Nominatim: llama a OSM `reverse` con `Accept-Language: es` y `User-Agent` identificable (`PlanCast/1.0`).
  - `locationName` = primeros dos segmentos de `display_name` de Nominatim; fallback: `Ubicación {lat}, {lng}` redondeados a 4 decimales.
  - `latitude` / `longitude` se redondean a 4 decimales (como el mock) y **no se muestran** al usuario; solo el nombre resuelto y un pin en el mapa.
  - Mientras corre el reverse geocoding, mostrar estado de carga en la card de ubicación.
- **Trazabilidad:** FED-015 (mapa Leaflet); FED-022 (reemplazada); F-010 (`/activities/new`); ADR-034 (coords obligatorias en alta).
- **Alternativas descartadas:** Buscador mock con lista fija (FED-015 HTML); geocoding determinístico (FED-022); CARTO Geocoding API (requiere key; los tiles CARTO no devuelven nombre al click); input manual de nombre sin mapa.
- **Notas de uso Nominatim:** política de uso OSM — máx. ~1 req/s; solo en flujo de alta de actividad (bajo volumen en dev/TP). No cachear en backend en esta entrega.

---

## FED-027 — Wireframes HTML alineados a la SPA React (E2)

- **Fecha:** 2026-08-31
- **Estado:** aceptada
- **Pantallas afectadas:** todas en `docs/frontend/design/`; referencia cruzada `tadc-2026-frontend/src/`
- **Contexto:** La implementación React de E2 divergía del mock estático (calendario vs listado, notificaciones completas vs stub, detalle/votación sin hero ni grid). Se pidió que el wireframe refleje lo construido en React, no al revés.
- **Decisión:**
  - **`my-activities.html`:** listado ordenado por fecha (próxima → lejana) con cards (`ActivityCard`), filtros de **rol** (Todas / Organizo / Participo) y **estado** (Activas por defecto). Sin calendario. Paginación: FED-029.
  - **`index.html`:** explorar con pills de tipo, barra de filtros (ubicación + fecha) y grid de cards. Paginación: FED-029.
  - **`activity-detail.html`:** hero con badges + meta; grid 7/5 — participantes/capacidad, plazos concretos, pronóstico, card de votación abierta (link + alternativa manual organizador).
  - **`voting.html`:** breadcrumb, fecha original, tiles de cierre/quórum, opciones con badges de origen (fecha original / sugerida clima / propuesta organizador), confirmar voto y resultados parciales con barras.
  - **`activity-create.html`:** mapa Leaflet click-only + reverse Nominatim (FED-026); botón Cancelar como link texto.
  - **`login.html` / `register.html`:** email + password; copy alineado a React.
  - **`notifications.html`:** stub mínimo (“No tenés notificaciones nuevas”) como la SPA actual; diseño completo FED-016 queda para cuando F-014 tenga UI productiva.
  - **`admin-stats.html`:** panel admin (F-017) con resumen, desglose por estado, métricas clima y notificaciones; enlace **Admin** en navbar de pantallas autenticadas *(en React solo visible si `role === 'ADMIN'`)*
  - **`styles/main.css`:** bloque FED-027 (`.activity-card`, `.filters-toolbar`, `.detail-hero`, `.vote-option`, etc.).
- **Trazabilidad:** F-010, F-015, F-013; repos `docs/frontend/design/` ↔ `tadc-2026-frontend/src/pages/`.
- **Alternativas descartadas:** Forzar React a volver al calendario del mock original; mantener dos diseños distintos wireframe vs SPA.

---

## FED-028 — Gestión de administradores en el panel admin

- **Fecha:** 2026-09-08
- **Estado:** aceptada
- **Pantallas afectadas:** `admin-users.html`, `admin-stats.html` (subnav)
- **Contexto:** F-017 deja fuera la promoción de usuarios. Se pidió una pantalla usable solo por administradores para asignar o quitar ese permiso, con wireframe en `docs/frontend/`.
- **Decisión:**
  - Nueva pantalla `admin-users.html` (React: `/admin/users`) con listado de personas, búsqueda por nombre/email, pills Todos / Administradores / Usuarios y paginación (Anterior / Siguiente). El mock usa 4 por página para mostrar el control; la API default es `size=20` (F-019).
  - Acciones “Hacer administrador” y “Quitar administrador”. La fila de la persona autenticada no tiene acción (“Sos vos”).
  - Subnav **Estadísticas | Usuarios** compartido con `admin-stats.html`. El enlace **Admin** de la navbar sigue yendo a estadísticas.
  - Copy en español de producto (“Administrador”, “Usuario”); sin nombres de campo ni rutas.
- **Trazabilidad:** F-019; F-017; ADR-038; ADR-041.
- **Alternativas descartadas:** Mezclar la gestión en la misma vista de métricas; permitir que un admin se quite el permiso a sí mismo; alta de usuarios desde el panel.

---

## FED-029 — Paginación en listados (Explorar, Mis actividades, Admin usuarios)

- **Fecha:** 2026-09-08
- **Estado:** aceptada
- **Pantallas afectadas:** `index.html`, `my-activities.html`, `admin-users.html`
- **Contexto:** F-006 ya pagina en API (`page`/`size`); el wireframe de explorar no tenía controles. Se pidió el mismo patrón en Explorar, Mis actividades y Usuarios admin.
- **Decisión:**
  - Control **Anterior / Siguiente** + “Página N de M”, oculto si el resultado entra en una sola página.
  - El mock usa 4 ítems por página para poder ejercitar el control; la API de explorar y de admin usuarios default es `size=20`.
  - Mis actividades muestra el mismo control; `GET /api/users/me/activities` hoy devuelve el listado completo.
- **Trazabilidad:** F-006, F-010, F-015, F-019; FED-027; FED-028.
- **Alternativas descartadas:** Números de página sueltos; paginación solo en Explorar.

---

## FED-030 — Desglose de clima en estadísticas admin

- **Fecha:** 2026-09-11
- **Estado:** aceptada
- **Pantallas afectadas:** `admin-stats.html`
- **Contexto:** El total de observaciones subía en cada visita al detalle; la caché evita llamar al proveedor, no deja de persistir la observación. Hacía falta ver en admin cuántas consultas fueron a cada servicio y cuántas salieron de caché.
- **Decisión:** Debajo del resumen, grid de dos columnas: **Actividades por estado** a la izquierda (toda la altura). A la derecha, **Notificaciones** (1/3) y **Clima** (2/3). En Clima, el tile muestra el **total**; debajo, lista: **Desde caché** (= total − suma de proveedores), **Open-Meteo**, **OpenWeatherMap**, **Visual Crossing**.
- **Trazabilidad:** F-017, F-008; ADR-020.
- **Alternativas descartadas:** Un solo número de “consultas de clima”; ocultar nombres de proveedores en admin (sí se ocultan en el detalle de actividad).

---

## FED-031 — Manejo de requests con react-query

- **Fecha:** 2026-09-29
- **Estado:** aceptada — implementada en F-027
- **Pantallas afectadas:** todas las de la SPA React que hacen fetch (Explorar, Mis actividades, detalle de actividad, votación, notificaciones, admin). Primer candidato: Explorar (`index.html`).
- **Contexto:** En la devolución de la Entrega 2 el profesor sugirió usar una librería de manejo de requests (react-query / TanStack Query, o RTK Query). Hoy cada página maneja a mano loading/error/data con `useState` + `try/catch/finally`, código repetido y propenso a errores (dónde se resetea el estado, qué pasa si alguien se olvida el `finally`). Además no hay caché: volver a una sección re-fetchea todo y muestra loader, algo que en la nube (latencia real) se va a notar más que en local. En la pantalla Explorar (F-006 — Buscar actividades) se resolvió primero el problema puntual (`setState` + `load()` duplicados en cada click, race condition entre requests) con un estado de “filtros aplicados” y un único `useEffect`, sin agregar dependencias. Ese diseño deja `filters` como clave natural para una futura query.
- **Decisión:** Adoptar react-query en toda la SPA; se implementa en F-027.
- **Qué implicaría adoptarla (para quien haga el refactor):**
  - Agregar la dependencia `@tanstack/react-query` y un `QueryClientProvider` en la raíz de la app (`main.tsx` / `App.tsx`).
  - Reemplazar en cada página el patrón `useState(loading/error/data)` + `useEffect` + `try/catch` por `useQuery` (lecturas) y `useMutation` (join/leave, votar, crear actividad, marcar notificaciones), invalidando las queries afectadas después de cada mutación.
  - Explorar: `useQuery({ queryKey: ['activities', filters], queryFn: () => searchActivities(filters) })`; la cancelación de requests viejas y el loading/error salen de la librería.
  - Definir política de caché (`staleTime` / `gcTime`) y si se hace refetch en segundo plano mostrando la data cacheada con un indicador de actualización.
  - Revisar los tests: envolver los componentes en un `QueryClientProvider` de test (`retry: false`).
  - Es una decisión de todo el equipo: adoptarla en una sola página deja la SPA inconsistente.
- **Trazabilidad:** devolución de la Entrega 2 (recomendación del profesor); F-006 (primer candidato, ver nota técnica 2026-09-29); ADR-010 (stack React + Vite + shadcn).
- **Alternativas descartadas por ahora:**
  - Adoptarla solo en Explorar como parte del fix de F-006: deja la SPA inconsistente y es una decisión de equipo, no de una feature.
  - RTK Query: requiere Redux Toolkit, que el proyecto no usa.

---

## FED-032 — Editar actividad desde el detalle

- **Fecha:** 2026-10-12
- **Estado:** aceptada
- **Pantallas afectadas:** `activity-detail.html`, `activity-create.html` (el mismo formulario, precargado)
- **Contexto:** El profesor señaló que un admin no puede editar una actividad creada. El PDF no trae esa historia. Quien puede hacerlo es quien la organiza, o quien tiene rol de administrador.
- **Decisión:** En el detalle, el organizador y el administrador ven **Editar actividad**. Abre el formulario de alta con los datos de esa actividad y el botón pasa a guardar los cambios. Un participante común no ve la acción. Si hay una votación abierta, el botón no se muestra. El wireframe muestra el botón junto a compartir; en la SPA solo se renderiza para organizador o administrador, y solo sin votación abierta.
- **Trazabilidad:** F-020. Devolución del profesor. No corresponde a una historia del PDF.
- **Alternativas descartadas:** Dos pantallas distintas (reglas de clima por un lado y política de reprogramación por el otro). Un editor solo para el rol administrador, que dejaría al organizador sin poder corregir la suya.

---

## FED-033 — Prettier y el `void` de las cargas

- **Fecha:** 2026-10-12
- **Estado:** aceptada
- **Pantallas afectadas:** ninguna. Es formato del código de la SPA.
- **Contexto:** La devolución pidió un formateador estricto (Prettier) para que el frontend no dependa de lo que tenga configurado cada editor. También preguntó por el `void` delante de funciones async en effects.
- **Decisión:** Agregar Prettier al frontend (config compartida y script de formato). Se saca el `void` de `void load()` y `void poll()`: esas funciones atrapan sus errores con `try/catch` y ninguna regla de oxlint exige marcar promesas descartadas. Los effects llaman a la función async sin prefijo, como ya hacían Explorar y el detalle.
- **Trazabilidad:** devolución del profesor. Repo `tadc-2026-frontend`.
- **Alternativas descartadas:** Dejar el formato solo a oxlint, que no formatea. Mantener `void` como marca de promesa descartada: sin una regla `no-floating-promises` activa es ruido, y el criterio quedaba mezclado entre effects.

---

## FED-034 — Formularios con react-hook-form

- **Fecha:** 2026-10-12
- **Estado:** aceptada — implementada en F-026
- **Pantallas afectadas:** formularios largos de la SPA, en primer lugar crear actividad (`activity-create.html`).
- **Contexto:** La devolución sugirió react-hook-form para no tener un `useState` por campo. Al usar refs por dentro, el componente no se vuelve a ejecutar en cada tecla, y los errores del campo se registran junto al input. Antes de F-026, crear actividad usaba estado controlado y `FormField`.
- **Decisión:** Adoptar react-hook-form en los formularios de la SPA; se implementa en F-026. Mismo criterio que FED-031 para react-query: es una decisión de toda la SPA, no de una pantalla suelta.
- **Qué implicaría adoptarla:** dependencia `react-hook-form`, `register` / `handleSubmit` en el alta, y mensajes de validación asociados al campo. Los tests de formulario pasan a interactuar con el form de la librería.
- **Trazabilidad:** devolución del profesor; F-005 y F-010 (formulario de alta); FED-015.
- **Alternativas descartadas por ahora:** Migrar solo el alta en esta pasada y dejar login y registro con `useState`.

---

## FED-035 — Alternativa manual del organizador también en la pantalla de votación

- **Fecha:** 2026-10-13
- **Estado:** aceptada — pendiente de implementación en React (F-012)
- **Pantallas afectadas:** `voting.html` (`/votings/:externalId`). `activity-detail.html` no cambia.
- **Contexto:** Pedido del equipo para la demo. El organizador ve las alternativas cuando entra a votar, y lo natural es proponer otra ahí mismo. Hoy solo puede hacerlo desde la card "Votación abierta" del detalle (FED-025), lo que lo obliga a volver al detalle y después regresar a la votación para ver la opción nueva.
- **Decisión:**
  - Debajo de la card "Alternativas Disponibles" va un bloque con el mismo formulario que la card del detalle: título "Agregar alternativa (Organizador)", texto con las fechas y el horario permitidos ("Fechas permitidas: {desde} al {hasta} ({allowedFrom} - {allowedTo} hs)."), input de fecha y hora "Fecha y horario de la alternativa", botón "Agregar alternativa" y mensaje de error si la fecha queda fuera de la política.
  - Solo lo ve el organizador de la actividad, y solo con la votación abierta. Un participante no lo ve, y con la votación finalizada no se muestra.
  - Al agregarla, la alternativa aparece en la lista con la etiqueta "Propuesta Organizador" y en los resultados parciales, sin recargar la página.
  - Estilo ámbar, igual que el bloque del detalle. En la SPA es un solo componente compartido por las dos pantallas (F-012).
  - El horario del rango (`allowedFrom`–`allowedTo`) y los días se interpretan en hora de Buenos Aires (ADR-047). El input usa la hora del navegador; se asume que el usuario está en Argentina.
  - El wireframe muestra el bloque en el caso organizador con un error de ejemplo (una fecha a las 22:00, fuera del horario 08:00–20:00 del mock).
- **Trazabilidad:** F-012 (`AgregarAlternativaManual`, casos `VotacionPagina_*`), F-013 (pantalla de votación), FED-025, FED-007; ADR-047.
- **Alternativas descartadas:**
  - Dejarlo solo en el detalle: obliga a ir y volver entre pantallas.
  - Un modal: más complejo y sin beneficio para un formulario de un solo campo (mismo criterio que FED-025).

