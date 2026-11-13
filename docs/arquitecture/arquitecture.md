# Arquitectura del sistema — PlanCast

> Documento vivo mantenido por la skill `architecture-designer`.  
> Producto: **PlanCast** (TP TACS 2026-C2, consigna *404 Sol not found*).  
> Describe la arquitectura lógica y las **decisiones de implementación** cerradas (ver ADRs).  
> Fuentes: `docs/sources/TP TACS 2026C2.pdf` (primaria), `docs/sources/tacs_2026c2_especificacion.md` (apoyo).

---

## 1. Objetivo y alcance

Aplicación para organizar actividades colaborativas usando información meteorológica para decidir si pueden realizarse en la fecha y horario previstos.

### Capacidades centrales

1. **Gestión colaborativa de actividades** — crear, buscar, inscribirse y consultar estado.
2. **Evaluación automática de condiciones climáticas** — reglas por actividad, monitoreo periódico.
3. **Reprogramación mediante alternativas y votaciones** — generación automática/manual, resolución con quórum.
4. **Procesamiento periódico, resiliente y escalable** — monitor en segundo plano, sin depender de usuarios conectados.

### Alcance arquitectónico por entrega


| Entrega | Objetivo arquitectónico                                                             |
| ------- | ----------------------------------------------------------------------------------- |
| **1**   | Esqueleto con dominio, API REST, persistencia en memoria intercambiable, contenedor |
| **2**   | Interfaz de usuario + persistencia **MongoDB** (solo infraestructura cambia)        |
| **3**   | Despliegue en nube manteniendo portabilidad y ejecución local                       |
| **4**   | Proveedor de clima legacy hosteado y consumido con resiliencia (ADR-048 a ADR-050)  |
| **5**   | Observabilidad con OpenTelemetry del recorrido "buscar actividades", solo en local (ADR-051 a ADR-056) |


### Fuera de alcance central (consigna / entregas)

- Cambio o recuperación de contraseña; update de perfil de usuario — fuera de estas entregas (ADR-016).
- Autenticación OAuth / proveedores externos.

### Stack tecnológico (decidido — ADR-010, ADR-011)

| Capa | Tecnología | Rol |
|------|------------|-----|
| **Backend** | Java 21 (LTS) + Spring Boot 4.1.1 |
| **Build** | Maven exclusivamente (wrapper `mvnw` versionado en el repo) | API REST, dominio, puertos/adaptadores, `@Scheduled` workers, **Spring Security + JWT** |
| **Frontend** | React + Vite + shadcn/ui | SPA; consume API REST |
| **Servidor web** | Nginx | Estáticos del frontend + reverse proxy `/api`; misma VM que la API (ADR-043). En Azure, TLS en Cloudflare Tunnel (ADR-045) |
| **Persistencia** | **MongoDB 7.0** | Única implementación de los puertos (ADR-002, ADR-017, ADR-025); en dev se levanta vía `spring-boot-docker-compose` (ADR-026); tests con Testcontainers; nube: Atlas (ADR-043) |
| **Despliegue** | VM Azure for Students + Compose + Cloudflare Tunnel | Servicio único always-on (ADR-011, ADR-043, ADR-045); Nginx+API en la VM; sin PaaS que duerma el JVM |
| **Observabilidad** (Entrega 5, solo local) | OpenTelemetry (SDK web en el front; mecanismo del backend en ADR-052) + OpenTelemetry Collector + Prometheus + Grafana + Jaeger | Trazas y métricas del recorrido de búsqueda (ADR-051, ADR-054); no se despliega en la nube |

Los workers de segundo plano (**Monitor**, cierre de votaciones, **Notificador**) no son procesos separados: son componentes Spring ejecutados por el scheduler del mismo servicio.

### Extensiones futuras a contemplar en el diseño

Reglas climáticas por tipo de actividad, sugerencia de mejores días, historial de reprogramaciones, alertas por cambios bruscos del pronóstico.

---

## 2. Actores


| Actor                       | Descripción                                                                                  | Interacción           |
| --------------------------- | -------------------------------------------------------------------------------------------- | --------------------- |
| **Usuario**                 | Persona con perfil (`username`, `phone`, `email`); busca actividades y participa              | UI, Telegram          |
| **Organizador**             | Usuario cuyo `sub` JWT creó la actividad; define reglas climáticas y reprogramación          | UI, Telegram          |
| **Participante**            | Usuario inscripto; recibe notificaciones y vota                                              | UI, Telegram          |
| **Administrador**           | Usuario con `role: ADMIN` en base; acceso a métricas (HU-14)                                | UI                    |
| **Proveedor de clima**      | Sistema externo de pronósticos                                                               | Puerto de integración |
| **Canal de notificaciones** | Medio de entrega de eventos (UI, push, Telegram, etc.)                                       | Puerto de integración |


### Identidad y acceso (ADR-014, ADR-027, ADR-037, ADR-038, ADR-039, ADR-040, ADR-041)

Alta y login con **`email` + `password`** (ADR-027, ADR-039). La contraseña se persiste como **`passwordHash`**. Los **endpoints exigen JWT**, con claims mínimos: `sub` (el UUID del usuario), `role` e `iat` (ADR-040). El perfil no viaja en el token: la identidad y el rol se resuelven contra el repositorio en cada request, y ese lookup es lo que permite revocar un token que no expira (ADR-041). Esquema deliberadamente simple: **sin confirmación de email**, **sin validación de formato de email**, **sin protección CSRF** (API *stateless* autenticada por `Authorization: Bearer <JWT>`, sin cookies de sesión) y sin otras medidas que agreguen fricción — la robustez del esquema de autenticación no es objetivo del TP.

```mermaid
flowchart TD
    Signup[POST /api/auth/signup]
    Login[POST /api/auth/login]
    JWT[JWT: sub + role + iat]
    Filter[Filtro JWT + UserDetailsService]
    API[Endpoints protegidos]
    Create[Crear actividad]
    Link[Link con UUID de actividad]
    Join[Sumarse a actividad]
    DB[(users)]

    Signup -->|email + password, role USER| JWT
    Login -->|email + password| DB
    DB --> JWT
    JWT --> Filter
    Filter -->|resuelve el usuario por sub en cada request| DB
    Filter --> API
    Filter --> Create
    Create --> Org[Organizador = sub del JWT]
    Create --> Act[Actividad externalId UUID]
    Org --> Link
    Link --> Join
    Join --> Login
```

