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
- **Decisión:** Modelar `Voting`, `VotingOption` y `Vote` como entidades/colecciones separadas de `Activity`, vinculadas por `activityId`.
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
- **Decisión:** Toda entidad que actúa como **recurso de API** lleva `id` (PK interna, solo persistencia y FK) y `externalId` (UUID, único, inmutable, expuesto en contratos y rutas). Entidades embebidas o puramente internas (`WeatherRule`, `ReschedulingPolicy`, `WeatherObservation`, `ActivityParticipant`) usan solo `id` interno. Las FK del DER referencian `id`; la capa API traduce a/desde `externalId`.
- **Consecuencias:** Los repositorios resuelven entradas de API por `externalId`. Los diagramas y diccionario de atributos en §6 documentan qué entidades tienen doble identificador. Índice único obligatorio en `externalId` por colección expuesta.
- **Alternativas descartadas:** Exponer solo `id` interno — acoplamiento y riesgo de enumeración; generar UUID como único identificador sin separar capas — complica joins y migraciones entre motores NoSQL.

> **Nota (ADR-037):** `User` queda exceptuada: tiene un único `id` (UUID) generado en el dominio, sin `externalId`. El resto de las entidades mantiene el doble identificador.

---

## ADR-009 — Identidad por teléfono sin autenticación tradicional

- **Fecha:** 2026-08-19
- **Estado:** reemplazada (ver ADR-012)
- **Contexto:** La consigna no exige registro con usuario/contraseña, pero sí identidad distinguible (RB-01). El equipo definió que la identidad del usuario es su **número de teléfono**, sin credenciales.
- **Decisión:** No hay login con contraseña. `User.phone` (formato normalizado, p. ej. E.164) es el identificador público y único del usuario. Alta implícita al primer uso. El organizador queda asociado a su teléfono al crear una actividad. La invitación a participar se hace mediante **link con `externalId` (UUID) de la actividad**; quien abre el link se identifica con su teléfono al sumarse.
- **Consecuencias:** API exponía rutas por teléfono (`/api/users/{phone}/...`). No había sesiones JWT/OAuth en ese diseño reemplazado. Validación de ownership: solo el teléfono del organizador podía editar su actividad. `displayName` era opcional (alias visible). Rol `ADMIN` quedaba pendiente de mecanismo.
- **Alternativas descartadas:** Auth completa con email/contraseña — fuera de alcance central; UUID anónimo sin teléfono — no permite invitar contactos ni notificar de forma estable.

---

## ADR-012 — Perfil de User con username, phone, email e identificadores duales

- **Fecha:** 2026-08-19
- **Estado:** aceptada *(credenciales: ver ADR-016)*
- **Contexto:** ADR-009 reducía `User` a teléfono como único identificador público. Se requiere un perfil más completo y alinear `User` con ADR-008 (`id` interno + `externalId` UUID en API).
- **Decisión:** `User` persiste `id` (PK interna), `externalId` (UUID, UK, expuesto en API), `username` (UK), `phone` (UK, E.164), `email` (UK) y `admin` (boolean). Rutas de usuario usan `/api/users/{externalId}/...`.
- **Consecuencias:** Repositorios resuelven usuarios por `externalId` en API y por `phone`/`email`/`username` según búsqueda. Invitaciones a actividades siguen usando UUID de actividad.
- **Alternativas descartadas:** Mantener solo teléfono como ID público — inconsistente con ADR-008.

> **Nota (ADR-014):** La identificación por header `X-User-Phone` queda reemplazada por JWT con claims del usuario.  
> **Nota (ADR-016):** Se agrega `passwordHash`; login por `username` + contraseña.  
> **Nota (ADR-027):** El login pasa de `username` a `email` + contraseña; ADR-016 queda reemplazada en ese punto.  
> **Nota (ADR-037):** Los identificadores duales de `User` quedan reemplazados por un único `id` (UUID) generado en el dominio.  
> **Nota (ADR-038):** El flag `admin` queda reemplazado por `Role`.  
> **Nota (ADR-039):** `username` y `phone` dejan de ser únicos; `username` se deriva del email y `phone` pasa a ser opcional.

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
- **Consecuencias:** Seis colecciones principales. Índice multikey en `activities.participants.userId` para consultas por usuario. Actualizaciones de participante u opción reescriben documento padre. Opción A queda como referencia histórica, no para implementación.
- **Alternativas descartadas:** DER normalizado (opción A) — más joins/lecturas compuestas sin beneficio en NoSQL documental.

---

## ADR-014 — Autenticación JWT con claims del usuario en endpoints

- **Fecha:** 2026-08-19
- **Estado:** aceptada
- **Contexto:** ADR-012 identificaba al actor con header `X-User-Phone` sin token. Se requiere proteger los endpoints REST y transportar el perfil del usuario autenticado de forma estándar.
- **Decisión:** Todos los endpoints de la API (salvo rutas públicas explícitas) exigen **`Authorization: Bearer <JWT>`**. El token incluye claims del usuario: `sub` (`externalId`), `username`, `phone`, `email`, `admin` (boolean). Spring Boot valida la **firma** (Spring Security + filtro JWT). **Sin expiración:** ADR-022. Tras login o registro, el backend emite el JWT; el frontend lo persiste y lo envía en cada request.
- **Consecuencias:** No se usa `X-User-Phone` como mecanismo principal. Autorización de panel admin: claim `admin === true` (sin RBAC elaborado). Organizador/participante se resuelven en dominio. Workers `@Scheduled` no usan JWT. Rutas públicas: health, `POST /api/auth/login`, `POST /api/auth/register`, vista previa de invitación (`GET /api/activities/{externalId}/join`).
- **Alternativas descartadas:** Header plano `X-User-Phone` — sin integridad ni expiración; sesión opaca server-side — más estado en backend sin ventaja clara para SPA.

> **Nota (ADR-015):** El claim `role` queda reemplazado por `admin` booleano; login y registro son endpoints separados.  
> **Nota (ADR-040):** Los claims se reducen a `sub`, `role` e `iat`; `role` vuelve, ahora como enum y solo para el front.  
> **Nota (ADR-039):** La ruta pública `POST /api/auth/register` pasa a `POST /api/auth/signup`.  
> **Nota (ADR-041):** El filtro deja de rechazar tokens por su cuenta: la autorización la decide la `SecurityFilterChain`.

---

## ADR-015 — Flag admin en User, JWT y flujos login/registro

- **Fecha:** 2026-08-19
- **Estado:** reemplazada (ver ADR-038) — el flag booleano pasa a ser el enum `Role`; la promoción solo por base de datos se mantiene
- **Contexto:** Se requiere distinguir administradores para HU-14 sin implementar un sistema de autorización robusto. El registro desde la UI debe crear solo usuarios normales.
- **Decisión:**
  - Campo **`admin`** (boolean, default `false`) en documento `users`.
  - Claim JWT **`admin`** (boolean), copiado desde persistencia al emitir token.
  - **`POST /api/auth/register`** y **`POST /api/auth/login`** (públicos) emiten JWT; detalle de credenciales en **ADR-016**.
  - Promover administrador: **solo actualización directa en base de datos** (`admin: true`); no hay UI ni API para ello.
  - Endpoints admin (p. ej. `GET /api/admin/statistics`): rechazar si `admin !== true` en JWT.
- **Consecuencias:** Reemplaza claim `role` y pendiente §10 sobre mecanismo ADMIN. Pantallas UI separadas: login y registro.
- **Alternativas descartadas:** Rol enum `USER`/`ADMIN` en JWT — más verboso sin beneficio; registro con checkbox admin — riesgo innecesario; lista de teléfonos en config — duplica fuente de verdad respecto a la base.

---

## ADR-016 — Login con username y contraseña (hash); sin recuperación ni update de usuario

- **Fecha:** 2026-08-20
- **Estado:** reemplazada (ver ADR-027 y ADR-039) — el login pasa de `username` a `email` (ADR-027) y el registro pasa a `signup` con solo email y contraseña (ADR-039); el resto de la decisión (hash BCrypt, validación mínima de contraseña, alcance excluido) se mantiene
- **Contexto:** Se requiere autenticación con credenciales propias. El login por teléfono sin contraseña (ADR-015) no alcanza. No se contempla en estas entregas cambio/recuperación de contraseña ni update de perfil de usuario.
- **Decisión:**
  - **`POST /api/auth/login`:** body `username` + `password`. Busca usuario por `username` (UK), verifica contraseña contra **`passwordHash`** persistido. Emite JWT (claims ADR-014/015: sin incluir el hash ni la contraseña en claro).
  - **`POST /api/auth/register`:** body `username`, `password`, `phone`, `email`. Persiste `passwordHash` (nunca la contraseña en claro), `admin: false`. Emite JWT.
  - **Validación de contraseña:** longitud **mayor a 2 caracteres** (es decir, al menos 3). Sin requisitos de mayúsculas, dígitos ni símbolos.
  - Hash con algoritmo de password hashing de Spring Security (p. ej. BCrypt); el algoritmo concreto es detalle de implementación.
  - **Fuera de alcance en estas entregas:** cambio de contraseña, recuperación (“forgot password”), `PUT`/`PATCH` de usuario/perfil.
- **Consecuencias:** Reemplaza login por `phone`. Repositorio: `findByUsername`. API/UI no exponen `passwordHash`. Credenciales inválidas → 401 `INVALID_CREDENTIALS`, sin distinguir si falló username o password.
- **Alternativas descartadas:** Login solo por teléfono — decisión previa del equipo; políticas de complejidad de password — no requeridas; flujos de recovery/update — explicitamente fuera de alcance.

---

## ADR-017 — MongoDB como base de datos NoSQL

- **Fecha:** 2026-08-20
- **Estado:** aceptada *(versión concreta: ver ADR-025; mecanismo de arranque en dev/test: ver ADR-026)*
- **Contexto:** ADR-002 y ADR-013 definen agregados documentales sin fijar el motor. Entrega 2 exige NoSQL; el equipo eligió el producto concreto.
- **Decisión:** Usar **MongoDB** como base de datos de persistencia a partir de entrega 2. Colecciones alineadas al DER desnormalizado (`users`, `activities`, `votings`, `votes`, `notifications`, `weatherObservations`). `id` interno puede ser `ObjectId` (o string equivalente); `externalId` sigue siendo UUID expuesto en API. En local: servicio MongoDB en `docker-compose` junto a la app; en nube: instancia/SaaS MongoDB según despliegue (E3).
- **Consecuencias:** Adaptador Spring Data MongoDB / driver Mongo detrás de los mismos puertos que memoria (F-011). Perfil de configuración `mongodb` (o `nosql`) con URI por variables de entorno. No acoplar dominio al driver. Testcontainers Mongo recomendado para integración.
- **Alternativas descartadas:** Cassandra/DynamoDB/Couchbase — más complejidad operativa sin beneficio para el alcance del TP; dejar motor indefinido — retrasa F-011 y compose.

---

---

## ADR-018 — Versiones concretas de Java y Spring Boot (Java 21 LTS + Spring Boot 4.1.1)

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
  - Al buscar documentación o ejemplos, tener presente que la mayoría del material disponible asume Spring Boot 3.x: los nombres de starters y algunas APIs difieren. La referencia primaria es la documentación oficial de Spring Boot 4.1.1, no tutoriales de la serie 3.
  - Se actualizan las menciones de versiones en `README.md`, `docs/features/README.md`, `docs/features/e1-bootstrap-spring-boot.md`, `docs/arquitecture/arquitecture.md`, el diagrama de clases y las skills `architecture-designer` y `features-writer`.
  - Un cambio futuro de versión mayor requiere un ADR nuevo que supersede a este.
- **Alternativas descartadas:**
  - **Spring Boot 3.5 + Java 21** — coincidía con la documentación previa y cuenta con mucho más material de referencia, pero implicaba revertir el `pom.xml` ya commiteado y renunciar a la línea con soporte más largo. Sigue siendo la opción de repliegue si la escasez de material sobre Boot 4 resulta un obstáculo real durante la Entrega 1.
  - **Spring Boot 4.1 + Java 26** — estado original del `pom.xml`; descartado por el fin de soporte de Java 26 en septiembre de 2026.
  - **Java 25 (LTS)** — soporte más extenso que Java 21, pero sin beneficio concreto para el alcance del TP y obligaba a modificar la versión ya documentada en toda la planificación.

