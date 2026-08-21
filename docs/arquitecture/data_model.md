# Modelo de datos conceptual (DER)

> Documento vivo mantenido por la skill `architecture-designer`.  
> Modelo conceptual alineado a documentos. Persistencia E2+: **MongoDB** (ADR-017). El DER describe agregados; el mapeo a colecciones Mongo está en [`diagrams/der-denormalized.md`](diagrams/der-denormalized.md).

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
| **`external_id`** | API e integraciones | UUID (GUID) estable, no secuencial, generado al crear el recurso. Aparece en URLs (`/activities/{external_id}`), respuestas JSON y referencias entre clientes (UI, Telegram). Debe ser único (`UK`) e inmutable. |

### Entidades con doble identificador

Expuestas como recursos en la API:

| Entidad | Motivo |
|---------|--------|
| **User** | Rutas y respuestas (`/users/{external_id}/activities`, participantes, votos, notificaciones) |
| **Activity** | Recurso principal; CRUD, búsqueda, sub-recursos, link de invitación |
| **Voting** | Recurso independiente (`/votings/{external_id}/votes`) |
| **VotingOption** | El participante elige alternativa al votar *(opción A; en B embebida con `external_id`)* |
| **Vote** | Respuesta al registrar voto; trazabilidad |
| **Notification** | Listado por usuario |

### User

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno de persistencia (PK). |
| `external_id` | string (UUID) | Identificador público en API e integraciones (UK, inmutable). |
| `username` | string | Nombre de usuario visible y único (UK). Identificador de login (ADR-016). |
| `password_hash` | string | Hash de la contraseña (nunca en claro ni en JWT/API). |
| `phone` | string (E.164) | Teléfono normalizado, único (UK). Incluido como claim en JWT. |
| `email` | string | Correo electrónico, único (UK). Incluido como claim en JWT. |
| `admin` | boolean | `false` por defecto. `true` solo vía actualización directa en base. Incluido como claim booleano en JWT. |
| `created_at` | datetime | Primer alta del usuario en el sistema. |

Sesión vía **JWT** (ADR-014, ADR-015, ADR-016): claims `sub` (= `external_id`), `username`, `phone`, `email`, `admin`. Login: `username` + `password` (validación: longitud > 2). Registro siempre persiste `admin: false` y `password_hash`. Sin cambio/recuperación de contraseña ni update de usuario en estas entregas. Organizador y participante son capacidades contextuales.

### Entidades solo con `id` interno

| Entidad | Motivo |
|---------|--------|
| **ActivityParticipant** | Acceso vía actividad; sin URL propia *(opción A)* |
| **WeatherRule** | Parte del agregado Activity *(opción A; embebida en B)* |
| **ReschedulingPolicy** | Parte del agregado Activity *(opción A; embebida en B)* |
| **WeatherObservation** | Registro interno de monitoreo |

**Regla de referencias:** las columnas `*_id FK` apuntan al `id` interno. La capa de API traduce hacia/desde `external_id` al serializar.

---

## Entidades clave

| Entidad | Rol |
|---------|-----|
| **User** | Perfil con `username`, `password_hash`, `phone`, `email`; `id` + `external_id`; sesión JWT (ADR-012/014/016) |
| **Activity** | Agregado raíz principal del dominio |
| **ActivityParticipant** | Relación usuario–actividad con estado *(opción A)* |
| **WeatherRule** | Umbrales climáticos por actividad *(opción A)* |
| **ReschedulingPolicy** | Ventana temporal para alternativas *(opción A)* |
| **Voting** | Instancia de votación (una actividad puede tener varias) |
| **VotingOption** | Alternativa de fecha/horario (`source`: automática \| manual) |
| **Vote** | Voto de un participante |
| **WeatherObservation** | Pronóstico usado en monitoreo (auditoría, stats, idempotencia) |
| **Notification** | Evento a enviar o enviado |

---

## Diccionario de atributos

Los atributos se documentan **por concepto de dominio**. **Implementación:** DER **desnormalizado** (ADR-013) — reglas climáticas, política y `participants[]` viven en `Activity`; `options[]` en `Voting`. Ver [`diagrams/der-denormalized.md`](diagrams/der-denormalized.md).

### User

Documentado en convención de identificadores arriba. Atributos: `id`, `external_id`, `username`, `password_hash`, `phone`, `email`, `admin`, `created_at`.

### Activity

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno de persistencia. |
| `external_id` | string (UUID) | Identificador público en API, búsquedas y notificaciones. |
| `organizer_id` | string FK → User.id | Usuario que creó y administra la actividad. |
| `title` | string | Título breve (obligatorio al crear). |
| `description` | string | Detalle libre; puede estar vacío. |
| `activity_type` | string | Tipo o categoría (`outdoor`, `running`, `mixed`); usado en filtros. |
| `location_name` | string | Nombre legible del lugar. |
| `latitude` | decimal | Coordenada para consultas meteorológicas. |
| `longitude` | decimal | Coordenada complementaria. |
| `scheduled_at` | datetime | Fecha y horario planificados (inicio). |
| `min_participants` | int | Mínimo definido por el organizador; criterio futuro de confirmación. |
| `max_participants` | int | Capacidad máxima; inscripción rechazada al alcanzarla (RB-02). |
| `status` | string | `PROPUESTA`, `CONFIRMADA`, `REPROGRAMADA`, `CANCELADA`, `FINALIZADA`. |
| `warning_anticipation` | duration | Anticipación para alertar clima desfavorable (p. ej. `24h` antes de `scheduled_at`). |
| `created_at` | datetime | Momento de creación. |
| `updated_at` | datetime | Última modificación. |