| Flujo | Comportamiento |
|-------|----------------|
| **Signup** | Cliente envía solo `email` + `password` (ADR-039); backend valida password (longitud &gt; 2), normaliza el email, persiste `passwordHash` y `role: USER`, deriva `username` de la parte anterior a la `@`, y devuelve **JWT**. |
| **Login** | Cliente envía `email` + `password` (ADR-027); backend busca por `email`, verifica hash y devuelve JWT con el `role` leído de base. |
| **Requests API** | Header `Authorization: Bearer <token>`; el filtro valida la firma y **carga el usuario desde el repositorio** por el `sub`. Un token cuyo usuario ya no existe deja de servir (ADR-041). |
| **Crear actividad** | El `id` (UUID) del usuario autenticado queda como organizador. |
| **Invitar** | Link con `externalId` (UUID) de la actividad. |
| **Participar** | Usuario hace login (o registro) y se suma con token autenticado. |
| **Admin** | **`Role.ADMIN`** en `User`, resuelto desde base en cada request como authority `ROLE_ADMIN` (el claim `role` del token no se lee del lado del servidor); se asigna **solo en base de datos** (sin UI ni API de promoción). |
| **Fuera de alcance** | Cambio/recuperación de contraseña; update de usuario/perfil; confirmación de email; protección CSRF (ADR-027). |

#### Claims del JWT (orientativos)

| Claim | Contenido |
|-------|-----------|
| `sub` | `User.id` (UUID generado en el dominio, ADR-037) |
| `role` | `USER` \| `ADMIN` — **solo para el front**, para decidir qué renderizar sin pegarle a la API. El backend nunca lo lee: resuelve el rol desde el repositorio (ADR-040, ADR-041) |
| `iat` | Emisión. **Sin `exp`** — el token no caduca (ADR-022) |

Email: normalizado a `trim().toLowerCase()`; único; sin validación de formato (ADR-039). Contraseña: longitud **mayor a 2**; sin otras reglas de complejidad. Secreto de firma: por perfil, sin default en producción y de al menos 32 caracteres (ADR-042).

---

Historias de la consigna (PDF) mapeadas a casos de uso del sistema.


| ID    | Historia (consigna)                                         | Caso de uso                                                   | Prioridad   |
| ----- | ----------------------------------------------------------- | ------------------------------------------------------------- | ----------- |
| HU-01 | Crear actividad (título, tipo, ubicación, fecha, capacidad) | `CrearActividad`                                              | Entrega 1   |
| HU-02 | Definir condiciones de clima aceptables                     | `ConfigurarReglasClimaticas`                                  | Entrega 1   |
| HU-03 | Definir ventana de anticipación para alertas                | `ConfigurarAnticipacionAlerta`                                | Entrega 1   |
| HU-04 | Definir rango de reprogramación permitido                   | `ConfigurarPoliticaReprogramacion`                            | Entrega 1   |
| HU-05 | Buscar actividades con filtros                              | `BuscarActividades`                                           | Entrega 1–2 |
| HU-06 | Sumarse / bajarse de actividad                              | `SumarseAActividad`, `BajarseDeActividad`                     | Entrega 1   |
| HU-07 | Ver clima actual y pronóstico de una actividad              | `ConsultarPronosticoActividad`                                | Entrega 1–2 |
| HU-08 | Recibir notificación por clima desfavorable                 | `NotificarClimaDesfavorable`                                  | Entrega 2+  |
| HU-09 | Abrir votación con alternativas auto/manuales               | `AbrirVotacion`, `AgregarAlternativaManual`                   | Entrega 2+  |
| HU-10 | Votar alternativa y ver resultado parcial                   | `RegistrarVoto`, `ConsultarResultadoVotacion`                 | Entrega 2+  |
| HU-11 | Reprogramar, **mantener** fecha original o cancelar por quórum | `CerrarVotacion`, `ReprogramarActividad`, `MantenerActividad`, `CancelarActividad` | Entrega 2+  |
| HU-12 | Ver mis actividades, votaciones y estados                   | `ObtenerMisActividades`                                       | Entrega 2   |
| HU-13 | Notificaciones de inicio, reprogramación y cancelación      | `NotificarEventoActividad`                                    | Entrega 2+  |
| HU-14 | Estadísticas de administración                              | `ObtenerEstadisticas`                                         | Entrega 2+  |


### Estados de actividad

Estados exigidos por la consigna: `PROPUESTA`, `CONFIRMADA`, `REPROGRAMADA`, `CANCELADA`, `FINALIZADA`.

```mermaid
stateDiagram-v2
    [*] --> PROPUESTA

    PROPUESTA --> CONFIRMADA: actividad lista para realizarse
    PROPUESTA --> CANCELADA: cancelación

    CONFIRMADA --> REPROGRAMADA: votación resuelta con nueva fecha
    CONFIRMADA --> CANCELADA: sin alternativa con quórum / cancelación
    CONFIRMADA --> FINALIZADA: fecha superada y actividad realizada

    REPROGRAMADA --> REPROGRAMADA: nueva reprogramación
    REPROGRAMADA --> CANCELADA: sin alternativa válida
    REPROGRAMADA --> FINALIZADA: actividad realizada

    CANCELADA --> [*]
    FINALIZADA --> [*]
```

La transición de `PROPUESTA` a `CONFIRMADA` ocurre de forma automática en el momento en que la cantidad de participantes activos (`participantsCount`) es mayor o igual que el mínimo de participantes configurado (`minParticipants`) (ver ADR-024). Si por la baja de un participante el conteo cae por debajo de `minParticipants`, el estado de la actividad regresa automáticamente a `PROPUESTA`.

---

## 4. Vista de componentes

### Diagrama general

```mermaid
flowchart TB
    U[Usuario / Administrador]

    subgraph Presentation[Canales de interacción]
        UI[React + Vite + shadcn]
        NGX[Nginx]
        BOT[Canal conversacional / Telegram]
    end

    subgraph Backend[Servicio único — Java 21 + Spring Boot 4.1.1]
        API[Orquestador API REST]

        subgraph Application[Capa de aplicación]
            ACT[Gestión de actividades]
            PART[Gestión de participantes]
            SEARCH[Búsqueda]
            WEATHER_RULES[Evaluación de reglas climáticas]
            RESCHEDULE[Generación de alternativas]
            VOTING[Motor de votaciones]
            NOTIF[Orquestación de notificaciones]
            STATS[Estadísticas]
        end

        subgraph Domain[Dominio]
            DOM_ACT[Actividad y transiciones de estado]
            DOM_WEATHER[Evaluador climático]
            DOM_VOTE[Resolución de votaciones]
        end

        subgraph Workers[Spring Scheduling — mismo proceso]
            MONITOR[Monitor de actividades]
            SCHED[Planificador @Scheduled]
            NOTIFIER[Notificador]
        end

        subgraph Ports[Puertos / adaptadores]
            WEATHER_PORT[Puerto de clima]
            NOTIF_PORT[Puerto de notificaciones]
            REPOS[Puertos de persistencia]
        end
    end

    subgraph External[Servicios externos]
        WEATHER[Proveedor meteorológico]
        CHANNELS[Canales de notificación]
    end

    DB[(MongoDB Atlas en nube / mongo:7.0 en local)]
    CACHE[(Caché meteorológica)]

    U --> UI
    U --> BOT
    UI --> NGX
    NGX --> API
    BOT --> API

    API --> ACT
    API --> PART
    API --> SEARCH
    API --> VOTING
    API --> STATS

    ACT --> DOM_ACT
    WEATHER_RULES --> DOM_WEATHER
    RESCHEDULE --> DOM_WEATHER
    VOTING --> DOM_VOTE

    SCHED --> MONITOR
    MONITOR --> WEATHER_RULES
    MONITOR --> RESCHEDULE
    MONITOR --> VOTING
    MONITOR --> NOTIF
    NOTIF --> NOTIFIER
    NOTIFIER --> NOTIF_PORT

    ACT --> REPOS
    PART --> REPOS
    SEARCH --> REPOS
    VOTING --> REPOS
    STATS --> REPOS
    NOTIF --> REPOS
    MONITOR --> REPOS

    WEATHER_RULES --> WEATHER_PORT
    RESCHEDULE --> WEATHER_PORT
    WEATHER_PORT --> CACHE
    WEATHER_PORT --> WEATHER

    NOTIF_PORT --> CHANNELS

    REPOS --> DB
```

