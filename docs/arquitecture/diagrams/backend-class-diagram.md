# Diagramas de clases del backend — PlanCast

> Vista lógica propuesta para Java 21 + Spring Boot 4.1.1. Los diagramas se separan por capa para mantenerlos legibles. Están alineados con la arquitectura en capas, el DER desnormalizado y los ADR vigentes.
>
> **Objetos por capa (ADR-029):** `*Request`/`*Response` (api) → `*Command`/query (application) → agregados y value objects (domain) ↔ documentos + `DocumentMapper` (infra). No hace falta un mapper por cada campo; agrupar por agregado o usar MapStruct.

## Mapa de capas

Este mapa solo muestra la dirección permitida de las dependencias.

```mermaid
flowchart LR
    API[API REST]
    APP[Aplicación]
    DOMAIN[Dominio]
    PORTS[Puertos]
    INFRA[Infraestructura]

    API --> APP
    APP --> DOMAIN
    APP --> PORTS
    INFRA -. implementa .-> PORTS
    INFRA --> APP
```

## 1. Capa API

Los controllers traducen HTTP y JWT a comandos de aplicación. No contienen reglas de negocio.

```mermaid
classDiagram
direction LR

class AuthController {
    +signup(SignupRequest) TokenResponse
    +login(LoginRequest) TokenResponse
}
class ActivityController {
    +create(CreateActivityRequest) ActivityResponse
    +join(UUID) void
    +leave(UUID) void
    +getWeather(UUID) WeatherResponse
}
class VotingController {
    +vote(UUID, VoteRequest) VoteResponse
    +addManualOption(UUID, OptionRequest) VotingOptionResponse
}
class NotificationController {
    +getMine(ReadFilter) List
    +markAsRead(UUID) void
}
class UserController {
    +getMyActivities(ActivityRoleFilter) List
}
class AdminController {
    +getStatistics() PlatformStatistics
}

class AuthService {
    <<application>>
}
class ActivityService {
    <<application>>
}
class ParticipationService {
    <<application>>
}
class WeatherService {
    <<application>>
}
class VotingService {
    <<application>>
}
class NotificationService {
    <<application>>
}
class StatisticsService {
    <<application>>
}

AuthController --> AuthService
ActivityController --> ActivityService
ActivityController --> ParticipationService
ActivityController --> WeatherService
VotingController --> VotingService
NotificationController --> NotificationService
UserController --> ActivityService
AdminController --> StatisticsService
```

## 2. Capa de aplicación

Orquesta los casos de uso. Depende del dominio y de interfaces, nunca de MongoDB ni del proveedor meteorológico concreto.

```mermaid
classDiagram
direction TB

class AuthService {
    +signup(SignupUserCommand) Token
    +login(LoginUserCommand) Token
}
class ActivityService {
    +create(CreateActivityCommand) Activity
    +get(UUID) Activity
    +search(ActivityFilters) Page
    +getForUser(UserId, ActivityRoleFilter) List
}
class ParticipationService {
    +join(ActivityId, UserId) void
    +leave(ActivityId, UserId) void
}
class WeatherService {
    +forecastFor(Activity) EvaluatedForecast
    +forecastsForRescheduling(Activity) List
}
class VotingService {
    +openFor(Activity, List) Voting
    +addManualOption(VotingId, ProposedSlot, UserId) VotingOption
    +registerVote(VotingId, OptionId, UserId) Vote
    +close(VotingId) VotingResolution
}
class NotificationService {
    +createForParticipants(ActivityId, NotificationType) void
    +getForUser(UserId, ReadFilter) List
    +markAsRead(NotificationId, UserId) void
    +deliverPending() void
}
class StatisticsService {
    +getPlatformStatistics() PlatformStatistics
}

class Repositories {
    <<persistence ports>>
}
class ExternalServices {
    <<integration ports>>
}
class DomainModel {
    <<domain>>
}

AuthService --> Repositories
AuthService --> ExternalServices
ActivityService --> Repositories
ActivityService --> DomainModel
ParticipationService --> Repositories
ParticipationService --> DomainModel
WeatherService --> Repositories
WeatherService --> ExternalServices
WeatherService --> DomainModel
VotingService --> Repositories
VotingService --> DomainModel
NotificationService --> Repositories
NotificationService --> ExternalServices
StatisticsService --> Repositories
```

## 3. Capa de dominio

### 3.1 Actividades y clima

`Activity` es el agregado raíz. Las reglas, la política y los participantes se almacenan embebidos.