### ActivityParticipant *(opción A)*

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno de la inscripción. |
| `activity_id` | string FK → Activity.id | Actividad en la que participa el usuario. |
| `user_id` | string FK → User.id | Usuario inscripto. |
| `joined_at` | datetime | Momento de inscripción. |
| `status` | string | `ACTIVE`, `LEFT`, `REMOVED`. Historial sin borrar el registro. |

En **opción B**, estos campos viven en `Activity.participants[]` (ver [der-denormalized.md](diagrams/der-denormalized.md)).

### WeatherRule *(opción A; atributos en Activity en opción B)*

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno. |
| `activity_id` | string FK → Activity.id | Actividad regida (relación 1:1). |
| `max_rain_probability` | decimal | Probabilidad máxima de lluvia aceptable (0–100 %). |
| `min_temperature` | decimal | Temperatura mínima aceptable (p. ej. °C). |
| `max_temperature` | decimal | Temperatura máxima aceptable. |
| `max_wind_speed` | decimal | Velocidad máxima de viento aceptable (p. ej. km/h). |

### ReschedulingPolicy *(opción A; atributos en Activity en opción B)*

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno. |
| `activity_id` | string FK → Activity.id | Actividad regida (relación 1:1). |
| `max_days_after` | int | Días máximos hacia adelante para buscar alternativas. |
| `allowed_from` | time | Hora mínima del día para alternativas (p. ej. `10:00`). |
| `allowed_to` | time | Hora máxima del día para alternativas (p. ej. `20:00`). |

### Voting

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno de persistencia. |
| `external_id` | string (UUID) | Identificador público en API. |
| `activity_id` | string FK → Activity.id | Actividad que originó la votación. |
| `status` | string | `OPEN`, `CLOSED`, `RESOLVED`. |
| `opened_at` | datetime | Apertura (típicamente al detectar clima desfavorable). |
| `closes_at` | datetime | Límite para votar; al vencer ejecuta `CerrarVotacion`. |
| `required_quorum` | decimal | **Quórum mínimo requerido** para validar el resultado. Unidad pendiente: cantidad absoluta de votos o porcentaje de participantes. |

### VotingOption *(opción A; elementos de `Voting.options[]` en opción B)*

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno. |
| `external_id` | string (UUID) | Identificador público; el cliente lo envía al votar. |
| `voting_id` | string FK → Voting.id | Votación a la que pertenece. |
| `proposed_at` | datetime | Fecha/horario alternativo propuesto. |
| `source` | string | `AUTOMATIC` (sistema, clima favorable) o `MANUAL` (organizador). |

### Vote

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno. |
| `external_id` | string (UUID) | Identificador público del voto. |
| `voting_id` | string FK → Voting.id | Votación en la que se emitió. |
| `option_id` | string FK → VotingOption.id | Alternativa elegida *(opción A)*. |
| `option_external_id` | string FK | Alternativa elegida *(opción B, referencia a elemento embebido)*. |
| `user_id` | string FK → User.id | Participante que votó (RB-06). |
| `created_at` | datetime | Momento del voto. |

### WeatherObservation

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno. |
| `activity_id` | string FK → Activity.id | Actividad evaluada en el ciclo de monitoreo. |
| `forecast_for` | datetime | Fecha/horario del pronóstico evaluado. |
| `fetched_at` | datetime | Momento de obtención del pronóstico. |
| `rain_probability` | decimal | Probabilidad de lluvia normalizada usada en evaluación. |
| `temperature` | decimal | Temperatura normalizada. |
| `wind_speed` | decimal | Velocidad de viento normalizada. |
| `evaluation_result` | string | `ACCEPTABLE`, `UNFAVORABLE`, `UNKNOWN` (proveedor no disponible). |

### Notification

| Atributo | Tipo | Descripción |
|----------|------|-------------|
| `id` | string | Identificador interno. |
| `external_id` | string (UUID) | Identificador público en listados del usuario. |
| `user_id` | string FK → User.id | Destinatario. |
| `activity_id` | string FK → Activity.id | Actividad origen del evento. |
| `type` | string | `UNFAVORABLE_WEATHER`, `VOTING_OPENED`, `RESCHEDULED`, `CANCELLED`, etc. |
| `status` | string | `PENDING`, `SENT`, `FAILED`. |
| `created_at` | datetime | Generación de la notificación. |
| `sent_at` | datetime | Confirmación de envío; null si pendiente o falló. |