---

## ADR-019 — Resolución de votación: mantener, quórum absoluto, un voto con cambio, cierre configurable

- **Fecha:** 2026-08-24
- **Estado:** aceptada — rango válido de `requiredQuorum` extendido por **ADR-035**
- **Contexto:** El PDF (p. 2, objetivo) dice que según la votación la actividad se reprograma, **se mantiene** o se cancela. La HU-11 solo habla de reprogramar o cancelar por quórum. Había que fijar unidad de quórum, unicidad de voto, cambio de voto y cuándo cierra la votación. El número **018** ya estaba tomado por versiones de Java/Spring Boot.
- **Decisión:**
  - **Tres resultados:** reprogramar (alternativa con quórum), **mantener fecha original** (opción explícita `KEEP_ORIGINAL` / `source: KEEP` en `options[]` con `proposedAt` = `scheduledAt` actual), o cancelar si **ninguna** opción alcanza quórum (HU-11).
  - `requiredQuorum` es **cantidad absoluta** de votos (entero), no porcentaje. Se define en la actividad al crear y se copia a la votación al abrirla.
  - **Un voto por usuario** por votación (UK `votingId` + `userId`). **Cambio de voto permitido:** un POST posterior actualiza `optionExternalId` (no 409).
  - La votación **cierra** `votingClosesHoursBefore` horas antes de `scheduledAt`. Ese entero lo configura el organizador **al crear** la actividad. Al abrir votación: `closesAt = scheduledAt − votingClosesHoursBefore`.
- **Consecuencias:** Generador de alternativas incluye siempre la opción mantener. `VotingCloserJob` evalúa quórum absoluto. Dominio de voto: upsert. Campos en Activity (ver `data_model.md`).
- **Alternativas descartadas:** Sin quórum → mantener (chocaría HU-11 cancelar); quórum porcentual; voto inmutable; duración fija global de votación.

---

## ADR-020 — Caché clima geohash 5 / TTL 1 h; monitor cada 10 minutos

- **Fecha:** 2026-08-24
- **Estado:** aceptada
- **Contexto:** La consigna exige caché y uso responsable del API de clima, y un monitor periódico. §10 dejaba TTL, grilla y frecuencia abiertos.
- **Decisión:**
  - Clave de caché: **geohash precisión 5** (celda ≈ 5 km) + bucket horario del instante de pronóstico.
  - **TTL = 1 hora**.
  - **WeatherMonitorJob** cada **10 minutos**.
- **Consecuencias:** El puerto de clima (infra) aplica geohash y TTL; el dominio no. El monitor agrupa actividades por clave antes de consultar proveedores. Failover de 3 adapters (F-008) es independiente de esta ADR.
- **Alternativas descartadas:** TTL variable por horizonte; grilla nativa de cada proveedor (acopla la caché); monitor cada hora (demasiado laxo vs anticipación de alerta).

---

## ADR-021 — Naming camelCase: Jackson y persistencia (default)

- **Fecha:** 2026-08-24
- **Estado:** aceptada
- **Contexto:** Convenía un solo naming en API, DTOs Java, documentos Mongo y DER, el que ya traen Jackson y Spring Data Mongo por defecto.
- **Decisión:**
  - **camelCase en todos lados:** request/response HTTP, DTOs de `api`, campos de dominio persistidos y documentos Mongo (`externalId`, `scheduledAt`, `passwordHash`, `organizerId`). Colección de observaciones: `weatherObservations`.
  - Usar **Jackson** vía `spring-boot-starter-webmvc` (`HttpMessageConverter` JSON por defecto). No Gson ni JSON-B.
  - **No** configurar `PropertyNamingStrategies.SNAKE_CASE`. No hace falta `@JsonProperty` / `@Field` solo para renombrar.
  - Claims JWT registrados (`sub`, `iat`, `exp`) no se camelCasean.
  - Errores: `{ "code", "message" }`.
  - La API sigue **sin exponer** `id` interno; traduce a/desde `externalId`. Eso no es un cambio de naming.
- **Consecuencias:** Un mismo nombre de campo en OpenAPI, frontend y Mongo. El adaptador de persistencia no mapea snake ↔ camel.
- **Alternativas descartadas:** snake_case en Mongo y camelCase en API (traducción extra); `SNAKE_CASE` global en Jackson.

---

## ADR-022 — JWT sin expiración

- **Fecha:** 2026-08-24
- **Estado:** aceptada
- **Contexto:** ADR-014 no fijaba TTL. Para el alcance del TP (SPA + Telegram, sin refresh) un token que caduca obliga a re-login y a configurar TTL/refresh sin requisito de consigna.
- **Decisión:** El JWT **no expira**. Al emitir: incluir `iat`; **no** incluir `exp`. El filtro valida firma (y claims requeridos); **no** rechaza por tiempo. No hay refresh token ni logout server-side (el cliente descarta el token en “Salir”).
- **Consecuencias:** Un token robado vale hasta cambiar el secreto de firma. Aceptable para el TP. Configurar el decoder de Spring Security para **no** exigir `exp` (p. ej. desactivar `JwtTimestampValidator` o equivalente).
- **Alternativas descartadas:** TTL corto + refresh — fuera de alcance (F-002 ya excluye refresh); `exp` lejano (años) — sigue habiendo caducidad artificial.

> **Nota (ADR-041):** La revocación deja de depender solo del secreto: el filtro consulta el repositorio en cada request, así que un usuario borrado invalida sus tokens.

---

## ADR-023 — Prefijo `/api` para endpoints funcionales

- **Fecha:** 2026-08-24
- **Estado:** aceptada
- **Contexto:** La SPA React y la API Spring Boot compartirán dominio detrás de Nginx. Existían contratos mezclados con y sin `/api`, lo que generaba ambigüedad en controllers, OpenAPI, frontend y reglas del reverse proxy.
- **Decisión:** Todos los endpoints funcionales del backend usan el prefijo **`/api`**: autenticación, actividades, usuarios, votaciones, notificaciones, administración y Telegram. No se agrega versión (`/v1`) durante el TP. Quedan fuera únicamente los endpoints técnicos `GET /actuator/**` y la documentación de desarrollo `/man/**`.
- **Consecuencias:** Nginx puede enviar `/api/**` al backend y servir la SPA en `/`. Los contratos, tests MockMvc, OpenAPI y clientes deben usar siempre las rutas completas. Una ruta funcional sin `/api` se considera incorrecta.
- **Alternativas descartadas:** rutas funcionales en la raíz — colisionan con React Router; subdominio `api.plancast...` — agrega configuración innecesaria para el alcance del TP; `/api/v1` — no hay más de una versión pública durante las entregas.

---

## ADR-024 — Transición automática PROPUESTA a CONFIRMADA por cupo mínimo

- **Fecha:** 2026-08-24
- **Estado:** aceptada
- **Contexto:** La consigna no define formalmente qué evento transforma una actividad de `PROPUESTA` a `CONFIRMADA`. Se requiere una regla de negocio clara para este cambio de estado y para la inicialización al crear la actividad, manteniendo la consistencia con el mínimo de participantes.
- **Decisión:**
  - Una actividad pasa automáticamente a `CONFIRMADA` cuando la cantidad de participantes inscritos (`participantsCount`) es mayor o igual a `minParticipants`.
  - Si un participante se da de baja y el conteo cae por debajo de `minParticipants`, el estado de la actividad regresa automáticamente a `PROPUESTA`.
  - Al crearse la actividad, dado que el organizador es automáticamente el primer participante, si `minParticipants == 1` se crea en estado `CONFIRMADA`. Si `minParticipants > 1`, se crea en `PROPUESTA`.
- **Consecuencias:** El monitor de clima solo necesita procesar actividades en estado `CONFIRMADA` o `REPROGRAMADA`. Se deben actualizar las especificaciones de las features F-005 (Crear actividad) y F-007 (Participantes) para reflejar esta lógica y agregar casos de uso (GWT) de prueba.
- **Alternativas descartadas:** Confirmación manual por el organizador exclusivamente (descartada para maximizar la automatización del flujo); confirmación automática solo al inicio del monitoreo.

---

## ADR-025 — Versión concreta de MongoDB: 7.0

- **Fecha:** 2026-08-24
- **Estado:** aceptada
- **Contexto:** ADR-017 fijó MongoDB como motor NoSQL sin comprometer una versión concreta. Al configurar el entorno local (`compose.yaml`) era necesario fijar el tag de imagen.
- **Decisión:** Usar **MongoDB 7.0** en todos los entornos (dev, test, y como referencia para E3), por ser la última versión estable con compatibilidad amplia sobre las distribuciones de Linux vigentes. Se fija como tag de imagen `mongo:7.0` en `compose.yaml` (F-011/ADR-026).
- **Consecuencias:** El driver de Mongo (Spring Data MongoDB) y cualquier uso de agregaciones (ver ADR-028) deben ser compatibles con features de MongoDB 7.0. En despliegue a nube (E3), si se usa un servicio administrado, elegir la oferta que soporte la versión 7.0.
- **Alternativas descartadas:** MongoDB 8.0 — el equipo prioriza la versión con mayor tiempo de estabilidad probada sobre Linux por sobre la última release; MongoDB 6.0 — versión anterior sin necesidad de quedarse por detrás dado que 7.0 ya es estable.

---

## ADR-026 — `spring-boot-docker-compose` para levantar MongoDB en dev/test

- **Fecha:** 2026-08-24
- **Estado:** aceptada
- **Contexto:** ADR-017 definía "servicio MongoDB en `docker-compose` junto a la app" en local, sin fijar el mecanismo concreto de arranque. Se busca que levantar el entorno de desarrollo y de tests no requiera pasos manuales (`docker compose up` aparte) ni configurar la URI de conexión a mano.
- **Decisión:** Agregar la dependencia **`spring-boot-docker-compose`** (`scope=runtime`, `optional=true`) al `pom.xml` del módulo `spring-boot-app`, junto con un `compose.yaml` en la raíz del módulo que define el servicio `mongo` (imagen `mongo:7.0`, ver ADR-025). Spring Boot detecta el archivo automáticamente al ejecutar la app o los tests, levanta el contenedor e inyecta las propiedades de conexión sin configuración manual. En `application-dev.properties`: `spring.docker.compose.lifecycle-management=start-and-stop` (arranca y detiene el contenedor junto con la app). En `application-prod.properties`: `spring.docker.compose.enabled=false` (producción usa la instancia/SaaS MongoDB real de ADR-017, nunca un contenedor efímero).
- **Consecuencias:** Un desarrollador solo necesita correr `./mvnw spring-boot:run` (perfil `dev`) o los tests; el contenedor de Mongo se levanta y se apaga solo. No hace falta documentar una URI manual para desarrollo local. El perfil `prod` no depende de Docker Compose en absoluto.
- **Alternativas descartadas:** `docker compose up` manual antes de levantar la app — un paso extra que además hay que recordar detener; Testcontainers como único mecanismo — cubre bien los tests de integración pero no resuelve el arranque para `spring-boot:run` en desarrollo interactivo.

---

## ADR-027 — Login por email + contraseña, esquema simple sin verificación ni CSRF (reemplaza ADR-016 en el campo de login)

- **Fecha:** 2026-08-24
- **Estado:** aceptada
- **Contexto:** ADR-016 fijaba el login por `username` + contraseña. El equipo decidió simplificar hacia `email` + contraseña como credencial de login, reafirmando además que el objetivo del TP no es tener un esquema de autenticación robusto, sino uno funcional y sencillo de mantener durante el desarrollo.
- **Decisión:**
  - **`POST /api/auth/login`:** body `email` + `password` (en lugar de `username`). Busca el usuario por `email` (UK, ya definido en ADR-012), verifica la contraseña contra `passwordHash`. Emite JWT con los mismos claims de ADR-014 (incluye `username` como dato de perfil, aunque deje de usarse para autenticar).
  - Se mantiene **Spring Security + JWT** (ADR-014) como mecanismo de autenticación, por ser la opción que mejor escala para una API stateless: no hay sesión ni estado de login guardado en el servidor, cualquier instancia puede validar el token de forma independiente.
  - El esquema se mantiene deliberadamente simple: **sin confirmación de email** (el usuario queda activo apenas se registra), **sin protección CSRF** (`http.csrf(csrf -> csrf.disable())` en la configuración de Spring Security, válido porque la API es *stateless*, sin cookies de sesión, y se autentica con `Authorization: Bearer <JWT>`), y sin ninguna otra medida adicional (rate limiting, bloqueo de cuenta, 2FA, etc.) que agregue fricción al desarrollo del TP.
  - El resto de ADR-016 se mantiene sin cambios: hash de contraseña (BCrypt vía Spring Security), validación mínima (contraseña de más de 2 caracteres), y alcance excluido (sin cambio/recuperación de contraseña, sin `PUT`/`PATCH` de usuario).
