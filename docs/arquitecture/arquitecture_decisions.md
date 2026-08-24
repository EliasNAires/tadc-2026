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
- **Estado:** aceptada *(motor concreto: ver ADR-017)*
- **Contexto:** Entrega 2 exige base NoSQL por requisito pedagógico. Definir esquema de motor concreto prematuramente acoplaría el diseño.
- **Decisión:** Mantener DER conceptual independiente del motor. Mapear a documentos/agregados (`activities`, `votings`, `votes`, etc.) embebiendo WeatherRule, ReschedulingPolicy y VotingOption cuando el acceso es conjunto.
- **Consecuencias:** Los repositorios traducen entre agregados de dominio y documentos. El producto NoSQL queda fijado en **ADR-017** (MongoDB).
- **Alternativas descartadas:** Modelo relacional como diseño principal — no alineado con entrega 2.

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

---

## ADR-009 — Identidad por teléfono sin autenticación tradicional

- **Fecha:** 2026-08-19
- **Estado:** reemplazada (ver ADR-012)
- **Contexto:** La consigna no exige registro con usuario/contraseña, pero sí identidad distinguible (RB-01). El equipo definió que la identidad del usuario es su **número de teléfono**, sin credenciales.
- **Decisión:** No hay login con contraseña. `User.phone` (formato normalizado, p. ej. E.164) es el identificador público y único del usuario. Alta implícita al primer uso. El organizador queda asociado a su teléfono al crear una actividad. La invitación a participar se hace mediante **link con `external_id` (UUID) de la actividad**; quien abre el link se identifica con su teléfono al sumarse.
- **Consecuencias:** API expone rutas por teléfono (`/users/{phone}/...`). No hay sesiones JWT/OAuth en el diseño base. Validación de ownership: solo el teléfono del organizador puede editar su actividad. `display_name` es opcional (alias visible). Rol `ADMIN` pendiente de mecanismo (p. ej. lista de teléfonos en configuración).
- **Alternativas descartadas:** Auth completa con email/contraseña — fuera de alcance central; UUID anónimo sin teléfono — no permite invitar contactos ni notificar de forma estable.

---

## ADR-012 — Perfil de User con username, phone, email e identificadores duales

- **Fecha:** 2026-08-19
- **Estado:** aceptada *(credenciales: ver ADR-016)*
- **Contexto:** ADR-009 reducía `User` a teléfono como único identificador público. Se requiere un perfil más completo y alinear `User` con ADR-008 (`id` interno + `external_id` UUID en API).
- **Decisión:** `User` persiste `id` (PK interna), `external_id` (UUID, UK, expuesto en API), `username` (UK), `phone` (UK, E.164), `email` (UK) y `admin` (boolean). Rutas de usuario usan `/users/{external_id}/...`.
- **Consecuencias:** Repositorios resuelven usuarios por `external_id` en API y por `phone`/`email`/`username` según búsqueda. Invitaciones a actividades siguen usando UUID de actividad.
- **Alternativas descartadas:** Mantener solo teléfono como ID público — inconsistente con ADR-008.

> **Nota (ADR-014):** La identificación por header `X-User-Phone` queda reemplazada por JWT con claims del usuario.  
> **Nota (ADR-016):** Se agrega `password_hash`; login por `username` + contraseña.

## ADR-010 — Stack tecnológico de implementación

- **Fecha:** 2026-08-19
- **Estado:** aceptada — versiones concretas refinadas por **ADR-018**
- **Contexto:** Tras consolidar la arquitectura lógica, el equipo cerró las tecnologías para las entregas.
- **Decisión:**
  - **Backend:** Java 21 + Spring Boot — versiones concretas en ADR-018 (API REST, dominio, adaptadores de persistencia/clima/notificaciones).
  - **Frontend:** React + Vite + shadcn/ui; servido en producción con **Nginx** (estáticos + reverse proxy hacia la API).
  - **Contenedor:** composición local reproducible (consigna entrega 1).