```mermaid
classDiagram
direction LR

class User {
    <<aggregate root>>
    -UUID id
    -String username
    -String passwordHash
    -Phone phone
    -Email email
    -Role role
}
class Role {
    <<enumeration>>
    USER
    ADMIN
}
class Activity {
    <<aggregate root>>
    -ActivityId id
    -UUID externalId
    -UserId organizerId
    -String title
    -ActivityType type
    -Instant scheduledAt
    -int minParticipants
    -int maxParticipants
    -ActivityStatus status
    -Duration warningAnticipation
    -int joinClosesHoursBefore
    -int leaveClosesHoursBefore
    +join(UserId) void
    +leave(UserId) void
    +reprogram(Instant) void
    +cancel() void
    +finish() void
}
class ActivityParticipant {
    <<embedded value>>
    -UserId userId
    -Instant joinedAt
    -ParticipantStatus status
}
class WeatherRule {
    <<embedded value>>
    -decimal maxRainProbability
    -decimal minTemperature
    -decimal maxTemperature
    -decimal maxWindSpeed
}
class ReschedulingPolicy {
    <<embedded value>>
    -int maxDaysAfter
    -LocalTime allowedFrom
    -LocalTime allowedTo
    +allows(ProposedSlot, Instant) boolean
}
class Location {
    <<value object>>
    -String name
    -decimal latitude
    -decimal longitude
}
class Forecast {
    <<value object>>
    -Instant forecastFor
    -decimal rainProbability
    -decimal temperature
    -decimal windSpeed
}
class WeatherEvaluator {
    <<domain service>>
    +evaluate(Forecast, WeatherRule) WeatherEvaluation
}
class AlternativeGenerator {
    <<domain service>>
    +generate(Activity, List~Forecast~) List~VotingOption~
}
class WeatherObservation {
    <<aggregate root>>
    -WeatherObservationId id
    -ActivityId activityId
    -Instant fetchedAt
    -WeatherEvaluation result
}

User "1" --> "0..*" Activity : organizes
User "1" --> "0..*" ActivityParticipant : participates
Activity "1" *-- "0..*" ActivityParticipant : embeds
Activity "1" *-- "1" WeatherRule : embeds
Activity "1" *-- "1" ReschedulingPolicy : embeds
Activity "1" *-- "1" Location : embeds
Activity "1" --> "0..*" WeatherObservation : produces
WeatherObservation "1" *-- "1" Forecast : records
WeatherEvaluator ..> Forecast
WeatherEvaluator ..> WeatherRule
AlternativeGenerator ..> Activity
AlternativeGenerator ..> Forecast
AlternativeGenerator ..> ReschedulingPolicy
```

### 3.2 Votaciones y notificaciones

Las opciones se embeben en `Voting`; los votos y notificaciones permanecen separados por concurrencia y ciclo de vida.

```mermaid
classDiagram
direction LR

class Activity {
    <<aggregate root>>
    -ActivityId id
    -Instant scheduledAt
    -ActivityStatus status
    +reprogram(Instant) void
    +cancel() void
}
class Voting {
    <<aggregate root>>
    -VotingId id
    -UUID externalId
    -ActivityId activityId
    -VotingStatus status
    -Instant openedAt
    -Instant closesAt
    -decimal requiredQuorum
    +addManualOption(VotingOption) void
    +close() void
    +resolve(List~Vote~, QuorumPolicy) VotingResolution
}
class VotingOption {
    <<embedded value>>
    -UUID externalId
    -Instant proposedAt
    -VotingOptionSource source
}
class Vote {
    <<aggregate root>>
    -VoteId id
    -UUID externalId
    -VotingId votingId
    -UUID optionExternalId
    -UserId userId
    -Instant createdAt
}
class QuorumPolicy {
    <<domain policy>>
    +isReached(Voting, List~Vote~, int) boolean
    +winner(Voting, List~Vote~) VotingOption
}
class VotingResolution {
    <<value object>>
    -VotingResolutionType type
    -VotingOption winningOption
}
class Notification {
    <<aggregate root>>
    -NotificationId id
    -UUID externalId
    -UserId userId
    -ActivityId activityId
    -NotificationType type
    -NotificationStatus status
    -boolean read
    +markAsRead() void
    +markAsSent(Instant) void
    +markAsFailed() void
}

Activity "1" --> "0..*" Voting : generates
Voting "1" *-- "1..*" VotingOption : embeds
Voting "1" --> "0..*" Vote : receives
Activity "1" --> "0..*" Notification : causes
Voting ..> QuorumPolicy
QuorumPolicy ..> Vote
QuorumPolicy ..> VotingResolution
VotingResolution --> VotingOption : winner
```

## 4. Capa de puertos

### 4.1 Puertos de persistencia

```mermaid
classDiagram
direction TB

class UserRepository {
    <<interface>>
    +save(User) User
    +findById(UUID) Optional~User~
    +findByEmail(String) Optional~User~
    +existsByEmail(String) boolean
}
class ActivityRepository {
    <<interface>>
    +save(Activity) Activity
    +findByExternalId(UUID) Optional~Activity~
    +search(ActivityFilters) Page~Activity~
    +findByParticipant(UserId) List~Activity~
    +findActiveForMonitoring(Instant) List~Activity~
}
class VotingRepository {
    <<interface>>
    +save(Voting) Voting
    +findByExternalId(UUID) Optional~Voting~
    +findOpenByActivity(ActivityId) Optional~Voting~
    +findExpiredOpen(Instant) List~Voting~
}
class VoteRepository {
    <<interface>>
    +save(Vote) Vote
    +findByVoting(VotingId) List~Vote~
    +existsByVotingAndUser(VotingId, UserId) boolean
}
class NotificationRepository {
    <<interface>>
    +save(Notification) Notification
    +findByUser(UserId, ReadFilter) List~Notification~
    +findPending() List~Notification~
}
class WeatherObservationRepository {
    <<interface>>
    +save(WeatherObservation) WeatherObservation
    +countQueries() long
}
```