- **Consecuencias:** Repositorio de login pasa de `findByUsername` a `findByEmail`. `POST /api/auth/register` no cambia su body (sigue pidiendo `username`, `password`, `phone`, `email`); `username` queda como dato de perfil, no como credencial de login. Credenciales inválidas siguen respondiendo 401 `INVALID_CREDENTIALS` sin distinguir cuál campo falló.
- **Alternativas descartadas:** Mantener `username` como login (ADR-016 original) — descartado para simplificar el flujo de login desde la UI; agregar confirmación de email o protección CSRF — fuera de alcance porque el objetivo del TP no es la robustez del esquema de autenticación, y ambas medidas agregan fricción de desarrollo sin requisito de consigna que las exija.

> **Nota (ADR-039):** El registro deja de pedir `username` y `phone`: pasa a `POST /api/auth/signup` con solo `email` y `password`, y `username` se deriva del email.

---

## ADR-028 — Server side liviano y consultas por agregación para maximizar throughput

- **Fecha:** 2026-08-24
- **Estado:** aceptada
- **Contexto:** Para escalar el proyecto horizontalmente sin fricción, el equipo definió un criterio general de diseño para el backend y el acceso a datos, más allá de las decisiones puntuales ya tomadas (JWT sin sesión en ADR-014/022, caché de clima en ADR-020).
- **Decisión:**
  - El servidor Spring Boot se mantiene **stateless** entre requests: sin sesión HTTP, sin estado de negocio en memoria de proceso más allá de la caché de clima ya definida (ADR-020). Esto permite agregar instancias detrás de un balanceador sin sticky sessions.
  - Las consultas que combinan, filtran o agregan datos (listados con filtros compuestos, estadísticas de administración, reportes) se resuelven con el **Aggregation Framework de MongoDB** (`$match`, `$group`, `$lookup`, `$project`, etc.) ejecutado en el motor de base, en lugar de traer documentos crudos a la aplicación y procesarlos en Java.
  - El código de aplicación (casos de uso, controllers) se mantiene lo más liviano posible: transformación de DTOs y orquestación, sin lógica de cómputo pesado sobre colecciones completas en el proceso Java.
- **Consecuencias:** Los repositorios Spring Data MongoDB exponen métodos de agregación (`AggregationOperation` / `MongoTemplate.aggregate`) para las consultas compuestas. Se reduce el tráfico de red entre la app y la base (la base filtra/agrupa antes de devolver resultados) y la carga de CPU en el proceso Java. Facilita escalar horizontalmente agregando réplicas del backend sin coordinar estado compartido.
- **Alternativas descartadas:** Traer documentos completos y agregarlos en Java (más tráfico de red y CPU en la aplicación, no escala bien); mantener estado de sesión o cachés de negocio en memoria del proceso (rompe el escalado horizontal sin sticky sessions).

---

## ADR-029 — Objetos por capa: DTO, Command, dominio y mappers

- **Fecha:** 2026-08-25
- **Estado:** aceptada
- **Contexto:** ADR-001 fija capas y puertos; el diagrama de clases propone `*Request`/`*Response`, `*Command` y agregados con value objects, pero faltaba una regla explícita de **qué tipo va en cada paquete** y **cuánto mapeo** exige el TP. El equipo preguntó si tantos mappers no vuelven el código demasiado pesado.
- **Decisión:**
  - **Cuatro fronteras de objetos** (de afuera hacia adentro):
    1. **`api` — DTOs HTTP** (`*Request`, `*Response`): solo contrato REST/OpenAPI; camelCase (ADR-021); nunca `id` interno ni `passwordHash`; Jackson los serializa. Validación de formato (`@Valid`, Bean Validation).
    2. **`application` — Commands / Queries** (`CreateActivityCommand`, `ActivityFilters`, …): entrada de casos de uso; primitivos/records; sin anotaciones Spring Web ni Mongo. El controller traduce `Request` → `Command` (mapper fino o factory estática).
    3. **`domain` — Agregados + value objects** (`Activity`, `User`, `Location`, `WeatherRule`, …): reglas de negocio; IDs tipados (`UserId`, `ActivityId`); embebidos según DER-B (ADR-013). **Sin** dependencias de framework.
    4. **`infrastructure` — Documentos de persistencia + mappers** (`ActivityDocument`, `UserDocument`, `ActivityDocumentMapper`): traducen **agregado ↔ documento** Mongo/memoria (ADR-002). El dominio no conoce `@Document` ni `ObjectId`.
  - **Integraciones externas** (clima, Telegram): DTO del proveedor solo en infra; el adaptador normaliza a `Forecast` / VOs de dominio (ADR-005). No propagar JSON del vendor al dominio ni a la API.
  - **Salida HTTP:** el controller (o un `*ResponseMapper` en `api`) convierte agregado/resultado de aplicación → `*Response`; expone `externalId`, oculta `id`.
  - **¿Es demasiado pesado?** No si se acota **dónde** hace falta mapper:
    - **Obligatorio:** persistencia (dominio ↔ documento) y API pública (dominio ↔ Response; nunca devolver entidad de dominio cruda).
    - **Recomendado en escrituras:** `Request` → `Command` → factory/método de dominio (p. ej. crear actividad, registrar voto).
    - **Opcional / liviano en lecturas simples:** el servicio puede devolver un read model o el controller mapea campos a mano si son pocos; no hace falta un `Command` por cada GET.
    - **Evitar:** una clase `Mapper` por cada campo; agrupar por agregado (`ActivityMapper`, `UserMapper`) o usar **MapStruct** (compile-time) para reducir boilerplate. **Records** de Java para DTOs, Commands y VOs inmutables.
  - **Paquetes sugeridos** (dentro de `spring-boot-app`):
    - `…api.controller`, `…api.dto.request`, `…api.dto.response`, `…api.mapper` (opcional)
    - `…application.service`, `…application.command`, `…application.query`
    - `…domain.model`, `…domain.service`, `…domain.port`
    - `…infrastructure.persistence.document`, `…infrastructure.persistence.mapper`, `…infrastructure.persistence.memory|mongo`
- **Consecuencias:** Tests de dominio usan agregados/VOs sin levantar HTTP ni Mongo. Cambiar contrato REST no obliga a tocar reglas de negocio. Cambiar Mongo (ADR-017) solo toca infra. El costo extra es código de mapeo acotado; MapStruct o mappers por agregado lo mantienen manejable en un TP de este tamaño.
- **Alternativas descartadas:** Un solo modelo “Entity” anotado con JPA/Mongo usado en API y dominio — acopla capas y rompe ADR-001/002; exponer agregados de dominio como JSON — filtra `passwordHash`/`id` y acopla OpenAPI al dominio; eliminar Commands y pasar DTOs al dominio — el dominio dependería de la forma HTTP.

---

## ADR-030 — Empate en votación con quórum: cancelar la actividad

- **Fecha:** 2026-08-25
- **Estado:** aceptada
- **Contexto:** ADR-019 define quórum absoluto y salidas reprogramar / mantener / cancelar, pero §10 dejaba abierto el desempate cuando dos o más opciones empatan en votos y todas alcanzan `requiredQuorum`.
- **Decisión:** Si al cerrar la votación hay **empate** entre dos o más opciones que alcanzan quórum (misma cantidad de votos, todas ≥ `requiredQuorum`), **no hay ganador**: la actividad pasa a `CANCELADA` y se notifica a los participantes. El mismo resultado aplica si empatan KEEP y una alternativa, o dos alternativas.
- **Consecuencias:** `VotingCloserJob` / dominio de quórum deben detectar empate tras filtrar opciones con quórum; `winnerOptionExternalId` queda `null`. F-013 incorpora el caso GWT de empate. No se usa desempate por organizador ni por orden de llegada.
- **Alternativas descartadas:** Gana la opción KEEP en empate; gana la alternativa más temprana; desempate manual del organizador — descarta claridad y automatización del cierre.

---

## ADR-031 — Plazos join/leave configurables y cancelación manual del organizador

- **Fecha:** 2026-08-25
- **Estado:** aceptada
- **Contexto:** §10 dejaba abiertos el plazo para sumarse/bajarse y si el organizador puede cancelar manualmente.
- **Decisión:**
  - En `Activity` se agregan atributos configurables al crear (enteros &gt; 0, horas antes de `scheduledAt`):
    - **`joinClosesHoursBefore`:** no se aceptan nuevos joins si `now ≥ scheduledAt − joinClosesHoursBefore`.
    - **`leaveClosesHoursBefore`:** no se aceptan bajas si `now ≥ scheduledAt − leaveClosesHoursBefore`.
  - El **organizador puede cancelar manualmente** la actividad (`CANCELADA`) solo si `now < scheduledAt − leaveClosesHoursBefore` (misma ventana que el leave). Pasado ese instante → rechazar (409/400 según catálogo).
  - Cancelación manual notifica a participantes (F-014).
- **Consecuencias:** F-005 exige los nuevos campos en `POST /api/activities`; F-007 valida plazos en join/leave; endpoint de cancelación del organizador (p. ej. `POST /api/activities/{externalId}/cancel`). DER y OpenAPI actualizados.
- **Alternativas descartadas:** plazos globales fijos en configuración de app; cancelación libre hasta `scheduledAt`; sin cancelación manual (solo por votación).

---

## ADR-032 — Inicio del monitoreo climático según `warningAnticipation`

- **Fecha:** 2026-08-25
- **Estado:** aceptada
- **Contexto:** §10 preguntaba cuándo el monitor empieza a observar una actividad respecto de `scheduledAt`. Ya existía `warningAnticipation` (HU-03) como anticipación de alerta por clima desfavorable.
- **Decisión:** El `WeatherMonitorJob` (cada 10 min, ADR-020) **solo evalúa** actividades en `CONFIRMADA` o `REPROGRAMADA` cuyo instante actual esté dentro de la ventana de alerta: `now ≥ scheduledAt − warningAnticipation` y aún no haya pasado el inicio relevante de la actividad. Antes de esa ventana el job **no** consulta clima ni abre votación para esa actividad. El organizador configura `warningAnticipation` al crear (F-005).
- **Consecuencias:** Cierra el pendiente de “inicio del monitoreo”. F-012 filtra candidatas por estado + ventana. No se introduce un segundo atributo de “fecha de inicio de monitor”.
- **Alternativas descartadas:** monitorear desde la creación/confirmación sin anticipación; horizonte fijo global (p. ej. siempre 48 h).

---

## ADR-033 — Canales de notificación: UI in-app y Telegram

- **Fecha:** 2026-08-25
- **Estado:** aceptada
- **Contexto:** §10 Notificaciones dejaba abiertos los canales de entrega. El mock frontend ya incluye la pantalla de notificaciones (`notifications.html` / FED-016).
- **Decisión:**
  - Canales de entrega: **(1) UI in-app** (bandeja `GET /api/users/me/notifications`, F-014) y **(2) Telegram** (adaptador `TelegramNotificationChannel`, F-018 / ADR-006).
  - Sin email ni push móvil en el alcance del TP.
  - Persistencia: documento `Notification` por usuario/evento; lectura en UI; `sentAt` para confirmación de envío al canal externo (Telegram). In-app se considera entregada al persistir (o al marcar entrega inmediata del job).
- **Consecuencias:** Puerto `NotificationChannel` con al menos `InAppChannel` (E2) y `TelegramChannel` (E3). F-014 deja de tratar Telegram como “fuera de arquitectura”.
- **Alternativas descartadas:** solo UI; solo Telegram; email como canal primario.

---