### Observabilidad (Entrega 5, solo local)

Camino de las señales del recorrido "buscar actividades" (ADR-051, ADR-054). El mecanismo del backend está abierto (ADR-052), igual que el armado del Compose (ADR-053).

```mermaid
flowchart LR
    BROWSER[SPA en el navegador<br/>SDK web OTel] -->|/api + traceparent| NGX[Nginx]
    BROWSER -->|OTLP/HTTP /otlp/| NGX
    NGX -->|/api| API[API Spring Boot<br/>OTel ADR-052]
    NGX -->|/otlp/| COL[OpenTelemetry Collector]
    API --> DB[(MongoDB)]
    API -->|OTLP| COL
    COL -->|trazas OTLP| JAEGER[Jaeger]
    COL -->|exporter prometheus| PROMEXP[/endpoint de métricas/]
    PROM[Prometheus] -->|scrape| PROMEXP
    GRAF[Grafana] -->|PromQL| PROM
```



### Tabla de componentes


| Componente                   | Capa                 | Responsabilidad                                          | Interfaces expuestas                 |
| ---------------------------- | -------------------- | -------------------------------------------------------- | ------------------------------------ |
| Interfaz de usuario          | Presentación         | SPA React + Vite + shadcn; flujos usuario y admin        | API REST                             |
| Nginx                        | Presentación         | Estáticos; reverse proxy `/api`; TLS; **colocado con la API** (ADR-043) | Spring Boot                          |
| Canal Telegram               | Presentación         | Mismos casos de uso por canal conversacional             | API REST                             |
| Orquestador API              | Aplicación           | Coordina casos de uso; valida JWT y extrae claims          | REST (contratos orientativos)        |
| Gestión de actividades       | Aplicación           | CRUD actividad, transiciones de estado                   | Repositorio actividades, dominio     |
| Gestión de participantes     | Aplicación           | Alta/baja, validación de capacidad                       | Repositorio participantes, dominio   |
| Búsqueda                     | Aplicación           | Filtros por tipo, ubicación, fecha                       | Repositorio actividades              |
| Evaluación reglas climáticas | Aplicación + Dominio | Evalúa pronóstico normalizado vs reglas                  | Dominio (sin red)                    |
| Generación de alternativas   | Aplicación + Dominio | Propone fechas/horarios válidos con buen clima           | Política reprogramación, pronósticos |
| Motor de votaciones          | Aplicación + Dominio | Abrir, registrar votos, cerrar, quórum, ganador          | Repositorio votaciones, dominio      |
| Orquestación notificaciones  | Aplicación           | Decide qué notificar; delega entrega                     | Puerto notificaciones                |
| Estadísticas                 | Aplicación           | Métricas admin (creadas, reprogramadas, consultas clima); resueltas con agregación en MongoDB (ADR-028) | Repositorios, observaciones clima    |
| Monitor de actividades       | Worker `@Scheduled`  | Ciclo: evaluar clima → votación → notificar              | Repositorios, clima, votaciones      |
| Planificador                 | Worker `@Scheduled`  | Dispara Monitor, cierre de votaciones, notificador y recordatorios; pool de 4 hilos, uno por worker (ADR-044) | Monitor, Votaciones, Notificador     |
| Notificador                  | Worker `@Scheduled`  | Entrega notificaciones pendientes                        | Puerto notificaciones                |
| Puerto de clima              | Infraestructura      | Adapta proveedor externo, caché, límites, errores        | Modelo interno de pronóstico         |
| Puerto de notificaciones     | Infraestructura      | Entrega por canal configurado                            | Eventos de dominio                   |
| Puertos de persistencia      | Infraestructura      | MongoDB: Atlas en nube, `mongo:7.0` en compose local (ADR-043) | Contratos por agregado               |
| OpenTelemetry Collector      | Observabilidad (local) | Recibe OTLP del front y del backend; exporta trazas a Jaeger y expone métricas para Prometheus (ADR-054) | OTLP gRPC/HTTP, endpoint Prometheus |
| Jaeger                       | Observabilidad (local) | Guarda y muestra las trazas del recorrido                | UI web, OTLP                         |
| Prometheus                   | Observabilidad (local) | Scrapea las métricas del Collector y resuelve PromQL     | HTTP / PromQL                        |
| Grafana                      | Observabilidad (local) | Dashboard del recorrido, con Prometheus como datasource provisionado | UI web                       |


---

## 5. Interacción entre componentes

### Mapeo historia de usuario → componentes


| Historia      | Componentes principales                                      | Flujo                     |
| ------------- | ------------------------------------------------------------ | ------------------------- |
| HU-01 a HU-04 | API, Gestión actividades, Dominio, Repos                     | §7.1                      |
| HU-05         | API, Búsqueda, Repos                                         | Consulta directa          |
| HU-06         | API, Participantes, Dominio (capacidad), Repos               | Validación + persistencia |
| HU-07         | API, Puerto clima, Evaluador, Repos                          | Consulta bajo demanda     |
| HU-08–09      | Monitor, Evaluador, Alternativas, Votaciones, Notificaciones | §7.2                      |
| HU-10         | API, Votaciones, Repos                                       | Interacción usuario       |
| HU-11         | Planificador, Votaciones, Actividades, Notificaciones        | §7.3                      |
| HU-12         | API, Repos (actividades, votaciones)                         | Agregación por usuario    |
| HU-13         | Monitor / Votaciones, Notificaciones                         | Eventos de ciclo de vida  |
| HU-14         | Estadísticas, Repos, WeatherObservation                      | Agregaciones              |
| E5 historia 1 (seguir la búsqueda) | UI, Nginx, API, Búsqueda, Repos, Collector, Jaeger | §7.6              |
| E5 historia 2 (dashboard)          | API, Collector, Prometheus, Grafana          | §7.6                      |
| E5 historia 3 (comparar escenarios) | Todo lo anterior + generador de carga       | §7.6, §10                 |


