# DER — Opción B: desnormalizado (agregados)

Modelo conceptual que **colapsa relaciones 1:1 y agregados fuertemente acoplados** dentro de la entidad raíz. Orientado a documentos NoSQL y lecturas en un solo acceso.

Ver diccionario de atributos y convenciones en [`../data_model.md`](../data_model.md).

## Fusiones respecto a la opción A

| Origen (opción A) | Destino | Motivo |
|-------------------|---------|--------|
| `WeatherRule` | `Activity` | Relación 1:1; siempre se configura y consulta junto con la actividad |
| `ReschedulingPolicy` | `Activity` | Relación 1:1; mismo ciclo de vida que la actividad |
| `ActivityParticipant` | `Activity.participants[]` | Siempre se accede vía actividad; volumen acotado por `max_participants` |
| `VotingOption` | `Voting.options[]` | Siempre se listan con la votación; volumen acotado de alternativas |

**Sin fusionar** (permanecen como entidades separadas):

| Entidad | Motivo de mantener separada |
|---------|----------------------------|
| `Vote` | Escrituras concurrentes, unicidad `voting_id + user_id`, ciclo de vida independiente del documento Voting |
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
    ACTIVITY ||--o{ WEATHER_OBSERVATION : monitored_with

    VOTING ||--o{ VOTE : receives

    USER {
        string id PK
        string external_id UK
        string username UK
        string password_hash
        string phone UK
        string email UK
        boolean admin
        datetime created_at
    }

    ACTIVITY {
        string id PK
        string external_id UK
        string organizer_id FK
        string title
        string description
        string activity_type
        string location_name
        decimal latitude
        decimal longitude
        datetime scheduled_at
        int min_participants
        int max_participants
        string status
        duration warning_anticipation
        decimal max_rain_probability
        decimal min_temperature
        decimal max_temperature
        decimal max_wind_speed
        int max_days_after
        time allowed_from
        time allowed_to
        json participants
        datetime created_at
        datetime updated_at
    }

    VOTING {
        string id PK
        string external_id UK
        string activity_id FK
        string status
        datetime opened_at
        datetime closes_at
        decimal required_quorum
        json options
    }

    VOTE {
        string id PK
        string external_id UK
        string voting_id FK
        string option_external_id FK
        string user_id FK
        datetime created_at
    }

    WEATHER_OBSERVATION {
        string id PK
        string activity_id FK
        datetime forecast_for
        datetime fetched_at
        decimal rain_probability
        decimal temperature
        decimal wind_speed
        string evaluation_result
    }

    NOTIFICATION {
        string id PK
        string external_id UK
        string user_id FK
        string activity_id FK
        string type
        string status
        datetime created_at
        datetime sent_at
    }
```

## Estructuras embebidas

### `Activity.participants[]`

Cada elemento reemplaza a un registro de `ActivityParticipant`:

| Campo | Tipo | Descripción |
|-------|------|-------------|
| `user_id` | string FK → User.id | Participante inscripto |
| `joined_at` | datetime | Momento de inscripción |
| `status` | string | `ACTIVE`, `LEFT`, `REMOVED` |

### `Voting.options[]`

Cada elemento reemplaza a un registro de `VotingOption`:

| Campo | Tipo | Descripción |
|-------|------|-------------|
| `external_id` | string (UUID) | Identificador público de la alternativa |
| `proposed_at` | datetime | Fecha/horario alternativo propuesto |
| `source` | string | `AUTOMATIC` o `MANUAL` |

En `Vote`, la referencia pasa de `option_id` (interno) a `option_external_id` porque las opciones ya no tienen fila propia.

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
| `weather_observations` | WeatherObservation |
| `users` | User (`admin` boolean, default `false`; `password_hash`) |

**Índices recomendados adicionales:** `activities.participants.user_id` (multikey) para soportar HU-12 ("mis actividades") sin escanear toda la colección.