## ADR-034 — Coordenadas obligatorias en el alta de actividad

- **Fecha:** 2026-08-25
- **Estado:** aceptada
- **Contexto:** §10 planteaba geocodificar si solo había `locationName`. El alta con mapa ya produce lat/lng.
- **Decisión:** `latitude` y `longitude` son **obligatorias** en `POST /api/activities`. No se admite actividad solo con `locationName`. La ubicación en UI se resuelve siempre a coordenadas (mapa / geocodificación en el cliente o al armar el body); el backend valida presencia y rango de coords y consulta clima solo por lat/lng.
- **Consecuencias:** Elimina geocoder server-side obligatorio y el pendiente de §10 Caché. F-005/F-008 asumen coords siempre presentes. `locationName` sigue siendo el rótulo legible.
- **Alternativas descartadas:** geocodificar en backend desde `locationName` cuando falten coords; permitir alta sin coordenadas.

---

## ADR-035 — Rango válido de `requiredQuorum` respecto a la capacidad de la actividad

- **Fecha:** 2026-08-29
- **Estado:** aceptada — extiende ADR-019 (no la reemplaza)
- **Contexto:** ADR-019 fija `requiredQuorum` como cantidad absoluta de votos, configurada al crear la actividad, pero no acota su valor respecto a `minParticipants`/`maxParticipants`. Sin este límite se puede crear una actividad con `requiredQuorum` inalcanzable (mayor a `maxParticipants`, ninguna votación podría cerrar con ganador) o trivial (menor a `minParticipants`, siempre alcanzado apenas se llega al mínimo de participantes). La especificación funcional deja el quórum como decisión abierta del equipo (`tacs_2026c2_especificacion.md`, líneas 192 y 1041–1042: *"la definición exacta de quórum mínimo... no está especificada en la consigna y deberá definirse como decisión funcional del equipo"*), no hay conflicto con el PDF.
- **Decisión:** Al crear la actividad, `requiredQuorum` debe cumplir `minParticipants ≤ requiredQuorum ≤ maxParticipants` (**inclusive en ambos extremos**). Fuera de ese rango, `POST /api/activities` responde 400 (`VALIDATION_ERROR`). El organizador cuenta como participante para este rango igual que para capacidad y votaciones (ADR-013 / ya vigente). No se revalida en tiempo de votación: el rango se fija una sola vez, al crear la actividad (igual que el resto de los plazos de ADR-019/ADR-031).
- **Consecuencias:** F-005 (`CreateActivity`) agrega esta validación junto a la de `maxParticipants ≥ minParticipants`. No afecta el cierre de votación (`VotingCloserJob`, F-013) ni el DER — `requiredQuorum` sigue siendo el mismo entero copiado de `Activity` a `Voting` al abrir. No aplica a actividades ya existentes creadas antes de esta ADR (no hay migración retroactiva en el alcance del TP).
- **Alternativas descartadas:** dejar el rango sin acotar (riesgo de quórum inalcanzable o trivial, ya observado en revisión de F-006); acotar solo el límite superior (`≤ maxParticipants`) sin piso inferior — se descarta porque un quórum menor a `minParticipants` no cumple ningún propósito de validación real, siempre se cumple apenas la actividad pasa a `CONFIRMADA`; revalidar el rango dinámicamente si cambia `participantsCount` — se descarta porque `minParticipants`/`maxParticipants` son fijos desde la creación (no hay edición parcial en el alcance de F-005) y agregaría complejidad sin beneficio.

---

## ADR-036 — Catálogo cerrado de `activityType`

- **Fecha:** 2026-08-29
- **Estado:** aceptada
- **Contexto:** La consigna (§3.1) fija un catálogo concreto al describir el alta de actividad: *"tipo de actividad: al aire libre / techada / mixta"*. `data_model.md` documentaba `activityType` como string libre con ejemplos distintos (`outdoor`, `running`, `mixed`), y el código (`Activity.activityType`, `CreateActivityRequest.activityType`) es un `String` sin validar — contradice la consigna, no una decisión de equipo ya tomada, y salió a la luz en la revisión de F-006/Explorar (filtro case-sensitive sobre texto libre).
- **Decisión:**
  - `activityType` pasa a ser un **catálogo cerrado**, con estos tres valores canónicos al cierre de esta ADR: **`AIRE_LIBRE`**, **`TECHADA`**, **`MIXTA`**. Se eligen en español mayúsculas por consistencia con el enum ya establecido `ActivityStatus` (`PROPUESTA`, `CONFIRMADA`, ...) del mismo agregado `Activity` — no `OUTDOOR`/`INDOOR`/`MIXED` en inglés, que introduciría una segunda convención de nombres dentro del mismo documento.
  - `POST /api/activities` valida `activityType` contra el catálogo; valor fuera del catálogo → 400 (`VALIDATION_ERROR`).
  - `GET /api/activities` (búsqueda, F-006) sigue comparando `activityType` de forma exacta (ya definido en F-006), ahora sobre un dominio de valores finito y conocido — deja de ser relevante la sensibilidad a mayúsculas/minúsculas porque el cliente ofrece los valores válidos (dropdown), no texto libre.
  - **Extensible sin romper compatibilidad:** agregar un valor nuevo al catálogo (p. ej. si más adelante se necesita una categoría adicional) es una whitelist ampliable en el validador — no requiere migración de datos porque se persiste como string plano, no como tipo enumerado a nivel de motor. Actividades ya creadas con valores previos al cierre de esta ADR no se migran retroactivamente (fuera de alcance del TP).
- **Consecuencias:** `data_model.md` y este documento se actualizan. F-005 (creación) agrega validación + CA + error 400. F-006 (búsqueda) aclara que el filtro opera sobre el catálogo. Frontend (F-010): `<select>` en vez de texto libre en creación y en el filtro de Explorar — el wireframe (`activity-create.html`) ya tenía esto bien resuelto con estas mismas 3 categorías (en español legible), el desvío estaba solo en `data_model.md` y en el código React.
- **Alternativas descartadas:** mantener `activityType` como string libre (contradice la consigna, ya generó una divergencia real entre mock y código); usar códigos en inglés (`OUTDOOR`/`INDOOR`/`MIXED`) — se descarta por consistencia de nomenclatura con `ActivityStatus`; validar solo en frontend sin validar en backend — se descarta porque el backend es la fuente de verdad y la API queda abierta a valores inválidos vía llamadas directas.

---

## ADR-037 — Identidad única `UUID` en `User`, generada en el dominio

- **Fecha:** 2026-08-29
- **Estado:** aceptada
- **Contexto:** ADR-008 y ADR-012 dan a `User` un `id` interno de persistencia más un `externalId` (UUID) expuesto en la API. Ese esquema se rompe cuando el identificador viaja en el claim `sub` del JWT: si el id lo genera la base, cambia de forma al cambiar de adaptador (repo en memoria ↔ MongoDB) y los tokens ya emitidos dejan de resolverse. Además, mantener dos identificadores en la única entidad que no tiene rutas propias (`/api/users/me`, no `/api/users/{id}`) agrega ambigüedad sin beneficio.
- **Decisión:** `User` tiene un **único identificador** `id` de tipo `UUID`, **generado en el constructor del dominio** (`UUID.randomUUID()`), nunca por la base. Se elimina el campo `externalId` de `User`. En MongoDB ese UUID es el `_id` del documento (`spring.mongodb.representation.uuid=standard`). El puerto `UserRepository` expone `findById(UUID)`; se elimina `findByExternalId`. En la API, el usuario se serializa con la clave `id`.
- **Consecuencias:** Excepción explícita a ADR-008 y ADR-012: solo `User` unifica; `Activity`, `Voting`, `Vote` y `Notification` conservan `id` interno + `externalId`. Las FK que apuntan a usuario (`Activity.organizerId`, `ActivityParticipant.userId`, `Vote.userId`, `Notification.userId`) pasan de `string` a `UUID`. En Mongo desaparece el índice único de `users.externalId` (el `_id` ya lo garantiza) y el tipo BSON de esas FK cambia, así que la colección `users` previa de desarrollo se descarta: no hay migración.
- **Alternativas descartadas:** Mantener el doble identificador y poner el `externalId` en el `sub` — deja un id interno que nadie usa y sigue acoplado al motor; generar el id en la base y traducirlo en la capa API — rompe los tokens emitidos al cambiar de adaptador, que es justo lo que se quiere evitar.

---

## ADR-038 — Enum `Role` en lugar del flag booleano `admin`

- **Fecha:** 2026-08-29
- **Estado:** aceptada *(reemplaza a ADR-015 en el campo del rol)*
- **Contexto:** ADR-015 modeló la distinción de administradores como un booleano `admin` en `User` y en el JWT, descartando en su momento un enum por “más verboso sin beneficio”. Con Spring Security de por medio el booleano obliga a traducir a authorities en cada punto de uso, y no deja lugar para un tercer rol sin volver a cambiar el modelo.
- **Decisión:** `User.role` de tipo `Role { USER, ADMIN }`, con `USER` por defecto en el alta. La authority de Spring Security se deriva como `ROLE_ + role.name()`, que es lo que compara `hasRole("ADMIN")` en `SecurityConfig`. La promoción a `ADMIN` sigue siendo **solo por actualización directa en base**, sin UI ni API.
- **Consecuencias:** Reemplaza el campo `admin` en el documento `users`, en el JWT (ver ADR-040) y en las respuestas de API (`user.role`). Los endpoints `/api/admin/**` siguen respondiendo 403 `ADMIN_REQUIRED` a quien no tenga el rol.
- **Alternativas descartadas:** Mantener el booleano — no expresa el dominio y obliga a traducirlo en cada uso; RBAC con permisos finos — fuera de alcance del TP.

---

## ADR-039 — Signup con email y contraseña únicamente; `username` derivado del email

- **Fecha:** 2026-08-29
- **Estado:** aceptada *(reemplaza a ADR-016 y ADR-027 en el campo del registro)*
- **Contexto:** ADR-027 dejó el login por `email` pero mantuvo el registro pidiendo `username`, `password`, `phone` y `email`. Pedir cuatro datos para crear una cuenta es mala UX, y `username` y `phone` quedaban como campos únicos que nadie usa para autenticar.
- **Decisión:**
  - El endpoint se renombra a **`POST /api/auth/signup`** (antes `register`); el body es **solo** `{ email, password }`.
  - `email` es obligatorio, único y se normaliza con `trim().toLowerCase()` antes de guardar y de buscar, para que la unicidad no dependa del casing.
  - **Sin validación de formato de email**: la validación real de un email es mandar un mail de confirmación, cosa que este TP no hace (ADR-027), y un regex solo produce falsos negativos.
  - `username` se **deriva** de la parte del email anterior a la `@`. Es un valor de display: no se valida, no se chequea unicidad y no identifica a nadie.
  - `phone` pasa a ser **opcional** y deja de ser único.
  - Se mantiene la validación de contraseña de ADR-016 (longitud > 2) y el hash BCrypt.
  - `UserRepository` deja de exponer `findByUsername`, `existsByUsername` y `existsByPhone`: mientras existan, se los usa como si identificaran a un usuario, y con usernames repetidos eso es un bug latente.
- **Consecuencias:** `USER_ALREADY_EXISTS` (409) queda restringido a email duplicado, con el mensaje “Este email ya está registrado.”. En Mongo desaparecen los índices únicos de `users.username` y `users.phone`. La respuesta de auth pasa a `{ token, tokenType, user: { id, username, email, role } }`. La pantalla de registro del front pide solo email y contraseña. Un endpoint de perfil futuro podrá editar `username` y completar `phone`.
- **Alternativas descartadas:** Seguir pidiendo `username` y `phone` en el alta — fricción sin requisito de consigna; validar el formato del email con regex — falsos negativos sin ganancia real; garantizar unicidad del username derivado — obliga a sufijos automáticos para un campo puramente estético.

---

## ADR-040 — Claims mínimos en el JWT: `sub`, `role`, `iat`