### Diagramas de secuencia

Ver sección 7 para flujos detallados.

---

## 6. Modelo de datos conceptual (DER)

El modelo de datos, sus alternativas de diagrama, convenciones de identificadores y diccionario de atributos están documentados en **[`data_model.md`](data_model.md)**.

### Alternativas de diagrama

| Opción | Archivo | Descripción |
|--------|---------|-------------|
| **A — Normalizado** | [`diagrams/der-normalized.md`](diagrams/der-normalized.md) | Referencia histórica — **no implementar** |
| **B — Desnormalizado** | [`diagrams/der-denormalized.md`](diagrams/der-denormalized.md) | **Elegido (ADR-013)** — agregados con datos embebidos |

La entrega 2 usa **MongoDB** (ADR-017) con el mapeo de la **opción B**. Detalle en [`data_model.md`](data_model.md).

---

## 7. Flujos principales

### 7.1 Crear actividad

```mermaid
sequenceDiagram
    actor Org as Organizador
    participant API as Orquestador API
    participant Act as Gestión actividades
    participant Dom as Dominio
    participant Repo as Persistencia

    Org->>API: Crear actividad + reglas + política reprogramación
    API->>Act: CrearActividad
    Act->>Dom: Validar datos y reglas
    Dom-->>Act: Actividad válida (estado PROPUESTA)
    Act->>Repo: Guardar actividad + reglas + política
    Repo-->>Act: Confirmación
    Act-->>API: Actividad creada
    API-->>Org: Respuesta
```



### 7.2 Detectar clima desfavorable

```mermaid
sequenceDiagram
    participant Sched as Planificador
    participant Mon as Monitor
    participant Repo as Persistencia
    participant WPort as Puerto clima
    participant Dom as Evaluador climático
    participant Alt as Generador alternativas
    participant Vote as Votaciones
    participant Notif as Notificaciones

    Sched->>Mon: Ejecutar ciclo de monitoreo
    Mon->>Repo: Obtener actividades activas a evaluar
    Repo-->>Mon: Actividades en ventana de anticipación
    Mon->>WPort: Obtener pronóstico (con caché)
    WPort-->>Mon: Pronóstico normalizado
    Mon->>Dom: Evaluar vs WeatherRule
    alt Clima aceptable
        Dom-->>Mon: OK — registrar observación
        Mon->>Repo: Persistir WeatherObservation
    else Clima desfavorable
        Dom-->>Mon: Desfavorable
        Mon->>Alt: Generar alternativas dentro de ReschedulingPolicy
        Alt-->>Mon: Opciones con clima aceptable
        Mon->>Vote: Abrir votación (idempotente)
        Mon->>Notif: Notificar participantes (clima desfavorable)
        Mon->>Repo: Persistir observación + votación
    end
```



### 7.3 Resolver votación

```mermaid
sequenceDiagram
    participant Sched as Planificador
    participant Vote as Votaciones
    participant Dom as Dominio votaciones
    participant Act as Gestión actividades
    participant Repo as Persistencia
    participant Notif as Notificaciones

    Sched->>Vote: Cerrar votaciones vencidas
    Vote->>Repo: Obtener votos y alternativas
    Repo-->>Vote: Datos
    Vote->>Dom: Calcular ganador y quórum

    alt Una sola opción gana con quórum (alternativa)
        Dom-->>Vote: Reprogramar
        Vote->>Act: Actualizar fecha + estado REPROGRAMADA
        Act->>Repo: Persistir
        Vote->>Notif: Notificar reprogramación
    else Una sola opción gana con quórum (KEEP)
        Dom-->>Vote: Mantener
        Vote->>Act: Conservar scheduledAt (no cancelar)
        Vote->>Notif: Notificar que se mantiene
    else Sin quórum o empate entre opciones con quórum (ADR-030)
        Dom-->>Vote: Cancelar (sin ganador)
        Vote->>Act: Estado CANCELADA
        Act->>Repo: Persistir
        Vote->>Notif: Notificar cancelación
    end
```



### 7.4 Sumarse a actividad (concurrencia)

```mermaid
sequenceDiagram
    actor User as Usuario
    participant API as Orquestador API
    participant Part as Participantes
    participant Dom as Dominio capacidad
    participant Repo as Persistencia

    User->>API: SumarseAActividad
    API->>Part: Solicitar inscripción
    Part->>Repo: Obtener actividad y conteo participantes
    Part->>Dom: Validar capacidad (maxParticipants)
    alt Hay lugar
        Dom-->>Part: OK
        Part->>Repo: Insertar ActivityParticipant (transacción/condicional)
        Part-->>API: Confirmación
    else Sin lugar
        Dom-->>Part: Rechazo
        Part-->>API: Error capacidad
    end
    API-->>User: Respuesta
```



### 7.5 Consultar pronóstico (bajo demanda)

Usuario participante solicita clima de su actividad → API → Puerto clima (caché) → respuesta normalizada. No expone modelo del proveedor externo.

### 7.6 Buscar actividades, observado (Entrega 5)

Recorrido instrumentado de punta a punta (ADR-051). Todos los spans pertenecen a una misma traza: el front abre la traza y la propaga con `traceparent`, y el backend la continúa (ADR-055). Los nombres son los propuestos en ADR-056.

```mermaid
sequenceDiagram
    actor U as Usuario
    participant FE as SPA (plancast-frontend)
    participant N as Nginx
    participant API as API (plancast-api)
    participant SVC as ActivityService
    participant DB as MongoDB

    U->>FE: aplica la búsqueda en /explore
    Note over FE: span manual ui.activities.search (inicio)
    FE->>N: GET /api/activities + traceparent<br/>(span automático del cliente HTTP)
    N->>API: GET /api/activities + traceparent
    Note over API: span automático del servidor HTTP
    API->>SVC: search(query)
    Note over SVC: span manual activities.search<br/>+ contador de búsquedas completadas
    SVC->>DB: find activities<br/>(span de Mongo + histograma de duración)
    DB-->>SVC: documentos
    SVC-->>API: página (paginada en memoria hoy)
    API-->>N: 200 + X-Trace-Id
    N-->>FE: 200
    Note over FE: ui.activities.search (fin: datos listos para mostrar)

    alt búsqueda fallida (por ejemplo page=-1 o Mongo caído)
        SVC--xAPI: DomainException 400 o error de Mongo
        Note over SVC: activities.search en estado error, con la excepción registrada<br/>no suma al contador de búsquedas completadas
        API-->>FE: 4xx / 5xx
        Note over FE: ui.activities.search en estado error
    end
```

