# DER — Opción B: desnormalizado (agregados)

Modelo conceptual que **colapsa relaciones 1:1 y agregados fuertemente acoplados** dentro de la entidad raíz. Orientado a documentos NoSQL y lecturas en un solo acceso.

Ver diccionario de atributos y convenciones en [`../data_model.md`](../data_model.md).

## Fusiones respecto a la opción A

| Origen (opción A) | Destino | Motivo |
|-------------------|---------|--------|
| `WeatherRule` | `Activity` | Relación 1:1; siempre se configura y consulta junto con la actividad |
| `ReschedulingPolicy` | `Activity` | Relación 1:1; mismo ciclo de vida que la actividad |
| `ActivityParticipant` | `Activity.participants[]` | Siempre se accede vía actividad; volumen acotado por `maxParticipants` |
| `VotingOption` | `Voting.options[]` | Siempre se listan con la votación; volumen acotado de alternativas |

**Sin fusionar** (permanecen como entidades separadas):

| Entidad | Motivo de mantener separada |
|---------|----------------------------|
| `Vote` | Escrituras concurrentes, unicidad `votingId + userId`, ciclo de vida independiente del documento Voting |
| `WeatherObservation` | Histórico 1:N que crece con el monitoreo; no pertenece al agregado Activity en lectura/escritura conjunta |
| `Notification` | Muchas por usuario/actividad, entrega asíncrona e historial independiente |

## Diagrama

```mermaid
erDiagram
    USER ||--o{ ACTIVITY : organizes
    USER ||--o{ VOTE : casts
    USER ||--o{ NOTIFICATION : receives

    ACTIVITY ||--o{ VOTING : generates
    ACTIVITY ||--o{ NOTIFICATION : causes
    ACTIVITY ||--o{ WEATHER_OBSERVATION : monitoredWith

    VOTING ||--o{ VOTE : receives

    USER {
        uuid id PK
        string username
        string passwordHash
        string phone
        string email UK
        enum role
        datetime createdAt
    }

    ACTIVITY {
        string id PK
        string externalId UK
        string organizerId FK
        string title
        string description
        string activityType
        string locationName
        decimal latitude
        decimal longitude
        datetime scheduledAt
        int minParticipants
        int maxParticipants
        string status
        duration warningAnticipation
        int joinClosesHoursBefore
        int leaveClosesHoursBefore
        int votingClosesHoursBefore
        int requiredQuorum
        decimal maxRainProbability
        decimal minTemperature
        decimal maxTemperature
        decimal maxWindSpeed
        int maxDaysAfter
        time allowedFrom
        time allowedTo
        json participants
        datetime createdAt
        datetime updatedAt
    }

    VOTING {
        string id PK
        string externalId UK
        string activityId FK
        string status
        datetime openedAt
        datetime closesAt
        int requiredQuorum
        json options
    }

    VOTE {
        string id PK
        string externalId UK
        string votingId FK
        string optionExternalId FK
        string userId FK
        datetime createdAt
    }

    WEATHER_OBSERVATION {
        string id PK
        string activityId FK
        datetime forecastFor
        datetime fetchedAt
        decimal rainProbability
        decimal temperature
        decimal windSpeed
        string evaluationResult
        string source
    }

    NOTIFICATION {
        string id PK
        string externalId UK
        string userId FK
        string activityId FK
        string type
        string status
        datetime createdAt
        datetime sentAt
    }
```

## Estructuras embebidas

### `Activity.participants[]`

Cada elemento reemplaza a un registro de `ActivityParticipant`:

| Campo | Tipo | Descripción |
|-------|------|-------------|
| `userId` | string (UUID) FK → User.id | Participante inscripto |
| `joinedAt` | datetime | Momento de inscripción |

### `Voting.options[]`

Cada elemento reemplaza a un registro de `VotingOption`:

| Campo | Tipo | Descripción |
|-------|------|-------------|
| `externalId` | string (UUID) | Identificador público de la alternativa |
| `proposedAt` | datetime | Fecha/horario propuesto |
| `source` | string | `AUTOMATIC`, `MANUAL` o `KEEP` |

En `Vote`, la referencia pasa de `optionId` (interno) a `optionExternalId` porque las opciones ya no tienen fila propia.

## Características

| Aspecto | Descripción |
|---------|-------------|
| **Entidades** | 6 tablas/conceptos (4 menos que la opción A) |
| **Ventaja** | Una lectura trae actividad completa (reglas, política, participantes) o votación con alternativas |
| **Costo** | Actualizar un participante u opción implica escribir el documento padre; consultas inversas (p. ej. "todas mis actividades") requieren índice secundario o vista materializada |

## Mapeo MongoDB (ADR-017)

| Colección | Contenido |
|-----------|-----------|
| `activities` | Activity (incluye reglas climáticas, política de reprogramación y `participants[]`) |
| `votings` | Voting (incluye `options[]`) |
| `votes` | Vote |
| `notifications` | Notification |
| `weatherObservations` | WeatherObservation. Índice TTL sobre `fetchedAt`, 90 días (ADR-046) |
| `weatherUsageCounters` | Documento único de conteos acumulados de clima (ADR-046). No se expone en la API |
| `users` | User (`_id` = UUID de dominio, ADR-037; `role` enum `USER`/`ADMIN`, default `USER`; `passwordHash`) |

**Índices recomendados adicionales:** `activities.participants.userId` (multikey) para soportar HU-12 ("mis actividades") sin escanear toda la colección. En `users` el único índice propio es el único de `email`: el `_id` ya cubre el identificador, y `username` y `phone` dejaron de ser únicos (ADR-039).