- **Fecha:** 2026-08-29
- **Estado:** aceptada *(reemplaza a ADR-014 y ADR-015 en el campo de los claims)*
- **Contexto:** ADR-014 metía en el token `sub`, `username`, `phone`, `email` y `admin`. Son datos de perfil duplicados: quedan congelados en el token, engordan cada request y tientan a que el backend los lea en lugar de ir a la fuente de verdad.
- **Decisión:** El JWT lleva únicamente **`sub`** (el `UUID` de `User`, ADR-037), **`role`** y **`iat`**. Se eliminan `username`, `phone`, `email` y `admin`. El claim `role` viaja **para el front**, que decide qué renderizar sin pegarle a la API; **el backend no lo lee**: las authorities se resuelven siempre desde el repositorio (ADR-041). Se mantiene ADR-022: sin `exp`.
- **Consecuencias:** Un cambio de rol en base tiene efecto inmediato sin reemitir el token. Los datos de perfil se obtienen de la API, no del token. Queda un comentario en `JwtTokenProvider` advirtiendo que `role` no debe leerse del lado del servidor.
- **Alternativas descartadas:** Mantener el perfil completo en los claims — datos rancios y superficie innecesaria; no mandar `role` en absoluto — obligaría al front a una request extra solo para saber si mostrar el panel admin.

---

## ADR-041 — Resolución de identidad y revocación vía `UserDetailsService`

- **Fecha:** 2026-08-29
- **Estado:** aceptada
- **Contexto:** ADR-022 decidió que el token no expira, con la consecuencia asumida de que “un token robado vale hasta cambiar el secreto de firma”. No había ningún otro mecanismo de revocación. En paralelo, el filtro JWT construía el principal a partir de los claims y escribía respuestas de error a mano, lo que dejaba el manejo de 401 repartido entre el filtro y la `SecurityFilterChain`.
- **Decisión:**
  - Un `CustomUserDetailsService` (implementación de `UserDetailsService`) recibe el `sub` del token y **consulta el repositorio de usuarios en cada request**, devolviendo un `UserPrincipal` que envuelve al `User` de dominio. Ese lookup por request es el mecanismo de revocación que compensa la ausencia de `exp`: si el usuario deja de existir, el token deja de servir.
  - `UserPrincipal` implementa `UserDetails` **envolviendo** a `User`; el dominio no implementa interfaces de Spring Security.
  - El filtro JWT **nunca corta la cadena**: si no hay token, si el parseo falla o si el usuario no existe, loguea en `debug` y deja pasar la request sin autenticar. Solo puebla el `SecurityContext`; **la autorización la decide la `SecurityFilterChain`**.
- **Consecuencias:** Desaparece el código `INVALID_TOKEN` de las respuestas: un token corrupto contra una ruta protegida devuelve `AUTHENTICATION_REQUIRED` (401) desde el `AuthenticationEntryPoint`, unificando el manejo de errores en un solo lugar (ver catálogo de errores). Efecto lateral buscado: un header `Authorization` malformado deja de romper las rutas públicas. Los controllers obtienen el usuario ya cargado con `@AuthenticationPrincipal` (anotación propia `@CurrentUser`), sin consultas adicionales a la base, y desaparece el `CurrentUserService` que duplicaba lo que Spring ya garantiza con `anyRequest().authenticated()`.
- **Alternativas descartadas:** Construir el principal desde los claims — no permite revocar y deja el rol congelado en el token; lista de tokens revocados — estado server-side que ADR-014 ya descartó para una API stateless; que el filtro devuelva el 401 él mismo — duplica el manejo de errores y rompe rutas públicas ante headers malformados.

---

## ADR-042 — Secreto JWT por perfil, sin default en producción y sin relleno

- **Fecha:** 2026-08-29
- **Estado:** aceptada
- **Contexto:** El secreto vivía en `application.properties` con el default `change-me-in-dev-only`, y el proveedor rellenaba la clave con ceros hasta 32 bytes si era más corta. La combinación permitía arrancar en producción con un secreto conocido y publicado en el repositorio, sin que nada fallara.
- **Decisión:**
  - Se elimina `plancast.jwt.secret` de `application.properties` (el general).
  - `application-dev.properties` define un secreto de desarrollo explícito, de al menos 32 caracteres.
  - `application-prod.properties` define `plancast.jwt.secret=${PLANCAST_JWT_SECRET}` **sin valor por defecto**: si falta la variable de entorno, la aplicación no arranca.
  - Se elimina el relleno con ceros: HS256 exige una clave de 256 bits (≥ 32 caracteres ASCII), y un secreto más corto debe hacer fallar el arranque.
- **Consecuencias:** Un error de configuración del secreto es ruidoso y temprano en lugar de silencioso. Los tests declaran su propio secreto de ≥ 32 caracteres.
- **Alternativas descartadas:** Mantener el default general — permite desplegar con un secreto público; conservar el padding — tapa el error de configuración que se quiere ver.

---

## ADR-043 — Nube: Oracle Always Free (Nginx + API) y MongoDB Atlas

- **Fecha:** 2026-09-15
- **Estado:** reemplazada parcialmente por **ADR-045** (proveedor de cómputo y terminación TLS). Siguen vigentes: VM always-on, Nginx junto a la API, mismo origen y Mongo en Atlas.
- **Contexto:** La consigna exige ejecución local reproducible y publicación en la nube (entrega 3). Los workers `@Scheduled` (monitor cada 10 min, cierre de votaciones, notificador) corren en el mismo proceso que la API (ADR-011). Un PaaS gratuito que se duerme (Render / Koyeb free) apaga el JVM y el monitor deja de correr. Había que fijar proveedor, dónde vive Nginx y dónde vive Mongo (ADR-017 dejaba el SaaS de E3 abierto).
- **Decisión:**
  - **Compute always-on:** VM Oracle Cloud Always Free Ampere A1 (`VM.Standard.A1.Flex`, hasta 2 OCPU / 12 GB) en la home region. Docker Compose en la VM. No es el proveedor primario un PaaS con scale-to-zero.
  - **Nginx junto a la API** en esa VM: estáticos de la SPA, reverse proxy `/api` y **terminación TLS** (ADR-010). Mismo origen; `VITE_API_BASE_URL` vacío. No se publica la SPA en Pages/Netlify/Vercel.
  - **MongoDB en nube: Atlas M0** compatible con 7.0 (ADR-025), región alineada a OCI. En local, `mongo:7.0` en Compose (`deploy/compose.local.yml`). El compose de producción **no** incluye servicio `mongo` (`deploy/compose.prod.yml`). Perfil `prod`: `spring.docker.compose.enabled=false` (ADR-026).
- **Consecuencias:** El proceso Java permanece encendido: workers y webhook Telegram (`https://<host>/api/telegram/webhook`) no dependen de tráfico HTTP de entrada. Atlas evita perder datos si Oracle reclama o se recrea la VM; hay RTT (elegir región cercana). Build en la VM Ampere es `linux/arm64`. Secretos (`PLANCAST_JWT_SECRET`, `MONGODB_URI`) solo por env. Guía y rollback en `deploy/README.md`.
- **Alternativas descartadas:**
  - **Render / Koyeb / Cloud Run free** — se duermen; 512 MB justos para Java 21; el monitor no cumple ADR-020.
  - **Fly.io / Railway / Heroku** — sin free permanente usable para always-on.
  - **Nginx en CDN aparte** — no ahorra recursos materiales y obliga CORS + dos orígenes.
  - **Mongo en la VM de producción** — cabe en 12 GB, pero se pierde al recrear/reclamar la instancia; contradice el SaaS previsto en ADR-017 para E3.
  - **Workers en otro contenedor** — ADR-011.

---

## ADR-044 — Pool de 4 hilos para el Planificador (`@Scheduled`)

- **Fecha:** 2026-09-20
- **Estado:** aceptada
- **Contexto:** Devolución de Entrega 1: Spring Scheduling usa por default un único hilo compartido para todas las tareas `@Scheduled` cuando no se configura un `TaskScheduler` explícito. Hoy corren 4 workers en ese único hilo — `WeatherMonitorJob` (F-012, cada 10 min), `VotingCloserJob` (F-013, cada 60 s), `NotificationDeliveryJob` (F-014, cada 60 s) y `ActivityReminderJob` (F-014, cada 5 min) — dos de ellos con el mismo período de 60 s, por lo que el solapamiento es frecuente, no un caso límite. Si cualquiera de los cuatro se cuelga (p. ej. `WeatherMonitorJob` esperando a un `WeatherProvider` sin timeout, F-008), bloquea a los otros tres: las votaciones no cierran, las notificaciones no se entregan y los recordatorios no salen. ADR-011 exige un solo despliegue/JVM pero no fija un único hilo dentro de ese proceso; la sección 9 (NFR) de `arquitecture.md` ya lista "monitor concurrente" dentro de **Concurrencia**, así que separar los workers en hilos propios refina esa NFR en vez de introducir un requisito nuevo.
- **Decisión:** Configurar explícitamente un `ThreadPoolTaskScheduler` (o `TaskSchedulerBuilder`) con **pool size = 4** — uno por cada `@Scheduled` existente — de forma que ningún worker pueda bloquear a otro sin importar cómo se solapen sus disparos. Vive en `SchedulingConfig` (infraestructura), no cambia contratos ni el modelo de datos.
- **Consecuencias:** Los 4 workers dejan de competir por un único hilo del proceso descrito en ADR-011; sigue siendo un solo despliegue/JVM, no se contradice esa decisión. Costo de memoria insignificante en la VM de ADR-043 (2 OCPU / 12 GB Ampere A1). Si se agrega un 5º `@Scheduled` en el futuro, el pool queda subdimensionado otra vez y hay que revisar esta ADR (no se sobre-provisiona hoy para ese caso hipotético). No resuelve la causa raíz de que `WeatherMonitorJob` pueda colgarse (falta de timeouts en los adapters de clima, F-008) — solo evita que ese cuelgue se propague a los otros tres workers.
- **Alternativas descartadas:**
  - **Pool size = 2** (uno por el par de jobs mencionado en la devolución) — deja a `NotificationDeliveryJob` y `ActivityReminderJob` compitiendo entre sí y con los otros dos; no cierra el problema de fondo, solo el caso puntual que se reportó.
  - **Pool size = 6** (headroom para jobs futuros) — sin beneficio con los 4 workers actuales; agregar uno nuevo es cambiar una constante, no amerita sobre-provisionar de antemano.

---

## ADR-045 — Nube: VM Azure for Students + Cloudflare Tunnel

- **Fecha:** 2026-09-26
- **Estado:** aceptada *(reemplaza parcialmente ADR-043)*
- **Contexto:** ADR-043 fijó Oracle Always Free Ampere (fallback AWS EC2 `t4g.small`). El despliegue se hace con la suscripción **Azure for Students** de un integrante (crédito sin tarjeta, con límite de gasto duro). Los tamaños gratis de Azure (`B1s`, `B2ats_v2`, `B2pts_v2`) tienen **1 GiB** de RAM, y el grupo ya tiene un **dominio en Cloudflare**. Siguen valiendo las restricciones de ADR-011/ADR-043: el JVM no puede dormirse (workers `@Scheduled`), una sola instancia de la API, mismo origen SPA/API y Mongo en Atlas.
- **Decisión:**
  - **Cómputo:** VM Azure `Standard_B2ats_v2` (2 vCPU / 1 GiB, x64), Ubuntu 24.04, región `chilecentral`, grupo `tp-rg`, disco P6 64 GiB, 2 GiB de swap. IP pública **estática** (salida a internet y whitelist de Atlas).
  - **Exposición:** **Cloudflare Tunnel** `oneprofile` (gestionado localmente) en `oneprofile.dev`. El contenedor `cloudflared` abre una conexión saliente y Cloudflare termina HTTPS en el dominio del grupo. El ingress (`oneprofile.dev` → `nginx:80`) está versionado en `deploy/cloudflared/config.yml`; el token del túnel va por env. Nginx sirve HTTP (`nginx.local.conf`) sin puertos publicados. El NSG solo abre SSH (22) para quien administra. Reemplaza a certbot + 80/443 de ADR-043/ADR-010: TLS lo termina Cloudflare, Nginx sigue siendo el proxy de `/api`.
  - **Compose:** `compose.prod.yml` + override `deploy/compose.azure.yml` (Nginx sin puertos ni certs y con `nginx.local.conf`, servicio `cloudflared` con `cloudflared/config.yml` montado, `JAVA_TOOL_OPTIONS` con heap acotado). `compose.prod.yml` no cambia; § B/C de F-016 siguen funcionando.
  - **Build fuera de la VM:** con 1 GiB, Maven y npm no entran. Imágenes `linux/amd64` buildeadas en una PC y enviadas con `docker save | ssh ... docker load`, sin registry. La VM hace `up --no-build` por tag (el rollback de ADR-043 sigue igual).