| Etapa | Instrumentación | Dónde |
|-------|-----------------|-------|
| Operación de búsqueda en el front | manual (SDK web) | `ExplorePage` / `useSearchActivities` (F-037) |
| Request HTTP del front | automática (XHR) | axios de `src/lib/api.ts` (F-037) |
| Recepción HTTP en la API | automática | según ADR-052 (F-035) |
| Operación de negocio | manual (API de OTel) | `ActivityService.search` (F-035) |
| Acceso a Mongo | automática; manual si ADR-052 no la provee | `MongoActivityRepository.findByCriteria` (F-035, F-036) |
| Métricas HTTP | automáticas | F-036 |
| Contador de búsquedas completadas | manual (API de OTel) | `ActivityService.search` (F-036) |

---

## 8. Reglas de negocio relevantes


| ID    | Regla                                                          | Impacto arquitectónico                                |
| ----- | -------------------------------------------------------------- | ----------------------------------------------------- |
| RB-01 | Usuarios distinguibles con credenciales                        | `User` con `id` (UUID), `email` (UK) y `passwordHash`; alta y login por **`email`** (ADR-027/037); sesión **JWT** (`sub`, `role`, `iat`) — ADR-014/035/036/037/038 |
| RB-02 | Capacidad máxima al sumarse                                    | Validación en dominio + persistencia atómica          |
| RB-03 | Reglas climáticas propias por actividad                        | WeatherRule embebido/enlazado a Activity              |
| RB-04 | Alternativas dentro del rango del organizador                  | ReschedulingPolicy en generador                       |
| RB-05 | Alternativas auto solo con clima aceptable                     | Evaluador en generador, testeable sin red             |
| RB-06 | Solo participantes votan                                       | Autorización en RegistrarVoto                         |
| RB-07 | Resolución al cerrar: reprogramar, **mantener** o cancelar (ADR-019); empate con quórum → cancelar (ADR-030) | Motor de votaciones + planificador; `closesAt` = `scheduledAt` − horas configuradas |
| RB-09 | Un voto por usuario; **cambio de voto permitido** (ADR-019) | Unicidad `(votingId, userId)`; update, no segundo insert |
| RB-10 | Quórum = cantidad absoluta de votos (ADR-019); acotado entre `minParticipants` y `maxParticipants` (ADR-035) | `requiredQuorum` entero en Activity/Voting; validado al crear |
| RB-11 | Caché clima: geohash 5, TTL 1 h (ADR-020) | Puerto de clima; agrupación en monitor |
| RB-12 | Monitor cada 10 minutos (ADR-020); ventana por `warningAnticipation` (ADR-032) | `WeatherMonitorJob` `@Scheduled` |
| RB-13 | Plazos join/leave por actividad; cancelación manual antes del leave (ADR-031) | `joinClosesHoursBefore`, `leaveClosesHoursBefore` |
| RB-14 | Lat/lng obligatorias en el alta (ADR-034) | Validación en CreateActivity |
| RB-15 | `activityType` restringido a catálogo cerrado: `AIRE_LIBRE` / `TECHADA` / `MIXTA` (ADR-036) | Validación en CreateActivity; filtro exacto en búsqueda (F-006) |
| RB-16 | Valores de reloj (horarios permitidos, días de calendario, "hoy") en hora de Buenos Aires; instantes en UTC (ADR-047) | Constante de zona en el dominio; generador y validación de alternativas, búsqueda por fecha, conflictos al crear, estadísticas, Telegram |
| RB-08 | Consistencia actividad–participantes–votaciones–notificaciones | Transacciones o compensación; idempotencia en monitor |


---

## 9. Requisitos no funcionales (impacto arquitectónico)


| Requisito                     | Implicación de diseño                                                                          |
| ----------------------------- | ---------------------------------------------------------------------------------------------- |
| **Testabilidad**              | Dominio de clima, alternativas y votaciones sin proveedor externo; dobles de prueba en puertos |
| **Escalabilidad**             | Monitor stateless o con locks; caché clima; sin colas manuales (consigna); servidor stateless y liviano, consultas compuestas resueltas por agregación en MongoDB en vez de en la app (ADR-028) |
| **Resiliencia clima**         | Caché, reintentos, distinguir "desfavorable" vs "no consultable"; app usable sin clima         |
| **Idempotencia**              | No duplicar votaciones/notificaciones/resoluciones por mismo evento                            |
| **Concurrencia**              | Capacidad, votos simultáneos, cierre vs voto, monitor concurrente; workers `@Scheduled` en hilos independientes para que ninguno bloquee a otro (ADR-044) |
| **Seguridad**                 | JWT en endpoints; secreto por perfil, sin default en prod (ADR-042); validación de entrada; admin por `Role.ADMIN` resuelto desde base en cada request (ADR-038, ADR-041); esquema de auth deliberadamente simple, sin CSRF ni confirmación de email (ADR-027) |
| **Portabilidad**              | Contenedor + composición local reproducible (`deploy/compose.local.yml`); nube Azure (`deploy/compose.prod.yml` + `deploy/compose.azure.yml`, ADR-045) sin perder el local; Mongo Atlas en prod (ADR-043); dev levanta MongoDB vía `spring-boot-docker-compose` (ADR-026); tests con Testcontainers |
| **API documentada**           | Contratos REST desde entrega 1 (OpenAPI recomendado en consigna)                               |
| **Usabilidad / promoción**    | Frontend + integración Telegram (condición promoción, PDF)                                     |
| **Load test**                 | Arquitectura medible (latencia, concurrencia, monitor)                                         |
| **Observabilidad** (Entrega 5) | Trazas y métricas del recorrido de búsqueda con OpenTelemetry (ADR-051, ADR-054). Atributos de métricas con valores acotados y sin datos personales, tokens ni texto libre (ADR-056). Entorno local reproducible con un solo comando y configuraciones y dashboard versionados (ADR-053). No se despliega en la nube |
| **Uso responsable API clima** | Caché, límites, agrupación, control frecuencia — ver §10 *Caché meteorológica*. Observaciones crudas con retención de 90 días; la estadística admin sale de un contador acumulado (ADR-046) |


### Contratos API orientativos (entrega 1+)

Recursos expuestos con `{externalId}` (UUID). Endpoints protegidos con **`Authorization: Bearer <JWT>`** salvo rutas públicas documentadas.

JSON de request/response y documentos Mongo: **camelCase** con Jackson / Spring Data por defecto (ADR-021). La API no expone `id` interno; usa `externalId`. Todos los endpoints funcionales usan el prefijo `/api` (ADR-023); solo `/actuator/**` y `/man/**` quedan fuera.


