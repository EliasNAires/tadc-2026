# Modelo de datos conceptual (DER)

> Documento vivo mantenido por la skill `architecture-designer`.  
> Modelo conceptual alineado a documentos. Persistencia: **MongoDB 7.0** (ADR-017, ADR-025); en dev se levanta vía `spring-boot-docker-compose` (ADR-026); tests con Testcontainers. El DER describe agregados; el mapeo a colecciones Mongo está en [`diagrams/der-denormalized.md`](diagrams/der-denormalized.md). Consultas que combinan o agregan datos de varias colecciones (p. ej. estadísticas de administración) se resuelven con el Aggregation Framework de Mongo, no en la aplicación (ADR-028).

---

## Alternativas de DER

Existen dos variantes del diagrama. **Implementación:** opción B (ADR-013) sobre MongoDB (ADR-017).

| | [Opción A — Normalizado](diagrams/der-normalized.md) | [Opción B — Desnormalizado](diagrams/der-denormalized.md) |
|---|------------------------------------------------------|----------------------------------------------------------|
| **Enfoque** | Entidad por concepto de dominio | Agregados con datos embebidos |
| **Entidades** | 10 | 6 |
| **1:1 separadas** | `WeatherRule`, `ReschedulingPolicy` | Fusionadas en `Activity` |
| **Participantes** | `ActivityParticipant` (entidad puente) | `Activity.participants[]` embebido |
| **Opciones de votación** | `VotingOption` (entidad) | `Voting.options[]` embebido |
| **Ideal para** | Razonamiento de dominio explícito, evolución independiente de conceptos | Lecturas en un acceso, documentos NoSQL compactos |
| **Trade-off** | Más entidades; en NoSQL se embebe igual al persistir | Escrituras parciales más costosas; consultas inversas requieren índices |

---

## Convención de identificadores

| Identificador | Ámbito | Descripción |
|---------------|--------|-------------|
| **`id`** | Persistencia interna | Clave primaria opaca para la base de datos (p. ej. ObjectId, entero autoincremental). Usada en FK y joins internos. **No se expone** en la API REST ni en integraciones externas. |
| **`externalId`** | API e integraciones | UUID (GUID) estable, no secuencial, generado al crear el recurso. Aparece en URLs (`/api/activities/{externalId}`), respuestas JSON y referencias entre clientes (UI, Telegram). Debe ser único (`UK`) e inmutable. |

> **Excepción — `User` (ADR-037):** `User` **no** sigue esta convención. Tiene un **único** identificador `id` de tipo UUID, generado en el dominio (no por la base) y expuesto tal cual en la API como `id`. El motivo es que ese id viaja en el claim `sub` del JWT: si lo generara la base, cambiaría de forma al cambiar de adaptador de persistencia y rompería los tokens ya emitidos. En MongoDB ese UUID es el `_id` del documento.

### Entidades con doble identificador

Expuestas como recursos en la API:

| Entidad | Motivo |
|---------|--------|
| **Activity** | Recurso principal; CRUD, búsqueda, sub-recursos, link de invitación |
| **Voting** | Recurso independiente (`/api/votings/{externalId}/votes`) |
| **VotingOption** | El participante elige alternativa al votar *(opción A; en B embebida con `externalId`)* |
| **Vote** | Respuesta al registrar voto; trazabilidad |
| **Notification** | Listado por usuario |

### User

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string (UUID) | **Único** identificador (PK y valor expuesto en API). Generado en el dominio, no por la base (ADR-037). Es el `sub` del JWT y el destino de todas las FK de usuario. |
| `username` | string | Nombre visible. **Derivado** de la parte del email anterior a la `@` en el alta (ADR-039). No es único, no se valida y no identifica a nadie: es un dato de display. |
| `passwordHash` | string | Hash de la contraseña (nunca en claro ni en JWT/API). |
| `phone` | string (E.164) | Teléfono. **Opcional** y no único; el signup no lo pide (ADR-039). |
| `email` | string | Correo electrónico, único (UK), normalizado a `trim().toLowerCase()`. Es la credencial de login (ADR-027) y el único dato que el alta exige junto con la contraseña (ADR-039). |
| `role` | enum | `USER` o `ADMIN` (ADR-038). `USER` por defecto; `ADMIN` solo vía actualización directa en base. |
| `createdAt` | datetime | Primer alta del usuario en el sistema. |
| `weatherProvider` | enum | `CURRENT` o `LEGACY` (F-029). Proveedor de clima que la aplicación usa para este usuario: `CURRENT` es la cadena de F-008, `LEGACY` el binario heredado de F-028. El alta lo persiste en `CURRENT` y no lo pide (ADR-039, ADR-048); un documento **sin el campo** se lee como `CURRENT` y no se migra (ADR-048). |