- **Consecuencias:** $0 de cómputo (750 h/mes gratis). La IP estática se descuenta del crédito. No hay certs que renovar ni puertos web expuestos, y la IP de la VM no queda publicada en DNS. La RAM queda justa: API ~360 MiB idle + OS/Docker/Nginx/cloudflared, así que el swap es parte del diseño y con carga (k6) la latencia sube. Cloudflare (Bot Fight Mode / WAF) puede bloquear el webhook de Telegram o el load test, y se configura en el dashboard. Atlas M0 en la región más cercana a `chilecentral`, sin importar el proveedor (AWS `sa-east-1`). Atlas no deja elegir versión en M0: el cluster corre **MongoDB 8.0**, no la 7.0 de ADR-025. El código no usa nada que cambie entre 7.0 y 8.0, y local/tests siguen en `mongo:7.0`; se acepta la diferencia. Guía: F-016 § D.
- **Alternativas descartadas:**
  - **VM Azure ≥ 2 GiB (`B2als_v2`, `B2s_v2`)** — permite buildear en la VM, pero consume el crédito de estudiante en pocos meses.
  - **Azure Container Apps** — obliga a `minReplicas = maxReplicas = 1` (workers), reescribir el `proxy_pass` a `api:8080`, usar un registry (ACR) y cambiar el manejo de TLS. Más cambios en los dos repos que una VM.
  - **Certbot + 80/443 en la VM (como ADR-043)** — funciona, pero expone la VM y requiere renovar certificados cada 90 días. El túnel usa el dominio que ya existe.
  - **Cosmos DB for MongoDB** en lugar de Atlas — compatibilidad parcial con MongoDB 7.0 (ADR-025).

---

## ADR-046 — Retención de observaciones de clima y contador acumulado

- **Fecha:** 2026-10-12
- **Estado:** aceptada
- **Contexto:** Cada consulta de pronóstico (bajo demanda y monitor) persiste un `WeatherObservation` y no lo borra. La devolución señaló que esa colección crece sin límite. La historia 14 pide las consultas al servicio de pronóstico como estadística, y F-017 las calcula con `count()` / `countBySource()` sobre los documentos vivos (FED-030). Borrar filas sin otro acumulador haría bajar ese número. El NFR del PDF pide caché y no dejar la aplicación inutilizable si el proveedor no responde; la caché de 1 h ya está en ADR-020 y no cambia.
- **Decisión:**
  - Las observaciones crudas vencen a los **90 días** de `fetchedAt`, con un índice TTL de Mongo (`expireAfterSeconds` derivado de `plancast.weather.observation-retention`, default `90d`).
  - Al persistir una observación se incrementa un documento interno `weatherUsageCounters` (total y por `source`). La poda no lo toca.
  - `GET /api/admin/statistics` lee esos contadores. `weatherObservationsCached` es el total menos la suma de `OPEN_METEO`, `OPENWEATHERMAP`, `VISUALCROSSING` y, desde F-030, `LEGACY`. `CACHE` no entra en esa suma.
- **Consecuencias:** La colección `weatherObservations` deja de ser la fuente de la métrica admin. Hace falta el documento de contadores en el modelo (no se expone en la API). Un reinicio no reconstruye el histórico: el contador solo sube en cada `save` posterior a esta decisión. ADR-020 (caché geohash 5, TTL 1 h, monitor cada 10 min) sigue igual.
- **Alternativas descartadas:**
  - **Seguir sin poda** — la colección crece mientras dure el despliegue.
  - **Borrar observaciones y seguir contando con `count()`** — las estadísticas de la historia 14 bajan con el tiempo.
  - **Job `@Scheduled` que borra a mano** — Mongo ya expira por índice TTL; un job duplica esa tarea.

---

## ADR-047 — Zona horaria de negocio: America/Argentina/Buenos_Aires

- **Fecha:** 2026-10-13
- **Estado:** aceptada — implementada en el backend (F-012, F-006, F-005, F-017 y Telegram; constante `BusinessTime.ZONE` en `domain/model`)
- **Contexto:** Los instantes (`scheduledAt`, `closesAt`, `proposedAt`, `createdAt`, etc.) se guardan en UTC y viajan en la API como ISO-8601 con `Z`; eso es correcto. Pero ninguna decisión fijaba en qué zona se interpretan los valores "de reloj", y la implementación tomó UTC por defecto, mientras los usuarios cargan y ven los horarios en hora de Argentina (UTC−3). La consigna pide que las alternativas respeten la franja horaria habilitada; sin una zona definida, esa franja no significa lo que cargó el organizador. Caso real: una actividad con horario permitido 08:00–10:00 generó alternativas que el navegador muestra a las 05, 06 y 07, y una alternativa manual a las 09:00 locales se rechaza como fuera de política. Lugares afectados: generación y validación de alternativas (`allowedFrom`/`allowedTo`), límites de día del filtro de búsqueda, de las actividades del organizador por día y del conteo de "activas hoy", día y hora del chequeo de conflictos al crear, "hoy" de las estadísticas y fechas de los mensajes de Telegram.
- **Decisión:**
  - Zona de negocio única: `America/Argentina/Buenos_Aires`, como `ZoneId` (no un offset fijo), definida como constante en el dominio: el dominio no depende de la configuración de Spring (ADR-001).
  - En esa zona se interpretan todos los valores de reloj: `allowedFrom`/`allowedTo`, días de calendario de filtros y conflictos, "hoy" de las estadísticas y fechas que muestra Telegram.
  - Los instantes siguen en UTC en persistencia y en la API: el contrato JSON no cambia.
  - Los adapters de clima siguen en UTC: leen timestamps de los proveedores.
  - El frontend usa la zona del navegador; se asume que los usuarios están en Argentina. Forzar la zona en el front queda como pendiente opcional, sin implementar.
- **Consecuencias:** Corrige las alternativas automáticas y la validación de alternativas manuales (F-012), el filtro por fecha (F-006), los conflictos de horario al crear (F-005), "activas hoy" (F-017) y las fechas de Telegram. Datos existentes: no se migran; los horarios permitidos ya se cargaron pensando en hora local, así que pasan a interpretarse bien, y las votaciones ya abiertas conservan las alternativas generadas antes. Si alguien usa el sistema desde otra zona, el front muestra la hora de su navegador mientras el backend interpreta en Buenos Aires (ver pendiente del front). No reemplaza ningún ADR: la interpretación en UTC no estaba decidida, era un default de implementación. Las fichas de F-006 (`e1-buscar-actividades.md`) y F-017 (`e3-estadisticas-admin.md`) todavía dicen "día calendario UTC"; se corrigen al implementar esta decisión.
- **Alternativas descartadas:**
  - **Zona configurable por propiedad** — no aporta en el alcance del TP y acopla el dominio a la configuración.
  - **Guardar la zona por actividad o por usuario** — más correcto a largo plazo, pero cambia el modelo de datos y el contrato de la API.
  - **Mantener UTC y convertir en el front** — obliga a cada pantalla a convertir valores de reloj que no son instantes (`allowedFrom`/`allowedTo`) y deja igual de desfasados a Telegram y a las estadísticas.

---

## ADR-048 — Valor inicial de `users.weatherProvider`: `CURRENT`

- **Fecha:** 2026-11-01
- **Estado:** aceptada
- **Contexto:** La Entrega 4 incorpora un segundo proveedor de clima, el binario heredado de *Humedad, Datos y Pronósticos S.A.* (F-028), y la historia 1 pide que cada usuario elija cuál usa (F-029, campo `users.weatherProvider` con valores `CURRENT` y `LEGACY`). El proveedor legacy es inestable por diseño: sortea su estado cada 60 s (se cae, deja de responder o se declara no listo) y además `POST /rpc` falla por su cuenta en una fracción alta de los pedidos (`docs/legacy-weather-provider.md`). F-029 no define el valor inicial y lo deja explícitamente pendiente de esta decisión, que afecta a dos poblaciones distintas: los usuarios ya persistidos, cuyos documentos no tienen el campo, y los que se den de alta de ahora en más. MongoDB no tiene esquema (ADR-017), así que un campo que nunca se escribió no existe en el documento: no vale `null` por una migración pendiente, directamente no está. El alta sigue pidiendo solo `email` y `password` (ADR-039).
- **Decisión:**
  - El valor inicial es **`CURRENT`**, es decir la cadena Open-Meteo → OpenWeatherMap → Visual Crossing de F-008 con su caché.
  - El alta persiste `CURRENT` de forma explícita. `POST /api/auth/signup` no gana campos: el valor lo pone el servidor (ADR-039).
  - Un documento de `users` **sin el campo** se lee como `CURRENT`. La ausencia se resuelve al mapear a dominio, no en la base.
  - **No se migran los documentos existentes.** El campo aparece en cada documento la primera vez que ese usuario se guarda.
  - Usar el proveedor legacy es siempre un acto deliberado del usuario, vía el toggle de F-029.
- **Consecuencias:** El comportamiento previo a la Entrega 4 queda como el de por defecto, así que desplegar F-029 no cambia el clima de ningún usuario. Ningún usuario pasa a depender de un servicio inestable sin haberlo pedido, lo que también acota el tráfico contra el binario a quienes lo eligieron (relevante para el rate limiting de F-031). A cambio, la colección `users` queda con documentos heterogéneos —unos con el campo y otros sin él— durante un tiempo indefinido; el mapper es el único lugar que absorbe esa diferencia, y por eso ningún consumidor debe leer el campo crudo del documento. F-030 lee esta preferencia para rutear la consulta y F-033 necesita crear a mano un usuario con `LEGACY`, ya que ninguno lo tiene por defecto. Con esta decisión F-029 deja de estar bloqueada y pasa a **Ready**.
- **Alternativas descartadas:**
  - **`LEGACY` por defecto** — expondría a todos los usuarios a un proveedor que se cae cada pocos minutos y convertiría la resiliencia de F-031 en un requisito para que la aplicación siga siendo usable, en lugar de una red de contención para quienes eligieron el riesgo.
  - **Migrar la colección escribiendo `CURRENT` en todos los documentos** — mismo resultado funcional a cambio de un script de migración que el proyecto no tiene cómo correr ni versionar, y que habría que repetir en cada entorno. F-029 además pide explícitamente no reescribir los documentos existentes.
  - **Dejar el campo ausente y decidir en cada consumidor** — repartiría el default por el código, con el riesgo de que dos lugares lo resuelvan distinto.
  - **Preguntarlo en el alta** — rompe el contrato de ADR-039 y le pide al usuario una decisión técnica sobre proveedores de pronóstico antes de haber visto la aplicación.

---

## ADR-049 — Resiliencia de cada cliente HTTP y fallback del legacy