### 4.2 Puertos de integración y seguridad

```mermaid
classDiagram
direction LR

class WeatherProvider {
    <<interface>>
    +getForecast(Location, Instant) Forecast
    +getForecastRange(Location, Instant, Instant) List~Forecast~
}
class NotificationChannel {
    <<interface>>
    +send(Notification) DeliveryResult
}
class PasswordHasher {
    <<interface>>
    +hash(String) String
    +matches(String, String) boolean
}
class TokenProvider {
    <<interface>>
    +issueToken(User) String
    +parse(String) JwtPayload
}
class JwtPayload {
    <<record>>
    -UUID userId
    -Role role
}
```

## 5. Capa de infraestructura

### 5.1 Adaptadores de persistencia

Cada perfil implementa los mismos puertos. En E1 se usa memoria y desde E2 se usa MongoDB.

```mermaid
classDiagram
direction LR

class PersistencePort {
    <<repository interface>>
}
class InMemoryRepositoryAdapter {
    <<memory profile>>
    -ConcurrentHashMap storage
}
class MongoRepositoryAdapter {
    <<mongodb profile>>
    -SpringDataRepository delegate
    -DocumentMapper mapper
}
class MongoDocumentMapper {
    +toDomain(Document) Aggregate
    +toDocument(Aggregate) Document
}

InMemoryRepositoryAdapter ..|> PersistencePort
MongoRepositoryAdapter ..|> PersistencePort
MongoRepositoryAdapter --> MongoDocumentMapper
```

`InMemoryRepositoryAdapter` y `MongoRepositoryAdapter` representan una implementación concreta por agregado: usuario, actividad, votación, voto, notificación y observación meteorológica.

### 5.2 Integraciones, seguridad y schedulers

```mermaid
classDiagram
direction TB

class CachedWeatherProviderAdapter {
    <<adapter>>
    -WeatherCache cache
    -ExternalWeatherClient client
    +getForecast(Location, Instant) Forecast
    +getForecastRange(Location, Instant, Instant) List
}
class InAppNotificationChannel {
    <<adapter>>
    +send(Notification) DeliveryResult
}
class BCryptPasswordHasher {
    <<adapter>>
    +hash(String) String
    +matches(String, String) boolean
}
class JwtTokenProvider {
    <<adapter>>
    +issueToken(User) String
    +parse(String) JwtPayload
}
class UserPrincipal {
    <<adapter>>
    -User user
    +getUser() User
    +getAuthorities() Collection
}
class CustomUserDetailsService {
    <<adapter>>
    +loadUserByUsername(String userId) UserDetails
}
class JwtAuthenticationFilter {
    <<Spring Security>>
    +doFilterInternal(request, response, chain) void
}
class WeatherMonitorJob {
    <<Spring scheduled>>
    +monitor() void
}
class VotingCloserJob {
    <<Spring scheduled>>
    +closeExpired() void
}
class NotificationDeliveryJob {
    <<Spring scheduled>>
    +deliverPending() void
}

class WeatherProvider {
    <<port>>
}
class NotificationChannel {
    <<port>>
}
class PasswordHasher {
    <<port>>
}
class TokenProvider {
    <<port>>
}
class UserRepository {
    <<port>>
}
class UserDetails {
    <<Spring Security>>
}
class UserDetailsService {
    <<Spring Security>>
}
class WeatherService {
    <<application>>
}
class VotingService {
    <<application>>
}
class NotificationService {
    <<application>>
}

CachedWeatherProviderAdapter ..|> WeatherProvider
InAppNotificationChannel ..|> NotificationChannel
BCryptPasswordHasher ..|> PasswordHasher
JwtTokenProvider ..|> TokenProvider
UserPrincipal ..|> UserDetails
CustomUserDetailsService ..|> UserDetailsService
CustomUserDetailsService --> UserRepository
CustomUserDetailsService --> UserPrincipal
JwtAuthenticationFilter --> TokenProvider
JwtAuthenticationFilter --> CustomUserDetailsService
WeatherMonitorJob --> WeatherService
WeatherMonitorJob --> VotingService
WeatherMonitorJob --> NotificationService
VotingCloserJob --> VotingService
VotingCloserJob --> NotificationService
NotificationDeliveryJob --> NotificationService
```

## Decisiones todavía abiertas

- Cantidad / granularidad de alternativas automáticas de reprogramación.
- Comportamiento de negocio si el clima falla cerca del horario tras failover.
- Proveedor cloud concreto (F-016).