Sesión vía **JWT** (ADR-014, ADR-022, ADR-040): claims `sub` (= `User.id`), `role` e `iat`, sin `exp`. El claim `role` viaja para el front; **el backend no lo lee**: el rol y la identidad se resuelven contra el repositorio en cada request, y ese lookup es el mecanismo de revocación (ADR-041). Alta: **`POST /api/auth/signup`** con solo `email` + `password` (validación: longitud > 2), persistiendo `role: USER`, `passwordHash` y `weatherProvider: CURRENT` (ADR-048). Login: **`email`** + `password` (ADR-027). Esquema simple: sin confirmación de email, sin protección CSRF (ADR-027). Sin cambio/recuperación de contraseña ni update de usuario en estas entregas. Organizador y participante son capacidades contextuales.

### Entidades solo con `id` interno

| Entidad | Motivo |
|---------|--------|
| **ActivityParticipant** | Acceso vía actividad; sin URL propia *(opción A)* |
| **WeatherRule** | Parte del agregado Activity *(opción A; embebida en B)* |
| **ReschedulingPolicy** | Parte del agregado Activity *(opción A; embebida en B)* |
| **WeatherObservation** | Registro interno de monitoreo |
| **WeatherUsageCounters** | Contador interno de consultas de clima (ADR-046) |

**Regla de referencias:** las FKs (`activityId`, `votingId`, …) apuntan al `id` interno de la entidad referenciada, que la API no expone: en URLs y JSON se usa `externalId`. Las FKs **a usuario** (`organizerId`, `userId`) son la excepción: apuntan al `id` (UUID) de `User`, que es a la vez interno y público (ADR-037). Naming **camelCase** en API y persistencia (ADR-021).

---

## Entidades clave

| Entidad | Rol |
|---------|-----|
| **User** | Perfil con `username` (derivado), `passwordHash`, `phone` opcional, `email` (UK) y `role`; identificador único `id` (UUID); sesión JWT; alta y login por `email` (ADR-037/038/039/040) |
| **Activity** | Agregado raíz principal del dominio |
| **ActivityParticipant** | Relación usuario–actividad con estado *(opción A)* |
| **WeatherRule** | Umbrales climáticos por actividad *(opción A)* |
| **ReschedulingPolicy** | Ventana temporal para alternativas *(opción A)* |
| **Voting** | Instancia de votación (una actividad puede tener varias) |
| **VotingOption** | Alternativa de fecha/horario (`source`: automática \| manual) |
| **Vote** | Voto de un participante |
| **WeatherObservation** | Pronóstico usado en monitoreo (auditoría reciente, idempotencia). Vence a los 90 días (ADR-046) |
| **WeatherUsageCounters** | Contador interno acumulado de consultas de clima; fuente de la estadística admin (ADR-046) |
| **Notification** | Evento a enviar o enviado |

---

## Diccionario de atributos

Los atributos se documentan **por concepto de dominio**. **Implementación:** DER **desnormalizado** (ADR-013) — reglas climáticas, política y `participants[]` viven en `Activity`; `options[]` en `Voting`. Ver [`diagrams/der-denormalized.md`](diagrams/der-denormalized.md).

**Tiempos (ADR-047):** `datetime` es un instante en UTC (persistencia y API). `time` y los días de calendario (filtros por fecha, "hoy") se interpretan en hora de Buenos Aires (`America/Argentina/Buenos_Aires`).

### User

Documentado en convención de identificadores arriba. Atributos: `id` (UUID, único), `username`, `passwordHash`, `phone`, `email`, `role`, `createdAt`, `weatherProvider`.