- **Fecha:** 2026-11-02
- **Estado:** aceptada
- **Contexto:** F-031 pedía timeout, reintentos, circuit breaker, rate limit, caché y fallback para el binario legacy, con los números pendientes. El catálogo de F-028 ya midió el comportamiento: un request válido, con el proceso vivo y fuera de `unresponsive`, falla el 40 % (20 % cuelga hasta que el cliente corta, 20 % vuelve con el cuerpo roto). El 503 inmediato y la conexión rechazada son el sorteo de cada 60 s, otra señal. Un `status: ERROR` ya parseado depende de la entrada y repetirlo no lo cambia. La cadena actual (Open-Meteo, OpenWeatherMap, Visual Crossing) y Telegram también salen por HTTP y se benefician de la misma contención, cada uno con su propio estado.
- **Decisión:**
  - Cada cliente HTTP saliente (`open-meteo`, `openweathermap`, `visualcrossing`, `legacy-weather`, `telegram`) tiene su timeout, retry, circuit breaker y rate limit. Los defaults son: timeout 2 s, 3 intentos, backoff exponencial desde 200 ms con tope 500 ms y jitter, breaker con ventana de 20 llamadas, umbral 70 %, mínimo 20 llamadas y 30 s abierto, rate limit de 5 llamadas por segundo. Cada valor se pisa con `plancast.http.clients.<nombre>.*`; si no está, vale `plancast.http.*`.
  - El orden de una llamada es circuit breaker, después rate limit, después el HTTP con timeout, y el retry envuelve ese conjunto. El breaker abierto no consume cupo. Se reintenta y cuenta para el breaker un cuelgue, una conexión rechazada, un HTTP 5xx y un cuerpo que no parsea. Un HTTP 4xx no se reintenta ni abre el breaker.
  - En el legacy, un `status` distinto de `OK` no se reintenta. Un `id` distinto o un número ausente en una respuesta `OK` sí, porque puede ser el cuerpo roto que igual parseó.
  - El legacy tiene además un cupo de 10 consultas por minuto por usuario (`plancast.weather.legacy.per-user-limit`) y una caché propia, separada de la de ADR-020. La clave es `LEGACY` + lat/lon a 2 decimales + hora truncada. TTL 1 h. Solo se guarda una respuesta ya validada. Un hit se persiste con `source: CACHE`.
  - Si el legacy falla o el usuario no tiene cupo, la consulta sigue por la cadena actual. El JSON de `GET .../weather` no cambia y no informa que se usó el otro camino. La observación queda con el `source` de quien respondió.
  - El monitor sigue en la cadena de F-008.
- **Consecuencias:** Un proceso legacy sano no abre el breaker: el 70 % está por encima del 40 % de falla normal. El peor caso de una consulta legacy, con los tres intentos, queda en unos 7 s y después prueba la cadena actual. Los números de cada cliente se cambian por configuración, sin recompilar. F-032 muestra un breaker por cliente HTTP, no uno solo para el legacy.
- **Alternativas descartadas:**
  - **Aplicar la policy solo al legacy** — deja a Open-Meteo, OpenWeatherMap, Visual Crossing y Telegram sin timeout corto, retry ni breaker.
  - **Umbral del breaker en 50 % o menos** — se abre con el ruido normal del binario.
  - **Reintentar un `ERROR` ya parseado** — gasta el cupo y no cambia la respuesta.
  - **Avisar en el JSON que el legacy no está disponible** — la consulta igual obtiene pronóstico por la cadena actual; un campo nuevo no hace falta.
  - **Reusar la caché geohash 5** — mezcla celdas que el binario distingue a 2 decimales.

---

## ADR-050 — Topología del proveedor legacy: réplicas detrás de HAProxy

- **Fecha:** 2026-11-02
- **Estado:** aceptada
- **Contexto:** El binario heredado escucha solo en `127.0.0.1:9977` (`docs/legacy-weather-provider.md`): otro contenedor no lo alcanza por la red de Compose sin compartir el network namespace. Además cada minuto sortea su estado (10 % crash, 13,5 % `unresponsive`, 13,5 % `not ready`) y cada request a `/rpc` tiene 20 % de colgarse y 20 % de devolver un 200 con el cuerpo roto (ADR-049). El token sale de un HMAC del email (F-030), así que es el mismo valor para cualquier instancia que atienda esa cuenta. El primer login escribe `token.json` recién al arrancar el proceso, y cada réplica lo hace por su cuenta.
- **Decisión:**
  - Cada contenedor `legacy-weather` corre el binario más un sidecar `socat` que reexpone `127.0.0.1:9977` en `:9978` dentro del mismo contenedor (mismo network namespace, sin compartirlo con la API). `deploy.replicas` (`LEGACY_REPLICAS`, default 3).
  - `legacy-lb` (HAProxy) agrupa las réplicas vía `server-template` sobre el nombre de servicio Compose y expone `:9977` solo en la red interna; la API le habla por ese nombre. Ningún servicio legacy publica puertos al host.
  - Como el login reescribe `token.json` al arrancar, cada réplica copia al inicio la sesión ya autenticada desde un volumen `/seed` de solo lectura (`deploy/legacy-weather-session`), sembrado una vez a mano (Paso 5). El token sigue siendo uno solo porque depende del email, no de la réplica.
  - El chequeo activo de HAProxy pega a `/healthz`, no a `/readyz`: `/rpc` sigue funcionando en `not ready` (ADR-049), y sacar una réplica por eso tiraría tráfico bueno. `/healthz` solo falla en `unresponsive` y durante el reinicio por crash.
  - `retry-on conn-failure empty-response response-timeout 503` con `option redispatch` manda el reintento a otra réplica, no a la misma. `timeout server 600ms` hace que ese reintento entre dentro de los 2 s de timeout del cliente HTTP de la API (ADR-049): varias réplicas caídas o lentas alcanzan a probarse antes de que la API corte.
  - El cuerpo roto de un 200 (20 % del sorteo por request) pasa HAProxy igual: lo sigue atrapando la validación/retry de F-031, no el balanceador.
  - Sin reinicio por health: un 503 de `/healthz` es un estado normal del binario (ADR-049), no una falla del contenedor. `restart: always` sigue atado a la salida del proceso (el 10 % de crash por minuto), igual que en una sola instancia.
  - Nada del stack legacy se publica en el host ni en Nginx.
- **Consecuencias:** La API depende de un nombre de servicio (`legacy-lb`) y no de las réplicas individuales: escalar o reemplazar una instancia no le cambia nada. Sembrar la sesión sigue siendo manual y único (Paso 5 del plan de despliegue); una réplica nueva no vuelve a pedir login porque copia el `token.json` ya emitido. El límite de 600 ms en `timeout server` deja menos margen a una réplica lenta en vez de caída: si tarda más, HAProxy la corta y reintenta en otra, no espera el cuelgue completo de `/rpc`.
- **Alternativas descartadas:**
  - **Una sola instancia** — el 10 % de crash por minuto y el 13,5 % de `unresponsive` tiran el único camino al legacy sin nada que lo cubra mientras reinicia.
  - **nginx como balanceador** — la versión OSS no tiene chequeos activos: solo saca una instancia después de que una request real le falle, no antes.
  - **Compartir el network namespace con la API (`network_mode: service:api`)** — alcanza `127.0.0.1:9977` directo, pero solo admite una réplica y acopla el ciclo de vida del legacy al de la API (un restart de uno reinicia al otro).

---

## ADR-051 — Recorrido instrumentado de la Entrega 5: buscar actividades

- **Fecha:** 2026-11-13
- **Estado:** aceptada
- **Contexto:** La Entrega 5 (`docs/sources/TP TACS 2026C2 - TP5 Observability.pdf`) pide observabilidad con OpenTelemetry sobre un único recorrido completo, el de la búsqueda de actividades disponibles, desde el frontend hasta la base de datos y de vuelta. Hay que fijar qué pantalla, qué endpoint y qué código forman ese recorrido, para que trazas, métricas, dashboard y carga hablen de lo mismo.
- **Decisión:**
  - El recorrido es la búsqueda de la pantalla Explorar (ruta `/`): `ExplorePage` → `useSearchActivities` → `searchActivities` (axios) → Nginx `/api` → `GET /api/activities` (`ActivityController.search`) → `ActivityService.search` → `MongoActivityRepository.findByCriteria` → `PageResponse.of` → respuesta al front.
  - Es el único recorrido instrumentado de punta a punta. El resto de la aplicación no se instrumenta en esta entrega.
  - La búsqueda no consulta ningún proveedor de clima (ni el actual ni el legacy), así que la prueba de carga no necesita una respuesta simulada de clima. Si el recorrido cambiara y pasara a consultar clima, habría que agregarla.
- **Consecuencias:** F-034 a F-039 instrumentan y miden solo este camino. Las métricas de la Entrega 5 se filtran por la ruta `/api/activities` con método `GET`. La búsqueda de Telegram (`/buscar`) usa el mismo servicio y puede aparecer en las trazas del span de negocio, pero no forma parte del recorrido medido.
- **Alternativas descartadas:**
  - **Instrumentar varios casos de uso** — la consigna fija uno solo como alcance mínimo, y más recorridos reparten el tiempo sin mejorar el análisis.
  - **Usar la consulta de clima como recorrido** — no es el que pide la consigna y obligaría a simular proveedores externos bajo carga.

---

## ADR-052 — Mecanismo de instrumentación del backend con OpenTelemetry

- **Fecha:** 2026-11-13
- **Estado:** reemplazada por ADR-057
- **Contexto:** La consigna pide usar OpenTelemetry. Las trazas HTTP y de Mongo, y las métricas HTTP, pueden ser automáticas. El span de negocio y el contador de búsquedas tienen que ser manuales, con la API de OpenTelemetry. Además, el grupo tiene que poder explicar qué hace la API, qué hace el SDK y cómo funciona el mecanismo automático elegido. Hoy el backend no tiene ninguna dependencia de OpenTelemetry ni de Micrometer-Prometheus; solo actuator con `health`. Esta decisión la toma el grupo.
- **Decisión:** pendiente. Opciones en evaluación:
  - **A. Java agent de OpenTelemetry.** El contenedor de la API arranca con `-javaagent:opentelemetry-javaagent.jar` y se configura por variables `OTEL_*` (`OTEL_SERVICE_NAME`, `OTEL_EXPORTER_OTLP_ENDPOINT`, etc.). El agente trae el SDK e instrumenta por sí solo Spring MVC, el cliente HTTP y el driver de Mongo, y emite `http.server.request.duration`. Lo manual se escribe contra `opentelemetry-api` (`GlobalOpenTelemetry`), que el agente conecta a su SDK.
    - Pros: la separación API (lo que escribimos) / SDK (lo que trae el agente) / instrumentación automática (bytecode del agente) es directa de explicar; no toca código para lo automático.
    - Contras: un JAR más en la imagen y un arranque más lento; lo automático se configura fuera de Spring.
  - **B. `spring-boot-starter-opentelemetry` (Spring Boot 4).** Spring Boot configura el SDK de OpenTelemetry y la instrumentación pasa por Micrometer Observation, con puente a OpenTelemetry.
    - Pros: nativo de Spring, configurado en `application.properties`, sin agente.
    - Contras: lo automático es Micrometer y no OpenTelemetry directo, así que explicar API / SDK / auto cuesta más. Mongo necesita registrar un listener de observación. El span manual puede ser una `Observation` de Micrometer o usar la API de OpenTelemetry vía el puente: hay que elegir una sola forma.
  - **C. OpenTelemetry Spring Boot starter (`opentelemetry-spring-boot-starter`).** Librería del proyecto OpenTelemetry que autoconfigura el SDK dentro de Spring, sin agente.
    - Pros: OpenTelemetry directo, sin agente.
    - Contras: cubre menos librerías que el agente; hay que confirmar la compatibilidad con Spring Boot 4.1 y la instrumentación de Mongo.
  - **A verificar con cualquiera de las tres**, antes de pasar las features a Ready:
    - que las trazas de Mongo queden como hijas del span de negocio;
    - si existe un histograma de duración de Mongo automático (por ejemplo `db.client.operation.duration`). Si no existe, el histograma de acceso a la base de la consigna se registra a mano (F-036).
  - **Recomendación de la redacción:** A, por ser la más fácil de defender frente a la pregunta de API / SDK / auto, y la que menos código cambia.
- **Consecuencias:** F-035 y F-036 quedan en Draft hasta cerrar este ADR. F-034 depende de él para saber qué variables de entorno recibe el contenedor de la API. La opción elegida también define cómo se reemplaza el `traceId` de F-025 (ADR-055).
- **Alternativas descartadas:** ninguna todavía; las tres siguen abiertas.

---

## ADR-053 — Topología del entorno local de la Entrega 5