- **Consecuencias:** La documentación lógica (capas, puertos) se implementa sobre Spring Boot. El frontend consume la API REST; shadcn/ui como biblioteca de componentes. Nginx termina TLS y enruta `/api` al backend en despliegue.
- **Alternativas descartadas:** Stack no definido hasta entrega 2 — retrasa esqueleto entrega 1; microservicios — complejidad innecesaria para el alcance del TP.

---

## ADR-011 — Servicio único con workers vía Spring Scheduling

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Contexto:** ADR-003 separa lógicamente el monitor/planificador de las requests HTTP. El equipo decidió **un solo despliegue** Java, sin procesos worker independientes.
- **Decisión:** Monitor de actividades, cierre de votaciones y envío de notificaciones corren como **tareas programadas** (`@Scheduled` / Spring Scheduling) dentro del mismo servicio Spring Boot que expone la API. Componentes lógicos: **Monitor**, **Notificador** y resolución de reprogramación; físicamente comparten JVM y despliegue.
- **Consecuencias:** Un artefacto/container para backend en entrega 1–3. Idempotencia y locks siguen siendo necesarios (concurrencia scheduler + requests). Escala vertical inicial; separar workers en el futuro requeriría extraer schedulers a otro proceso sin cambiar dominio. Refina la implementación de ADR-003, no la reemplaza a nivel lógico.
- **Alternativas descartadas:** Worker en proceso/container separado — más operación sin beneficio en entregas iniciales; polling desde frontend — incumple monitoreo automático.

---

## ADR-013 — DER desnormalizado (opción B) para persistencia NoSQL

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Contexto:** Existían dos variantes de DER (normalizado y desnormalizado). Entrega 2 exige NoSQL; el equipo prioriza lecturas en un acceso y agregados alineados a documentos.
- **Decisión:** Adoptar **opción B — desnormalizado** (`docs/arquitecture/diagrams/der-denormalized.md`). Fusionar en `Activity`: reglas climáticas, política de reprogramación y `participants[]`. Fusionar en `Voting`: `options[]`. Mantener separados: `Vote`, `WeatherObservation`, `Notification`, `User`.
- **Consecuencias:** Seis colecciones principales. Índice multikey en `activities.participants.user_id` para consultas por usuario. Actualizaciones de participante u opción reescriben documento padre. Opción A queda como referencia histórica, no para implementación.
- **Alternativas descartadas:** DER normalizado (opción A) — más joins/lecturas compuestas sin beneficio en NoSQL documental.

---

## ADR-014 — Autenticación JWT con claims del usuario en endpoints

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Contexto:** ADR-012 identificaba al actor con header `X-User-Phone` sin token. Se requiere proteger los endpoints REST y transportar el perfil del usuario autenticado de forma estándar.
- **Decisión:** Todos los endpoints de la API (salvo rutas públicas explícitas) exigen **`Authorization: Bearer <JWT>`**. El token incluye claims del usuario: `sub` (`external_id`), `username`, `phone`, `email`, `admin` (boolean). Spring Boot valida firma/expiración (Spring Security + filtro JWT). Tras login o registro, el backend emite el JWT; el frontend lo persiste y lo envía en cada request.
- **Consecuencias:** No se usa `X-User-Phone` como mecanismo principal. Autorización de panel admin: claim `admin === true` (sin RBAC elaborado). Organizador/participante se resuelven en dominio. Workers `@Scheduled` no usan JWT. Rutas públicas: health, `POST /auth/login`, `POST /auth/register`, vista previa de invitación (`GET /activities/{external_id}/join`).
- **Alternativas descartadas:** Header plano `X-User-Phone` — sin integridad ni expiración; sesión opaca server-side — más estado en backend sin ventaja clara para SPA.

> **Nota (ADR-015):** El claim `role` queda reemplazado por `admin` booleano; login y registro son endpoints separados.

---

## ADR-015 — Flag admin en User, JWT y flujos login/registro

