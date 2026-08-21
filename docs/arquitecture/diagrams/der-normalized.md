# DER — Opción A: normalizado

Modelo conceptual con **entidades separadas** para relaciones 1:1 y agregados independientes. Cada concepto de dominio tiene su propia entidad aunque la relación sea uno a uno.

Ver diccionario de atributos y convenciones en [`../data_model.md`](../data_model.md).

## Diagrama

```mermaid
erDiagram
    USER ||--o{ ACTIVITY : organizes
    USER ||--o{ ACTIVITY_PARTICIPANT : participates
    ACTIVITY ||--o{ ACTIVITY_PARTICIPANT : has

    ACTIVITY ||--|| WEATHER_RULE : defines
    ACTIVITY ||--|| RESCHEDULING_POLICY : defines

    ACTIVITY ||--o{ VOTING : generates
    VOTING ||--|{ VOTING_OPTION : contains
    VOTING ||--o{ VOTE : receives
    VOTING_OPTION ||--o{ VOTE : selected_in
    USER ||--o{ VOTE : casts

    ACTIVITY ||--o{ NOTIFICATION : causes
    USER ||--o{ NOTIFICATION : receives

    ACTIVITY ||--o{ WEATHER_OBSERVATION : monitored_with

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
        datetime created_at
        datetime updated_at
    }

    ACTIVITY_PARTICIPANT {
        string id PK
        string activity_id FK
        string user_id FK
        datetime joined_at
        string status
    }

    WEATHER_RULE {
        string id PK
        string activity_id FK
        decimal max_rain_probability
        decimal min_temperature
        decimal max_temperature
        decimal max_wind_speed
    }

    RESCHEDULING_POLICY {
        string id PK
        string activity_id FK
        int max_days_after
        time allowed_from
        time allowed_to
    }

    VOTING {
        string id PK
        string external_id UK
        string activity_id FK
        string status
        datetime opened_at
        datetime closes_at
        decimal required_quorum
    }

    VOTING_OPTION {
        string id PK
        string external_id UK
        string voting_id FK
        datetime proposed_at
        string source
    }

    VOTE {
        string id PK
        string external_id UK
        string voting_id FK
        string option_id FK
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

## Características

| Aspecto | Descripción |
|---------|-------------|
| **Entidades** | 10 tablas/conceptos independientes |
| **Relaciones 1:1** | `WeatherRule` y `ReschedulingPolicy` como entidades propias vinculadas a `Activity` |
| **Participantes** | Entidad puente `ActivityParticipant` entre `User` y `Activity` |
| **Opciones de votación** | Entidad `VotingOption` separada de `Voting` |
| **Ventaja** | Modelo explícito, fácil de razonar en dominio relacional; cada concepto evoluciona por separado |
| **Costo** | Más joins o lecturas compuestas; en NoSQL requiere embeber al persistir de todos modos |

## Mapeo NoSQL sugerido

Aunque el DER es normalizado, la persistencia puede embeber agregados 1:1:

| Colección | Contenido |
|-----------|-----------|
| `activities` | Activity + WeatherRule + ReschedulingPolicy |
| `activity_participants` | ActivityParticipant |
| `votings` | Voting + VotingOption[] |
| `votes` | Vote |
| `notifications` | Notification |
| `weather_observations` | WeatherObservation |
| `users` | User |