| Área           | Operaciones conceptuales                                                                       |
| -------------- | ---------------------------------------------------------------------------------------------- |
| Auth           | `POST /api/auth/login`, `POST /api/auth/signup` — emiten JWT *(públicos)*                     |
| Usuarios       | `GET /api/users/me/activities`, `GET /api/users/me/notifications`                            |
| Actividades    | `POST /api/activities`, `GET /api/activities`, `GET /api/activities/{externalId}`, `PUT /api/activities/{externalId}` *(organizador o `role: ADMIN`)*, `POST /api/activities/{externalId}/cancel` *(organizador; ADR-031)* |
| Participantes  | `POST /api/activities/{externalId}/participants`, `DELETE /api/activities/{externalId}/participants/me` |
| Invitación     | `GET /api/activities/{externalId}/join` *(público)* → luego JWT para sumarse                  |
| Clima          | `GET /api/activities/{externalId}/weather`. Las observaciones crudas expiran a los 90 días; la métrica admin es un contador acumulado (ADR-046) |
| Reprogramación | `POST /api/activities/{externalId}/rescheduling-options`. La política se edita con `PUT /api/activities/{externalId}` (F-020) |
| Votaciones     | `GET /api/votings/open`, `GET /api/votings/{externalId}`, `POST /api/votings/{externalId}/votes`, `GET /api/votings/{externalId}/results` |
| Notificaciones | `GET /api/users/me/notifications`, `GET /api/users/me/notifications/unread-count`, `PATCH /api/users/me/notifications/{externalId}/read` |
| Admin          | `GET /api/admin/statistics`, `GET /api/admin/weather-providers/history` — requiere `role: ADMIN` (authority `ROLE_ADMIN`) |


### Criterios de aceptación arquitectónicos

- ¿Testeo reglas climáticas sin Internet? **Sí** (dominio + pronósticos ficticios).
- ¿Reemplazo proveedor clima sin tocar dominio? **Sí** (puerto/adaptador).
- ¿Reemplazo memoria por MongoDB sin reescribir casos de uso? **Sí** (puertos persistencia).
- ¿Evito votaciones duplicadas por mismo evento? **Sí** (idempotencia del monitor).
- ¿Caída del proveedor deja operativas funciones no climáticas? **Sí** (degradación graceful; failover F-008).

---

## 10. Conflictos y decisiones pendientes

Puntos **aún abiertos**. Lo cerrado está en ADRs (incl. ADR-018…029; ADR-030 empate; ADR-031 plazos/cancelación; ADR-032 inicio monitor; ADR-033 canales notif.; ADR-034 coords obligatorias).

### Conflictos entre fuentes

| Tema | PDF | Especificación | Estado |
|------|-----|----------------|--------|
| Resultado de votación | p. 2 objetivo: reprogramar, **mantener** o cancelar; HU-11 solo reprogramar o cancelar | Solo reprogramar o cancelar por quórum | **Cerrado (ADR-019)** — las tres salidas; opción explícita “mantener fecha original” en la votación; sin quórum → cancelar (HU-11) |
| Telegram | Obligatorio para **promoción** | Mencionado como canal | **Cerrado (ADR-033)** — UI in-app + Telegram como canales de notificación |

### Modelo de datos

- ~~DER~~ → desnormalizado (ADR-013).
- ~~Unidad de `requiredQuorum`~~ → cantidad absoluta (ADR-019).

### Votaciones

- ~~Cierre~~ → `closesAt` = inicio de actividad menos `votingClosesHoursBefore` (configurable al crear; ADR-019).
- ~~Quórum~~ → entero absoluto (ADR-019).
- ~~Rango válido de `requiredQuorum`~~ → entre `minParticipants` y `maxParticipants`, inclusive (ADR-035).
- ~~Un voto / cambio~~ → un voto por usuario; cambio permitido (ADR-019).
- ~~Desempate~~ → empate con quórum → **sin ganador**, actividad `CANCELADA` (ADR-030).

### Actividades

- ~~Evento exacto `PROPUESTA` → `CONFIRMADA`~~ → automática al alcanzar `minParticipants` (ADR-024).
- ~~¿Mínimo de participantes afecta confirmación?~~ → Sí, es la condición de confirmación automática (ADR-024).
- ~~Plazo sumarse/bajarse~~ → `joinClosesHoursBefore` / `leaveClosesHoursBefore` por actividad (ADR-031).
- ~~Cancelación manual~~ → organizador, solo antes del plazo de leave (ADR-031).
- ~~Coordenadas~~ → `latitude`/`longitude` obligatorias en el alta (ADR-034).

### Monitoreo

- ~~Frecuencia~~ → cada **10 minutos** (ADR-020).
- ~~Inicio~~ → ventana `scheduledAt − warningAnticipation` (ADR-032); solo `CONFIRMADA`/`REPROGRAMADA`.
- **Pendiente:** comportamiento de negocio si el clima no responde *cerca* del horario tras agotar failover (F-008 ya no abre votación en ese ciclo).

### Caché meteorológica

- ~~TTL / grilla~~ → TTL **1 hora**; clave **geohash precisión 5** (≈ 5 km) + bucket temporal horario (ADR-020).
- Caché efímera e independiente de `WeatherObservation` (bitácora).
- Agrupar actividades por clave de caché en el monitor.
- ~~Geocodificación si solo hay `locationName`~~ → no aplica: coords obligatorias (ADR-034).

La matriz A–D y proveedores candidatos de más abajo queda como **contexto**; la estrategia **cerrada** es C2 (geohash 5) + TTL 1 h. Cadena de 3 proveedores: F-008 / implementación.

#### Estrategia de clave de caché — referencia (opción elegida: C2)

| Opción | Descripción | Pros | Contras |
|--------|-------------|------|---------|
| **A — Por ciudad** | Clave = `locationName` + bucket temporal | Simple | Imprecisa; dos puntos distintos de la misma ciudad comparten pronóstico; no aplica si la actividad solo tiene coordenadas |
| **B — Por coordenada exacta** | Clave = `(lat, lon)` sin normalizar + bucket temporal | Máxima precisión | Casi sin hits de caché; actividades cercanas no comparten entrada |
| **C — Por grilla geográfica** *(recomendada)* | Clave = `(geoCell, forecastTimeBucket)` | Balance precisión/reutilización; alineada con APIs meteorológicas | Hay que definir resolución de celda |
| **D — Grilla del proveedor** | Misma resolución que la grilla nativa del proveedor externo | Cero discrepancia caché ↔ API | Acopla la clave al adaptador del proveedor |

#### Sub-opciones para grilla geográfica (opción C)

| Sub-opción | Mecanismo | Resolución orientativa |
|------------|-----------|------------------------|
| **C1 — Redondeo lat/lon** | Truncar coordenadas a N decimales | 2 decimales ≈ 1,1 km *(default sugerido)*; 3 decimales ≈ 110 m |
| **C2 — Geohash** | String geohash de precisión fija | Precisión 5 ≈ 5 km; precisión 6 ≈ 1,2 km |
| **C3 — H3** | Índice hexagonal (Uber) | Resolución 7 ≈ 1,2 km; más uniforme, mayor complejidad |

#### Notas de caché (cerradas)