- **Fecha:** 2026-08-19
- **Estado:** aceptada *(credenciales de login/registro: ver ADR-016)*
- **Contexto:** Se requiere distinguir administradores para HU-14 sin implementar un sistema de autorización robusto. El registro desde la UI debe crear solo usuarios normales.
- **Decisión:**
  - Campo **`admin`** (boolean, default `false`) en documento `users`.
  - Claim JWT **`admin`** (boolean), copiado desde persistencia al emitir token.
  - **`POST /auth/register`** y **`POST /auth/login`** (públicos) emiten JWT; detalle de credenciales en **ADR-016**.
  - Promover administrador: **solo actualización directa en base de datos** (`admin: true`); no hay UI ni API para ello.
  - Endpoints admin (p. ej. `GET /admin/statistics`): rechazar si `admin !== true` en JWT.
- **Consecuencias:** Reemplaza claim `role` y pendiente §10 sobre mecanismo ADMIN. Pantallas UI separadas: login y registro.
- **Alternativas descartadas:** Rol enum `USER`/`ADMIN` en JWT — más verboso sin beneficio; registro con checkbox admin — riesgo innecesario; lista de teléfonos en config — duplica fuente de verdad respecto a la base.

---

## ADR-016 — Login con username y contraseña (hash); sin recuperación ni update de usuario

- **Fecha:** 2026-08-20
- **Estado:** aceptada
- **Contexto:** Se requiere autenticación con credenciales propias. El login por teléfono sin contraseña (ADR-015) no alcanza. No se contempla en estas entregas cambio/recuperación de contraseña ni update de perfil de usuario.
- **Decisión:**
  - **`POST /auth/login`:** body `username` + `password`. Busca usuario por `username` (UK), verifica contraseña contra **`password_hash`** persistido. Emite JWT (claims ADR-014/015: sin incluir el hash ni la contraseña en claro).
  - **`POST /auth/register`:** body `username`, `password`, `phone`, `email`. Persiste `password_hash` (nunca la contraseña en claro), `admin: false`. Emite JWT.
  - **Validación de contraseña:** longitud **mayor a 2 caracteres** (es decir, al menos 3). Sin requisitos de mayúsculas, dígitos ni símbolos.
  - Hash con algoritmo de password hashing de Spring Security (p. ej. BCrypt); el algoritmo concreto es detalle de implementación.
  - **Fuera de alcance en estas entregas:** cambio de contraseña, recuperación (“forgot password”), `PUT`/`PATCH` de usuario/perfil.
- **Consecuencias:** Reemplaza login por `phone`. Repositorio: `findByUsername`. API/UI no exponen `password_hash`. Credenciales inválidas → 401 (sin distinguir si falló username o password, o 404 de username si el equipo prefiere el criterio actual de F-002 — preferir **401** genérico).
- **Alternativas descartadas:** Login solo por teléfono — decisión previa del equipo; políticas de complejidad de password — no requeridas; flujos de recovery/update — explicitamente fuera de alcance.

---

## ADR-017 — MongoDB como base de datos NoSQL

- **Fecha:** 2026-08-20
- **Estado:** aceptada
- **Contexto:** ADR-002 y ADR-013 definen agregados documentales sin fijar el motor. Entrega 2 exige NoSQL; el equipo eligió el producto concreto.
- **Decisión:** Usar **MongoDB** como base de datos de persistencia a partir de entrega 2. Colecciones alineadas al DER desnormalizado (`users`, `activities`, `votings`, `votes`, `notifications`, `weather_observations`). `id` interno puede ser `ObjectId` (o string equivalente); `external_id` sigue siendo UUID expuesto en API. En local: servicio MongoDB en `docker-compose` junto a la app; en nube: instancia/SaaS MongoDB según despliegue (E3).
- **Consecuencias:** Adaptador Spring Data MongoDB / driver Mongo detrás de los mismos puertos que memoria (F-011). Perfil de configuración `mongodb` (o `nosql`) con URI por variables de entorno. No acoplar dominio al driver. Testcontainers Mongo recomendado para integración.
- **Alternativas descartadas:** Cassandra/DynamoDB/Couchbase — más complejidad operativa sin beneficio para el alcance del TP; dejar motor indefinido — retrasa F-011 y compose.

