# Architecture Decision Records (ADR)

Registro de decisiones de arquitectura. Mantenido por la skill `architecture-designer`.

Formato: `ADR-{NNN}` — numeración secuencial, sin eliminar entradas.

---

## ADR-001 — Arquitectura en capas con puertos y adaptadores

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Contexto:** La consigna exige testabilidad sin servicios externos, reemplazo de persistencia (memoria → NoSQL) y tolerancia a fallos del proveedor de clima. Se necesita un diseño que aísle dominio e infraestructura.
- **Decisión:** Adoptar arquitectura en capas (Presentación → Aplicación → Dominio → Puertos) con adaptadores intercambiables para persistencia, clima y notificaciones.
- **Consecuencias:** Los casos de uso dependen de contratos (puertos), no de implementaciones. Entrega 1 usa memoria; entrega 2 reemplaza solo adaptadores de persistencia. Tests unitarios del dominio no requieren red ni base de datos.
- **Alternativas descartadas:** Monolito acoplado a ORM/proveedor clima — rechazado por imposibilitar tests aislados y migración NoSQL sin reescribir lógica.

---

## ADR-002 — Modelo conceptual con mapeo NoSQL por agregados

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Contexto:** Entrega 2 exige base NoSQL por requisito pedagógico. Definir esquema de motor concreto prematuramente acoplaría el diseño.
- **Decisión:** Mantener DER conceptual independiente del motor. Mapear a documentos/agregados (`activities`, `votings`, `votes`, etc.) embebiendo WeatherRule, ReschedulingPolicy y VotingOption cuando el acceso es conjunto.
- **Consecuencias:** El equipo elige producto NoSQL en implementación sin alterar este documento. Los repositorios traducen entre agregados de dominio y documentos.
- **Alternativas descartadas:** Modelo relacional como diseño principal — no alineado con entrega 2; esquema MongoDB/Cassandra fijado en arquitectura — acoplamiento prematuro.

---

## ADR-003 — Monitor de actividades como proceso automático desacoplado

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Contexto:** El pronóstico debe evaluarse periódicamente sin que un usuario tenga la app abierta (consigna PDF). El monitoreo no puede depender de requests HTTP de usuarios.
- **Decisión:** Componente **Monitor de actividades** ejecutado por un **Planificador** en segundo plano, separado del orquestador de casos de uso síncronos.
- **Consecuencias:** Requiere mecanismo de scheduling en implementación. El monitor debe ser idempotente y soportar concurrencia. Escala independiente del tráfico de UI.
- **Alternativas descartadas:** Polling iniciado solo desde frontend — no cumple requisito de observación continua; evaluación solo al consultar clima — no dispara votaciones automáticas.

---

## ADR-004 — Votaciones como entidades independientes por evento

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Contexto:** Una actividad puede reprogramarse más de una vez (`REPROGRAMADA` → `REPROGRAMADA`). Cada evento de clima desfavorable puede generar una votación distinta.
- **Decisión:** Modelar `Voting`, `VotingOption` y `Vote` como entidades/colecciones separadas de `Activity`, vinculadas por `activity_id`.
- **Consecuencias:** Historial de votaciones posible para extensiones futuras. Idempotencia del monitor debe evitar abrir dos votaciones para el mismo evento climático.
- **Alternativas descartadas:** Votación embebida única en Activity — no soporta múltiples reprogramaciones ni trazabilidad.

---

## ADR-005 — Evaluación climática en dominio con pronóstico normalizado

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Contexto:** Consigna exige testear evaluación de clima, generación de alternativas y votaciones sin servicio externo de pronóstico.
- **Decisión:** El **Evaluador climático** en dominio recibe un modelo interno normalizado (probabilidad lluvia, temperatura, viento) y aplica `WeatherRule`. El **Puerto de clima** adapta respuestas del proveedor externo; el dominio nunca conoce formatos del proveedor.
- **Consecuencias:** Tests con fixtures de pronóstico. Generador de alternativas opera sobre pronósticos ya normalizados. Cambio de proveedor afecta solo adaptador.
- **Alternativas descartadas:** Evaluación directa contra API del proveedor — imposibilita tests sin red y acopla reglas de negocio a terceros.

---

## ADR-006 — Canales de presentación agnósticos al dominio

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Contexto:** Promoción exige frontend e integración Telegram (PDF). La lógica de negocio no debe duplicarse por canal.
- **Decisión:** UI web y bot Telegram consumen los mismos casos de uso vía API. Ninguna regla de negocio en capa de presentación.
- **Consecuencias:** Dos adaptadores de presentación en implementación. Telegram puede implementarse progresivamente (entrega 2+).
- **Alternativas descartadas:** Lógica de votaciones/clima en bot o frontend — duplicación y divergencia de comportamiento.

---

## ADR-007 — Consolidación arquitectónica desde fuentes oficiales

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Contexto:** Existían plantillas vacías en `arquitecture.md` y contenido distribuido en PDF y especificación markdown.
- **Decisión:** Consolidar en `arquitecture.md` la vista arquitectónica única del proyecto, priorizando PDF ante conflictos y dejando puntos abiertos en §10 sin forzar decisiones prematuras.
- **Consecuencias:** `tacs_2026c2_especificacion.md` queda como referencia funcional detallada; este documento es la fuente para frontend-designer y futura features-writer.
- **Alternativas descartadas:** Copiar íntegramente la especificación — duplicación excesiva; decidir todos los puntos abiertos ahora — riesgo de decisiones no validadas con cátedra.

---

## ADR-008 — Identificadores internos y externos (UUID) en el DER

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Contexto:** Las entidades expuestas por la API REST (UI, Telegram) necesitan identificadores estables y no predecibles. Usar el id interno de persistencia en URLs y JSON acopla la API al motor de base y expone secuencias internas.
- **Decisión:** Toda entidad que actúa como **recurso de API** lleva `id` (PK interna, solo persistencia y FK) y `external_id` (UUID, único, inmutable, expuesto en contratos y rutas). Entidades embebidas o puramente internas (`WeatherRule`, `ReschedulingPolicy`, `WeatherObservation`, `ActivityParticipant`) usan solo `id` interno. Las FK del DER referencian `id`; la capa API traduce a/desde `external_id`.
- **Consecuencias:** Los repositorios resuelven entradas de API por `external_id`. Los diagramas y diccionario de atributos en §6 documentan qué entidades tienen doble identificador. Índice único obligatorio en `external_id` por colección expuesta.
- **Alternativas descartadas:** Exponer solo `id` interno — acoplamiento y riesgo de enumeración; generar UUID como único identificador sin separar capas — complica joins y migraciones entre motores NoSQL.