### Activity

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno de persistencia. |
| `externalId` | string (UUID) | Identificador público en API, búsquedas y notificaciones. |
| `organizerId` | string (UUID) FK → User.id | Usuario que creó y administra la actividad. |
| `title` | string | Título breve (obligatorio al crear). |
| `description` | string | Detalle libre; puede estar vacío. |
| `activityType` | string (catálogo cerrado) | `AIRE_LIBRE` \| `TECHADA` \| `MIXTA` (ADR-036, consigna §3.1); usado en filtros por igualdad exacta. Extensible agregando valores a la whitelist del validador, sin migración de datos. |
| `locationName` | string | Nombre legible del lugar. |
| `latitude` | decimal | Coordenada para consultas meteorológicas. **Obligatoria** en el alta (ADR-034). |
| `longitude` | decimal | Coordenada complementaria. **Obligatoria** en el alta (ADR-034). |
| `scheduledAt` | datetime | Fecha y horario planificados (inicio). |
| `minParticipants` | int | Mínimo definido por el organizador; criterio de confirmación automática (ADR-024). |
| `maxParticipants` | int | Capacidad máxima; inscripción rechazada al alcanzarla (RB-02). |
| `status` | string | `PROPUESTA`, `CONFIRMADA`, `REPROGRAMADA`, `CANCELADA`, `FINALIZADA`. |
| `warningAnticipation` | duration | Anticipación para alertar clima desfavorable (p. ej. `PT24H` antes de `scheduledAt`). Define el inicio de la ventana de monitoreo (ADR-032). |
| `joinClosesHoursBefore` | int | Horas antes de `scheduledAt` en que deja de aceptarse join (ADR-031). Configurable al crear. |
| `leaveClosesHoursBefore` | int | Horas antes de `scheduledAt` en que deja de aceptarse leave y cancelación manual (ADR-031). Configurable al crear. |
| `votingClosesHoursBefore` | int | Horas antes de `scheduledAt` en que cierra una votación abierta (ADR-019). Configurable al crear. |
| `requiredQuorum` | int | Votos mínimos absolutos para que una opción gane (ADR-019). Configurable al crear. |
| `createdAt` | datetime | Momento de creación. |
| `updatedAt` | datetime | Última modificación. |

### ActivityParticipant *(opción A)*

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno de la inscripción. |
| `activityId` | string FK → Activity.id | Actividad en la que participa el usuario. |
| `userId` | string (UUID) FK → User.id | Usuario inscripto. |
| `joinedAt` | datetime | Momento de inscripción. |
| `status` | string | *(Obsoleto)* No se utiliza en la opción B (los participantes se eliminan físicamente del array). |

En **opción B**, estos campos viven en `Activity.participants[]` (salvo `status`, ver [der-denormalized.md](diagrams/der-denormalized.md)).

### WeatherRule *(opción A; atributos en Activity en opción B)*

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno. |
| `activityId` | string FK → Activity.id | Actividad regida (relación 1:1). |
| `maxRainProbability` | decimal | Probabilidad máxima de lluvia aceptable (0–100 %). |
| `minTemperature` | decimal | Temperatura mínima aceptable (p. ej. °C). |
| `maxTemperature` | decimal | Temperatura máxima aceptable. |
| `maxWindSpeed` | decimal | Velocidad máxima de viento aceptable (p. ej. km/h). |

### ReschedulingPolicy *(opción A; atributos en Activity en opción B)*

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno. |
| `activityId` | string FK → Activity.id | Actividad regida (relación 1:1). |
| `maxDaysAfter` | int | Días máximos hacia adelante para buscar alternativas. |
| `allowedFrom` | time | Hora mínima del día para alternativas, en hora de Buenos Aires (p. ej. `10:00`; ADR-047). |
| `allowedTo` | time | Hora máxima del día para alternativas, en hora de Buenos Aires (p. ej. `20:00`; ADR-047). |