---

## ADR-018 — Versiones concretas de Java y Spring Boot (Java 21 LTS + Spring Boot 4.1)

- **Fecha:** 2026-08-24
- **Estado:** aceptada
- **Contexto:** ADR-010 fijó el stack (Java + Spring Boot) sin comprometer versiones mayores. Al crear el módulo `spring-boot-app` se generó el proyecto con **Spring Boot 4.1.1 + Java 26**, mientras la documentación de features indicaba "Spring Boot 3.x". Era necesario cerrar ambas versiones y alinear código y documentación antes de comenzar la implementación de features.
- **Decisión:**
  - **Java 21 (LTS).** Se descarta Java 26: es una *feature release* de ciclo corto, **no LTS**, cuyo soporte finaliza en **septiembre de 2026** — antes del cierre del TP y del despliegue en nube de la Entrega 3.
  - **Spring Boot 4.1.1.** Se mantiene la versión con la que se generó el proyecto. Spring Boot 4.1 requiere Java 17 como mínimo y es compatible hasta Java 26, por lo que **Java 21 es una combinación soportada**.
  - **Maven como herramienta de build**, con el **wrapper (`mvnw` / `mvnw.cmd`) versionado en el repo**. La versión de Maven queda fijada en `spring-boot-app/.mvn/wrapper/maven-wrapper.properties` (hoy **3.9.16**), no en el `pom.xml`: así todo el equipo y el pipeline de CI compilan con la misma versión sin instalarla a mano. Los comandos documentados usan `./mvnw` (`mvnw.cmd` en Windows), nunca `mvn` del sistema.
  - **Nombres de starters según Spring Boot 4.** La modularización de Spring Boot 4.0 renombró artefactos respecto de la serie 3.x. En este proyecto rigen los nombres nuevos: `spring-boot-starter-webmvc` (ex `-web`), `spring-boot-starter-data-mongodb`, `spring-boot-starter-mongodb`, `spring-boot-starter-security`, y los starters de test por módulo (`-webmvc-test`, `-data-mongodb-test`, `-mongodb-test`, `-security-test`) en lugar del antiguo `spring-boot-starter-test` monolítico.
- **Consecuencias:**
  - `spring-boot-app/pom.xml`: `<java.version>21</java.version>`; el `parent` permanece en `4.1.1`.
  - Todo el equipo debe usar **JDK 21** localmente; la imagen base del `Dockerfile` (F-001) y el runtime de nube (F-016) también.
  - Al buscar documentación o ejemplos, tener presente que la mayoría del material disponible asume Spring Boot 3.x: los nombres de starters y algunas APIs difieren. La referencia primaria es la documentación oficial de Spring Boot 4.1, no tutoriales de la serie 3.
  - Se actualizan las menciones de versiones en `README.md`, `docs/features/README.md`, `docs/features/e1-bootstrap-spring-boot.md`, `docs/arquitecture/arquitecture.md`, el diagrama de clases y las skills `architecture-designer` y `features-writer`.
  - Un cambio futuro de versión mayor requiere un ADR nuevo que supersede a este.
- **Alternativas descartadas:**
  - **Spring Boot 3.5 + Java 21** — coincidía con la documentación previa y cuenta con mucho más material de referencia, pero implicaba revertir el `pom.xml` ya commiteado y renunciar a la línea con soporte más largo. Sigue siendo la opción de repliegue si la escasez de material sobre Boot 4 resulta un obstáculo real durante la Entrega 1.
  - **Spring Boot 4.1 + Java 26** — estado original del `pom.xml`; descartado por el fin de soporte de Java 26 en septiembre de 2026.
  - **Java 25 (LTS)** — soporte más extenso que Java 21, pero sin beneficio concreto para el alcance del TP y obligaba a modificar la versión ya documentada en toda la planificación.
