# DER — Opción A: normalizado

Modelo conceptual con **entidades separadas** para relaciones 1:1 y agregados independientes. Cada concepto de dominio tiene su propia entidad aunque la relación sea uno a uno.

Ver diccionario de atributos y convenciones en [`../data_model.md`](../data_model.md).

> **Referencia histórica (ADR-013):** esta opción no se implementa. El bloque `USER` conserva el modelo previo (`externalId`, `username`/`phone` únicos, flag `admin`); el modelo vigente está en `../data_model.md` y en [`der-denormalized.md`](der-denormalized.md) — identificador único `id` (UUID) y enum `role` (ADR-037, ADR-038, ADR-039).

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
    VOTING_OPTION ||--o{ VOTE : selectedIn
    USER ||--o{ VOTE : casts

    ACTIVITY ||--o{ NOTIFICATION : causes
    USER ||--o{ NOTIFICATION : receives

    ACTIVITY ||--o{ WEATHER_OBSERVATION : monitoredWith

    USER {
        string id PK
        string externalId UK
        string username UK
        string passwordHash
        string phone UK
        string email UK
        boolean admin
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
        datetime createdAt
        datetime updatedAt
    }

    ACTIVITY_PARTICIPANT {
        string id PK
        string activityId FK
        string userId FK
        datetime joinedAt
        string status
    }

    WEATHER_RULE {
        string id PK
        string activityId FK
        decimal maxRainProbability
        decimal minTemperature
        decimal maxTemperature
        decimal maxWindSpeed
    }

    RESCHEDULING_POLICY {
        string id PK
        string activityId FK
        int maxDaysAfter
        time allowedFrom
        time allowedTo
    }

    VOTING {
        string id PK
        string externalId UK
        string activityId FK
        string status
        datetime openedAt
        datetime closesAt
        int requiredQuorum
    }

    VOTING_OPTION {
        string id PK
        string externalId UK
        string votingId FK
        datetime proposedAt
        string source
    }

    VOTE {
        string id PK
        string externalId UK
        string votingId FK
        string optionId FK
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
| `activityParticipants` | ActivityParticipant |
| `votings` | Voting + VotingOption[] |
| `votes` | Vote |
| `notifications` | Notification |
| `weatherObservations` | WeatherObservation |
| `users` | User |