### Voting

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno de persistencia. |
| `externalId` | string (UUID) | Identificador público en API. |
| `activityId` | string FK → Activity.id | Actividad que originó la votación. |
| `status` | string | `OPEN`, `CLOSED`, `RESOLVED`. |
| `openedAt` | datetime | Apertura (típicamente al detectar clima desfavorable). |
| `closesAt` | datetime | Límite para votar; `scheduledAt − votingClosesHoursBefore` al abrir (ADR-019). |
| `requiredQuorum` | int | Copia del quórum absoluto de la actividad al abrir (ADR-019). |

### VotingOption *(opción A; elementos de `Voting.options[]` en opción B)*

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno. |
| `externalId` | string (UUID) | Identificador público; el cliente lo envía al votar. |
| `votingId` | string FK → Voting.id | Votación a la que pertenece. |
| `proposedAt` | datetime | Fecha/horario propuesto; si `source = KEEP`, el `scheduledAt` vigente. |
| `source` | string | `AUTOMATIC`, `MANUAL` o `KEEP` (mantener fecha original; ADR-019). |

### Vote

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno. |
| `externalId` | string (UUID) | Identificador público del voto. |
| `votingId` | string FK → Voting.id | Votación en la que se emitió. |
| `optionId` | string FK → VotingOption.id | Alternativa elegida *(opción A)*. |
| `optionExternalId` | string FK | Alternativa elegida *(opción B, referencia a elemento embebido)*. |
| `userId` | string (UUID) FK → User.id | Participante que votó (RB-06). |
| `createdAt` | datetime | Primer voto. |
| `updatedAt` | datetime | Último cambio de opción (ADR-019). |

### WeatherObservation

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno. |
| `activityId` | string FK → Activity.id | Actividad evaluada en el ciclo de monitoreo. |
| `forecastFor` | datetime | Fecha/horario del pronóstico evaluado. |
| `fetchedAt` | datetime | Momento de obtención del pronóstico. Mongo elimina el documento a los 90 días de este instante (ADR-046). |
| `rainProbability` | decimal | Probabilidad de lluvia normalizada usada en evaluación. |
| `temperature` | decimal | Temperatura normalizada. |
| `windSpeed` | decimal | Velocidad de viento normalizada. |
| `evaluationResult` | string | `ACCEPTABLE`, `UNFAVORABLE`, `UNKNOWN` (proveedor no disponible). |
| `source` | enum | Origen de la consulta: `CACHE`, `OPEN_METEO`, `OPENWEATHERMAP`, `VISUALCROSSING`, `LEGACY`. |

La métrica admin de consultas no es el `count()` de esta colección. Sale del contador acumulado de abajo.

### WeatherUsageCounters

Documento único interno. No es recurso de API. Colección `weatherUsageCounters` (ADR-046).

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Clave fija del documento de plataforma. |
| `total` | number | Consultas de clima persistidas, acumuladas. No baja cuando vence una observación. |
| `bySource` | map | Conteo acumulado por `source` (`CACHE`, `OPEN_METEO`, `OPENWEATHERMAP`, `VISUALCROSSING`, `LEGACY`). |

`weatherObservationsCached` = `total` − suma de `OPEN_METEO`, `OPENWEATHERMAP`, `VISUALCROSSING` y `LEGACY`.

### HttpClientStatusPoint

Colección `httpClientStatusPoints` (F-032). No es recurso de API. Un documento por cada cambio de estado del circuit breaker de un cliente HTTP.

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `at` | datetime | Momento de la transición. |
| `client` | string | `open-meteo`, `openweathermap`, `visualcrossing`, `legacy-weather` o `telegram`. |
| `circuitBreaker` | string | `CLOSED`, `OPEN` o `HALF_OPEN` después del cambio. |

El estado actual, los errores y el hit ratio de las cachés no se persisten: viven en el proceso.

### Notification

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno. |
| `externalId` | string (UUID) | Identificador público en listados del usuario. |
| `userId` | string (UUID) FK → User.id | Destinatario. |
| `activityId` | string FK → Activity.id | Actividad origen del evento. |
| `type` | string | `UNFAVORABLE_WEATHER`, `VOTING_OPENED`, `RESCHEDULED`, `CANCELLED`, etc. |
| `status` | string | `PENDING`, `SENT`, `FAILED`. |
| `createdAt` | datetime | Generación de la notificación. |
| `sentAt` | datetime | Confirmación de envío; null si pendiente o falló. |