- **Fecha:** 2026-11-13
- **Estado:** reemplazada por ADR-057
- **Contexto:** La consigna pide extender el Docker Compose de la aplicación con OpenTelemetry Collector, Prometheus, Grafana y Jaeger, que el entorno completo arranque con un solo comando documentado y que se pueda reproducir en otra computadora. Todo es local; no hay que desplegar la observabilidad en la nube. Hoy `deploy/compose.local.yml` incluye las réplicas de `legacy-weather` (F-028, ADR-050), que necesitan una sesión de Google sembrada a mano con `legacy-up`: en una computadora sin esa sesión, ese compose no levanta el legacy por sí solo. La búsqueda (ADR-051) no usa el legacy. Esta decisión la toma el grupo.
- **Decisión:** pendiente. Opciones en evaluación:
  - **A. Override `deploy/compose.observability.yml` + profile para el legacy.** Un archivo nuevo con los cuatro servicios y las variables `OTEL_*` de la API, que se suma a `compose.local.yml`. `legacy-weather` y `legacy-lb` pasan al profile `legacy`, que solo arranca con `--profile legacy`. Comando único: `docker compose -f compose.local.yml -f compose.observability.yml --env-file .env up -d --build`.
    - Pros: reproducible en cualquier computadora; la observabilidad se agrega sin tocar la definición de API, Nginx y Mongo; el legacy sigue disponible.
    - Contras: cambia el comando de la Entrega 4, que hay que actualizar en el README y en `deploy/README.md`. Sin el profile, una preferencia `LEGACY` cae al fallback de ADR-049.
  - **B. Todo en `compose.local.yml`.** Los cuatro servicios se agregan al compose local existente.
    - Pros: un solo archivo, el comando no cambia.
    - Contras: el comando sigue necesitando la sesión del legacy para levantar todo, y la observabilidad corre siempre, aunque no se use.
  - **C. Compose aparte de la Entrega 5.** Un `compose.tp5.yml` independiente, solo con Nginx, API, Mongo y observabilidad.
    - Pros: el entorno más chico y controlado para la prueba de carga.
    - Contras: duplica la definición de API, Nginx y Mongo, que pueden desincronizarse del compose local.
  - **Recomendación de la redacción:** A.
  - **Con cualquiera de las tres:** las configuraciones del Collector, de Prometheus y de Grafana (datasource y dashboard provisionados) se versionan en `deploy/observability/`, y los contenedores declaran límites de CPU y memoria para poder documentar los recursos de la prueba de carga.
- **Consecuencias:** F-034 queda en Draft hasta cerrar este ADR. El comando que se elija es el que aparece en el README y en el `deploy/README.md`.
- **Alternativas descartadas:** ninguna todavía; las tres siguen abiertas.

---

## ADR-054 — Camino de las señales de la Entrega 5

- **Fecha:** 2026-11-13
- **Estado:** reemplazada por ADR-057
- **Contexto:** La consigna fija el recorrido de las señales: la aplicación envía métricas y trazas al Collector por OTLP; el Collector exporta las trazas a Jaeger y expone las métricas para que Prometheus las recolecte; Grafana usa Prometheus como fuente de datos. Queda por decidir cómo llega al Collector la traza del navegador: el front corre en el browser del usuario, que solo ve a Nginx en `:80`.
- **Decisión:**
  - **Backend → Collector:** OTLP (gRPC `:4317` o HTTP `:4318`, según ADR-052), por la red interna del compose.
  - **Navegador → Collector:** OTLP/HTTP a `/otlp/` en el mismo origen; Nginx hace proxy de `/otlp/` a `otel-collector:4318`. Mismo origen que la SPA, así que no hace falta CORS ni publicar el puerto del Collector.
  - **Collector → Jaeger:** exporter OTLP hacia Jaeger, que acepta OTLP en forma nativa.
  - **Collector → Prometheus:** exporter `prometheus` del Collector en un puerto interno; Prometheus lo scrapea.
  - **Grafana → Prometheus:** datasource provisionado por archivo.
  - Se publican al host solo las UIs que hay que abrir: Grafana y Jaeger. Prometheus, opcional, para depurar consultas. Puertos en F-034.
  - Nada de esto se despliega en la nube (ni `compose.prod.yml` ni `compose.azure.yml`).
- **Consecuencias:** La configuración de Nginx del front (repo `tadc-2026-frontend`, carpeta `nginx/`) gana un `location /otlp/` (F-037). `nginx.local.conf` también se usa en Azure (ADR-045), donde no hay Collector. Un `proxy_pass` fijo a `otel-collector` impediría que Nginx arranque ahí, así que hay dos salidas: resolver el host en tiempo de request (`resolver` + variable, respondiendo 502 si no existe) o usar una configuración aparte solo para el entorno de observabilidad. El SDK web se activa con una variable de build y queda apagado en la imagen de producción. La propagación entre front y back usa el header W3C `traceparent`, que Nginx ya reenvía sin cambios.
- **Alternativas descartadas:**
  - **Publicar el Collector al host y exportar desde el browser a `localhost:4318`** — necesita CORS en el Collector y otro puerto expuesto.
  - **Prometheus scrapeando directo a la API** — la consigna pide que las métricas pasen por el Collector.

---

## ADR-055 — El `traceId` de los logs pasa a ser el de OpenTelemetry

- **Fecha:** 2026-11-13
- **Estado:** reemplazada por ADR-057
- **Contexto:** F-025 genera un UUID propio por request, lo pone en el MDC bajo `traceId`, lo devuelve en `X-Trace-Id` y no acepta un id enviado por el cliente. Con la Entrega 5 cada request tiene además un trace id de OpenTelemetry (W3C, 32 caracteres hex), que viene del front por `traceparent`. Tener dos ids distintos llamados "traceId" hace que un log no se pueda cruzar con la traza de Jaeger.
- **Decisión:**
  - El `traceId` del MDC y del header `X-Trace-Id` pasa a ser el trace id de OpenTelemetry del span HTTP del servidor.
  - Si la request trae `traceparent`, el backend continúa esa traza; si no, OpenTelemetry abre una nueva. Esto reemplaza el "no aceptar un `traceId` del cliente" de F-025, solo en lo que hace a la propagación W3C.
  - Si OpenTelemetry está apagado, el filtro de F-025 sigue generando su UUID, para no perder la correlación de logs.
  - El access log no cambia de formato: solo cambia el valor del `traceId`.
- **Consecuencias:** F-035 implementa el cambio y lo prueba. `docs/features/e3-access-log-trace-id.md` queda con una nota que apunta a este ADR. Con el `X-Trace-Id` de una respuesta se encuentra la traza en Jaeger.
- **Alternativas descartadas:**
  - **Mantener los dos ids** — dos nombres iguales para valores distintos, y sin forma de ir del log a la traza.
  - **Sacar el UUID de F-025** — sin OpenTelemetry (tests, perfil sin Collector) los logs pierden la correlación.

---

## ADR-056 — Nombres de servicios, spans, métricas y atributos de la Entrega 5

- **Fecha:** 2026-11-13
- **Estado:** reemplazada por ADR-057
- **Contexto:** La consigna pide que los nombres de servicios y spans permitan reconocer el componente y la operación, que las métricas usen atributos con un conjunto acotado de valores, que no se registren contraseñas, tokens ni datos personales, y recomienda acordar los nombres antes de repartirse el trabajo. Se proponen para que el grupo los confirme.
- **Decisión (propuesta):**
  - **Servicios (`service.name`):** `plancast-frontend` y `plancast-api`.
  - **Spans:**

    | Span | Componente | Tipo | Desde / hasta |
    |------|------------|------|---------------|
    | `ui.activities.search` | front | manual | desde que el usuario aplica la búsqueda hasta que los datos están disponibles para mostrarse |
    | `GET` (cliente HTTP) | front | automático (XHR) | la request de axios |
    | `GET /api/activities` | API | automático | recepción y respuesta HTTP |
    | `activities.search` | API | manual | `ActivityService.search`, la operación de negocio |
    | operación de Mongo (`find activities`) | API | automático | cada acceso a la colección durante la búsqueda |

  - **Atributos de span permitidos:**
    - `search.filter.type` (valor del catálogo cerrado `AIRE_LIBRE` \| `TECHADA` \| `MIXTA` o ausente);
    - `search.filter.has_location` y `search.filter.has_date` (booleanos);
    - `search.page` y `search.size`;
    - `search.results.total` (cantidad que devolvió Mongo) y `search.results.returned` (tamaño de la página).
  - **Métricas:**

    | Métrica | Tipo | Unidad | Origen | Atributos |
    |---------|------|--------|--------|-----------|
    | `http.server.request.duration` | histograma | `s` | automática | `http.request.method`, `http.route`, `http.response.status_code` |
    | contador de requests HTTP | counter | `{request}` | se deriva del `_count` del histograma anterior, salvo que ADR-052 obligue a uno propio | idem |
    | `plancast.activities.search.completed` | counter | `{search}` | manual (API de OpenTelemetry) | `search.filter.type` |
    | `plancast.activities.search.db.duration` | histograma | `s` | automática si ADR-052 la provee; si no, manual | `db.operation` (`find`), `outcome` (`success` \| `error`) |

  - **Prohibido como atributo**, de span o de métrica: id o email de usuario, `externalId` de actividad, el texto libre de `location`, URLs con identificadores, JWT y cualquier header de autorización.
- **Consecuencias:** F-035 a F-038 usan estos nombres; el dashboard (F-038) consulta exactamente estas series. En Prometheus los nombres cambian de forma (puntos por guiones bajos y sufijo de unidad: por ejemplo `http_server_request_duration_seconds_bucket`). F-038 documenta el nombre final de cada serie una vez que la vea en Prometheus.
- **Alternativas descartadas:** pendientes de la revisión del grupo.

---

## ADR-057 — Instrumentación local de la búsqueda con OpenTelemetry

- **Fecha:** 2026-11-11
- **Estado:** aceptada
- **Contexto:** Consolida ADR-052 a ADR-056 según la implementación validada. El TP5 requiere una traza de Explorar hasta MongoDB y cuatro métricas backend. F-025 ya asigna un UUID de correlación de logs.
- **Decisión:** Usar el agente Java como único SDK del backend e instrumentación automática de HTTP servidor y MongoDB. Usar la API OpenTelemetry para el span de negocio y los cuatro instrumentos de F-037. En la SPA, usar el SDK web y spans manuales para la interacción y cada intento Axios de búsqueda, con propagación explícita W3C en cada request. Mantener el UUID de F-025 en el header `X-Trace-Id`. En los logs mostrar el UUID como `request_id` y el identificador OpenTelemetry como `trace_id`, usando el contexto que aporta el agente Java a Logback.
- **Transporte:** La API exporta OTLP HTTP/protobuf al Collector por la red de Compose. La SPA exporta por el proxy Nginx local del mismo origen, POST /otel/v1/traces. El Collector envía las trazas a Jaeger y expone métricas a Prometheus. Grafana usa Prometheus. El muestreo local respeta la decisión del padre y toma el 100 % de las raíces por defecto.
- **Consecuencias:** El entorno se inicia desde el Compose local de F-034. Su prueba inicial usa un span HTTP y una métrica automática del agente para validar ambas señales antes de implementar los instrumentos específicos. F-037 fija nombres, unidades, atributos y buckets. F-038 consume esas series. Verificar la instrumentación automática y sanitizar atributos antes de exportar. Si una librería no emite el span requerido, instrumentar manualmente ese tramo y documentar el motivo.
- **Alternativas descartadas:** Un segundo SDK Java duplicaría instrumentación y exportación. Reutilizar el UUID de logs no aporta contexto W3C ni parentesco. Instrumentar Axios globalmente capturaría solicitudes fuera del recorrido.

---

## ADR-058 — Fallo y demora controlados para la demostración local

- **Fecha:** 2026-11-11
- **Estado:** aceptada
- **Contexto:** La demo requiere localizar un fallo de búsqueda en la traza. La autenticación también usa MongoDB y debe seguir operativa.
- **Decisión:** Incorporar en F-039 un control al inicio del acceso de búsqueda a actividades en el adaptador de persistencia. Solo se habilita mediante configuración del entorno local de observabilidad. El fallo simulado genera un span explícito de fallo inyectado y devuelve el error 500 existente. No registrar un comando ni una duración Mongo si el fallo evita la llamada al driver. Una demora opcional antes de esa llamada tiene un span propio y queda fuera del histograma Mongo.
- **Consecuencias:** Fallo desactivado y demora cero por defecto. Las corridas comparables mantienen los mismos valores de ambos controles. La demora artificial se registra como tal en las conclusiones. Los fallos reales de Mongo siguen cubiertos por pruebas de F-035 y F-037.
- **Alternativas descartadas:** Detener Mongo podría impedir la autenticación antes de alcanzar la búsqueda. Un endpoint de control introduciría una superficie HTTP innecesaria.