- **Bucket temporal:** truncar `scheduledAt` a hora.
- **TTL:** 1 hora (único), no por horizonte.
- **Agrupación en el monitor** por clave de caché.
- Caché en el **puerto de clima**; dominio solo ve pronóstico normalizado.
- ~~Geocodificar si solo hay `locationName`~~ → coords obligatorias en el alta (ADR-034).

#### Proveedores HTTP

Cadena con failover (implementación F-008): Open-Meteo → OpenWeatherMap → Visual Crossing. Tabla de cuotas a continuación: referencia, no decisión de “un solo proveedor”.

| Proveedor | Free tier orientativo | Ubicación | Pronóstico | Geocodificación | Notas para el TP |
|-----------|----------------------|-----------|------------|-----------------|------------------|
| **[Open-Meteo](https://open-meteo.com/)** | ~10 000 req/día sin API key (uso no comercial) | `latitude`, `longitude` | Horario hasta 16 días; modelos 1–11 km | No incluida; requiere geocoder externo o coords en Activity | Muy conveniente para entrega 1 (sin key); licencia [CC BY 4.0](https://open-meteo.com/en/features); devuelve coords de la **celda de grilla** usada |
| **[OpenWeatherMap](https://openweathermap.org/api)** | ~1 000 req/día | `lat`, `lon` en todos los endpoints | One Call: minuto (1 h), horario (48 h), diario (8 d); grilla ~0,25° (horario) | [Geocoding API](https://docs.openweather.co.uk/api/geocoding-api) incluida | Más adoptado; documentación recomienda **no consultar la misma ubicación más de 1 vez cada 10 min** |
| **[Visual Crossing](https://www.visualcrossing.com/weather-api/)** | ~1 000 registros/día | Dirección, ciudad o `lat,lon` en path | Timeline unificado: histórico + actual + pronóstico horario | Geocodifica al resolver; devuelve `resolvedAddress` y coords efectivas | Endpoint [`timelinemulti`](https://www.visualcrossing.com/resources/documentation/weather-api/using-the-timeline-weather-api-with-multiple-locations-in-the-same-request/) agrupa varias ubicaciones en **una sola request** |
| **[Tomorrow.io](https://www.tomorrow.io/weather-api/)** | ~500 req/día (free) | `location=lat,lon` (Basic); polígonos en planes superiores | Timeline 1 h / 1 d; hasta 14 d; capas hiperlocales | No incluida en free; requiere coords | Modelos propios; respuesta incluye coords ajustadas del punto consultado |
| **Weatherstack / AccuWeather** | 50–100 req/día | Variable | Limitado en free | Parcial | Cuota muy baja para monitor periódico + muchas actividades — **descartados** para uso principal |

**Nota:** el fallback entre estos tres está cerrado en F-008; no hay que elegir un único proveedor.

#### Caché por proveedor × estrategia

La estrategia óptima depende de **cómo el proveedor resuelve ubicación y tiempo**. Matriz orientativa (✅ adecuada · ⚠️ usable con trade-offs · ❌ desaconsejada):

##### Open-Meteo

| Estrategia | Evaluación | Comentario |
|------------|------------|------------|
| **A — Por ciudad** | ❌ | No acepta nombre de ciudad; exige coordenadas |
| **B — Coordenada exacta** | ⚠️ | Funciona, pero el API **snappea** a una celda de modelo; dos coords cercanas generan la misma respuesta y duplican llamadas |
| **C — Grilla propia** | ✅ | Buena opción genérica (geohash 5 o 2 decimales) |
| **D — Grilla del proveedor** | ✅ **Preferida** | La respuesta devuelve `latitude`/`longitude` de la **celda real** usada ([docs](https://open-meteo.com/en/docs)); usar esas coords + `forecastTimeBucket` como clave. Parámetro `cell_selection` (`land`/`sea`/`nearest`) alinea selección de celda |
| **TTL** | 15–60 min | Modelos se actualizan cada hora (Europa/NA); cuota alta permite TTL más corto |
| **Batch** | ⚠️ | Una request por ubicación; la agrupación por clave de caché en el monitor es **crítica** |

##### OpenWeatherMap

| Estrategia | Evaluación | Comentario |
|------------|------------|------------|
| **A — Por ciudad** | ⚠️ | Posible vía Geocoding API (`/geo/direct?q=...`) pero la consulta de pronóstico sigue siendo por `lat/lon`; conviene cachear coords geocodificadas, no el string de ciudad |
| **B — Coordenada exacta** | ⚠️ | Válida si TTL ≥ 10 min (recomendación del proveedor); baja reutilización entre actividades cercanas |
| **C — Grilla propia** | ✅ | Redondeo a 2 decimales (~1,1 km) alinea bien con grilla ~0,25° (~28 km) del modelo — celda propia más fina que la del modelo |
| **D — Grilla del proveedor** | ✅ | Redondear `lat/lon` al paso **0,25°** (horario) o **0,6°** (5 días / 3 h) según endpoint elegido |
| **TTL** | **≥ 10 min** por ubicación | Límite explícito de uso responsable; cuota 1 000/día exige agrupación agresiva |
| **Batch** | ❌ | Un `lat/lon` por request; Geocoding es llamada aparte → cachear también resultados de geocodificación (`locationName` → coords) |

##### Visual Crossing

| Estrategia | Evaluación | Comentario |
|------------|------------|------------|
| **A — Por ciudad** | ⚠️ | Acepta `"Buenos Aires, Argentina"` en el path; geocodifica internamente. Caché por string de ciudad **funciona** pero es frágil (ambigüedad, typos, acentos) |
| **B — Coordenada exacta** | ⚠️ | Acepta `lat,lon`; respuesta devuelve coords ligeramente distintas (`latitude`/`longitude` efectivas) |
| **C — Grilla propia** | ✅ | Normalizar antes de armar el path |
| **D — Grilla del proveedor** | ✅ **Preferida** | Clave = (`latitude`, `longitude` **de la respuesta**) + rango de fechas/`forecastTimeBucket`. Evita repetir llamadas cuando distintas coords resuelven al mismo punto |
| **TTL** | 30–60 min | Cuota 1 000 registros/día; un registro puede ser multi-ubicación con `timelinemulti` |
| **Batch** | ✅ **Nativo** | `timelinemulti` con locations separadas por `\|` — reduce necesidad de caché para muchas actividades distintas en el mismo ciclo del monitor |

##### Tomorrow.io

| Estrategia | Evaluación | Comentario |
|------------|------------|------------|
| **A — Por ciudad** | ❌ | Timeline Basic solo acepta `lat,lon` |
| **B — Coordenada exacta** | ⚠️ | Respuesta incluye coords ajustadas (`location.lat/lon`); cuota 500/día penaliza duplicados |
| **C — Grilla propia** | ✅ | Geohash 5–6 razonable para pronóstico hiperlocal |
| **D — Grilla del proveedor** | ✅ **Preferida** | Usar coords de la respuesta + `timesteps` (`1h`) + bucket de `startTime`/`endTime` |
| **TTL** | 30–60 min | Cuota más baja; priorizar agrupación |
| **Batch** | ⚠️ | Una ubicación por Timeline Basic; polígonos solo en planes pagos |

#### Resumen: decisión de caché **cerrada** (ADR-020)

| Decisión | Valor |
|----------|-------|
| **Estrategia** | Geohash precisión **5** (≈ 5 km) + bucket horario de `scheduledAt` |
| **TTL** | **1 hora** |
| **Monitor** | Cada **10 minutos** |
| **Proveedores HTTP** | Cadena failover (F-008): Open-Meteo → OpenWeatherMap → Visual Crossing |

La matriz por proveedor de más arriba es contexto de cuota; no redefine la clave de caché.


### Reprogramación automática (pendiente)

- Cantidad máxima de alternativas automáticas.
- Granularidad horaria de búsqueda.
- Duración estimada de la actividad en slots.

### Notificaciones

- ~~Canales~~ → UI in-app + Telegram (ADR-033); sin email/push.
- Confirmación: `sentAt` en documento `Notification` (canal externo); in-app al persistir.

### Despliegue

- ~~Proveedor cloud concreto (F-016)~~ → VM Azure for Students (Nginx + API always-on) detrás de Cloudflare Tunnel + MongoDB Atlas; compose local con `mongo:7.0` (ADR-043, ADR-045).

### Observabilidad (Entrega 5)

**Decisiones abiertas del grupo:**

- **Mecanismo de instrumentación del backend** — Java agent, starter de Spring Boot 4 u OpenTelemetry Spring Boot starter (ADR-052, `propuesta`). Bloquea F-035 y F-036.
- **Armado del Compose y comando único** — override + profile para el legacy, todo en `compose.local.yml` o un compose aparte (ADR-053, `propuesta`). Bloquea F-034.
- **Nombres de spans, métricas y atributos** — a confirmar antes de repartir el trabajo (ADR-056, `propuesta`). Bloquea F-038.

**Hipótesis de degradación a verificar con carga (no corregir antes de medir):**

| Observación en el código | Efecto esperado bajo carga |
|--------------------------|----------------------------|
| `MongoActivityRepository.findByCriteria` trae todos los documentos que coinciden, sin `limit` ni `skip` | el tiempo de Mongo y de deserialización crece con el volumen de actividades, aunque la página pedida sea chica |
| `PageResponse.of` pagina en memoria con `subList` | memoria y CPU de la API proporcionales al total, no a la página |
| No hay índice sobre `status`, `activityType` ni `scheduledAt` (`MongoIndexConfig`) | cada búsqueda recorre la colección entera (`COLLSCAN`) |
| El filtro `location` es una regex `.*x.*` sin anclar | ni con índice sobre `locationName` se evita recorrer todo |

Si se confirma, la mejora a proponer (no hace falta implementarla, según la consigna) es paginar en Mongo (`skip`/`limit` y un `count` aparte) y agregar un índice compuesto `status` + `scheduledAt`. Se verificaría repitiendo los dos escenarios con los mismos datos. Si la carga que se puede generar en una computadora no muestra degradación, F-039 prevé una demora configurable; las conclusiones tienen que distinguir esa degradación inducida de una saturación real.

### Decisiones cerradas (referencia ADR)

| Tema | Decisión |
|------|----------|
| Identidad | `User` con `id` único (UUID) y `Role`; signup/login por **email** + password + **JWT** (ADR-014, ADR-027, ADR-037, ADR-038, ADR-039) |
| Auth | Spring Security + JWT **sin expiración** (ADR-022), con revocación por lookup en repositorio (ADR-041); claims mínimos `sub`/`role`/`iat` (ADR-040); `passwordHash`; password longitud &gt; 2; admin solo en BD; esquema simple **sin CSRF ni confirmación de email** (ADR-027) |
| Backend | Java 21 (LTS) + Spring Boot 4.1.1, servicio único (ADR-010, ADR-011, ADR-018) |
| Workers | `@Scheduled` en el mismo servicio: Monitor, Notificador (ADR-011) |
| Frontend | React + Vite + shadcn + Nginx (ADR-010) |
| DER | Desnormalizado — opción B (ADR-013) |
| Persistencia | **MongoDB 7.0** (ADR-017, ADR-025); dev vía `spring-boot-docker-compose` (ADR-026); tests con Testcontainers; nube **Atlas** (ADR-043) |
| Despliegue E3 | VM Azure `B2ats_v2` + Cloudflare Tunnel (TLS en Cloudflare); Nginx+API en el mismo host; no PaaS con scale-to-zero (ADR-043, ADR-045) |
| Votaciones | Quórum absoluto, acotado entre `minParticipants` y `maxParticipants` (ADR-019, ADR-035); un voto con cambio; cierre X h antes; reprogramar / mantener / cancelar (ADR-019); empate con quórum → cancelar (ADR-030) |
| Actividad | Plazos `joinClosesHoursBefore` / `leaveClosesHoursBefore`; cancelación manual antes del leave (ADR-031); lat/lng obligatorias (ADR-034) |
| Clima / monitor | Caché geohash 5 + TTL 1 h; worker cada 10 min (ADR-020); ventana por `warningAnticipation` (ADR-032); observaciones crudas 90 días y contador acumulado para estadísticas (ADR-046) |
| Edición de actividad | `PUT /api/activities/{externalId}`: organizador de esa actividad o `role: ADMIN`; no aplica si está `CANCELADA` o `FINALIZADA`, ni si hay una votación de reprogramación abierta (F-020) |
| Notificaciones | UI in-app + Telegram (ADR-033) |
| Invitaciones | Link con UUID de actividad (ADR-009/012) |
| JSON / persistencia | camelCase (Jackson + Mongo default, ADR-021); `id` interno no se expone |
| Zona horaria | Instantes en UTC (persistencia y API); valores de reloj en `America/Argentina/Buenos_Aires` (ADR-047) |
| Rutas HTTP | Endpoints funcionales bajo `/api`; excepciones `/actuator/**` y `/man/**` (ADR-023) |
| Escalabilidad server-side | Server stateless liviano; consultas compuestas por agregación en MongoDB (ADR-028) |
| Objetos por capa | DTO (api) → Command (application) → agregado/VO (domain) ↔ documento (infra); mappers acotados (ADR-029) |
| Observabilidad: recorrido | Solo "buscar actividades", sin clima en el camino (ADR-051) |
| Observabilidad: señales | App y front → Collector por OTLP (el front por `/otlp/` de Nginx); trazas a Jaeger; métricas a Prometheus vía exporter; Grafana sobre Prometheus; solo local (ADR-054) |
| Observabilidad: `traceId` de logs | Es el trace id W3C de OpenTelemetry; UUID propio solo si OTel está apagado (ADR-055) |

