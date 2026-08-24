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


### Fuera de alcance central (consigna / entregas)

- Cambio o recuperación de contraseña; update de perfil de usuario — fuera de estas entregas (ADR-016).
- Autenticación OAuth / proveedores externos.

### Stack tecnológico (decidido — ADR-010, ADR-011)

| Capa | Tecnología | Rol |
|------|------------|-----|
| **Backend** | Java 21 (LTS) + Spring Boot 4.1 |
| **Build** | Maven (wrapper `mvnw` versionado en el repo) | API REST, dominio, puertos/adaptadores, `@Scheduled` workers, **Spring Security + JWT** |
| **Frontend** | React + Vite + shadcn/ui | SPA; consume API REST |
| **Servidor web** | Nginx | Estáticos del frontend + reverse proxy a la API |
| **Persistencia** | En memoria (entrega 1) → **MongoDB** (entrega 2+) | Adaptador intercambiable (ADR-002, ADR-017) |
| **Despliegue backend** | **Servicio único** | Monitor, notificador y API en el mismo proceso JVM |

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
| **Administrador**           | Usuario con `admin: true` en base; acceso a métricas (HU-14)                                | UI                    |
| **Proveedor de clima**      | Sistema externo de pronósticos                                                               | Puerto de integración |
| **Canal de notificaciones** | Medio de entrega de eventos (UI, push, Telegram, etc.)                                       | Puerto de integración |


### Identidad y acceso (ADR-012, ADR-014, ADR-015, ADR-016)

Login con **`username` + `password`**. La contraseña se persiste como **`password_hash`**. Los **endpoints exigen JWT** con claims del usuario (sin incluir el hash).

```mermaid
flowchart TD
    Register[POST /auth/register]
    Login[POST /auth/login]
    JWT[JWT con claims del usuario]
    API[Endpoints protegidos]
    Create[Crear actividad]
    Link[Link con UUID de actividad]
    Join[Sumarse a actividad]
    DB[(users.admin)]

    Register -->|admin false + password_hash| JWT
    Login --> DB
    DB --> JWT
    JWT --> API
    JWT --> Create
    Create --> Org[Organizador = sub del JWT]
    Create --> Act[Actividad external_id UUID]
    Org --> Link
    Link --> Join
    Join --> Login
```

| Flujo | Comportamiento |
|-------|----------------|
| **Registro** | Cliente envía `username`, `password`, `phone`, `email`; backend valida password (longitud &gt; 2), persiste `password_hash`, `admin: false`, y devuelve **JWT**. |
| **Login** | Cliente envía `username` + `password`; backend verifica hash y devuelve JWT con claim **`admin`** leído de base. |
| **Requests API** | Header `Authorization: Bearer <token>`; backend extrae claims. |
| **Crear actividad** | `sub` (external_id) del JWT queda como organizador. |
| **Invitar** | Link con `external_id` (UUID) de la actividad. |
| **Participar** | Usuario hace login (o registro) y se suma con token autenticado. |
| **Admin** | Claim booleano **`admin: true`** en JWT; se asigna **solo en base de datos** (sin UI ni API de promoción). |
| **Fuera de alcance** | Cambio/recuperación de contraseña; update de usuario/perfil. |

#### Claims del JWT (orientativos)

| Claim | Contenido |
|-------|-----------|
| `sub` | `User.external_id` (UUID) |
| `username` | Nombre de usuario |
| `phone` | Teléfono E.164 |
| `email` | Email |
| `admin` | `true` \| `false` — copiado de `User.admin` al emitir token |
| `exp` / `iat` | Expiración y emisión estándar JWT |

Formato de teléfono: **E.164** (`+54911...`), normalizado en backend antes de persistir y emitir token. Contraseña: longitud **mayor a 2**; sin otras reglas de complejidad.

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
| HU-11 | Reprogramar automáticamente o cancelar por quórum           | `CerrarVotacion`, `ReprogramarActividad`, `CancelarActividad` | Entrega 2+  |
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

    subgraph Backend[Servicio único — Java 21 + Spring Boot 4.1]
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

    DB[(MongoDB)]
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



### Tabla de componentes


| Componente                   | Capa                 | Responsabilidad                                          | Interfaces expuestas                 |
| ---------------------------- | -------------------- | -------------------------------------------------------- | ------------------------------------ |
| Interfaz de usuario          | Presentación         | SPA React + Vite + shadcn; flujos usuario y admin        | API REST                             |
| Nginx                        | Presentación         | Estáticos del frontend; reverse proxy `/api` → backend   | Spring Boot                          |
| Canal Telegram               | Presentación         | Mismos casos de uso por canal conversacional             | API REST                             |
| Orquestador API              | Aplicación           | Coordina casos de uso; valida JWT y extrae claims          | REST (contratos orientativos)        |
| Gestión de actividades       | Aplicación           | CRUD actividad, transiciones de estado                   | Repositorio actividades, dominio     |
| Gestión de participantes     | Aplicación           | Alta/baja, validación de capacidad                       | Repositorio participantes, dominio   |
| Búsqueda                     | Aplicación           | Filtros por tipo, ubicación, fecha                       | Repositorio actividades              |
| Evaluación reglas climáticas | Aplicación + Dominio | Evalúa pronóstico normalizado vs reglas                  | Dominio (sin red)                    |
| Generación de alternativas   | Aplicación + Dominio | Propone fechas/horarios válidos con buen clima           | Política reprogramación, pronósticos |
| Motor de votaciones          | Aplicación + Dominio | Abrir, registrar votos, cerrar, quórum, ganador          | Repositorio votaciones, dominio      |
| Orquestación notificaciones  | Aplicación           | Decide qué notificar; delega entrega                     | Puerto notificaciones                |
| Estadísticas                 | Aplicación           | Métricas admin (creadas, reprogramadas, consultas clima) | Repositorios, observaciones clima    |
| Monitor de actividades       | Worker `@Scheduled`  | Ciclo: evaluar clima → votación → notificar              | Repositorios, clima, votaciones      |
| Planificador                 | Worker `@Scheduled`  | Dispara monitor y cierre de votaciones                     | Monitor, Votaciones                  |
| Notificador                  | Worker `@Scheduled`  | Entrega notificaciones pendientes                        | Puerto notificaciones                |
| Puerto de clima              | Infraestructura      | Adapta proveedor externo, caché, límites, errores        | Modelo interno de pronóstico         |
| Puerto de notificaciones     | Infraestructura      | Entrega por canal configurado                            | Eventos de dominio                   |
| Puertos de persistencia      | Infraestructura      | Almacenamiento intercambiable (memoria → MongoDB)        | Contratos por agregado               |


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

    alt Alternativa ganadora con quórum
        Dom-->>Vote: Reprogramar
        Vote->>Act: Actualizar fecha + estado REPROGRAMADA
        Act->>Repo: Persistir
        Vote->>Notif: Notificar reprogramación
    else Sin quórum
        Dom-->>Vote: Cancelar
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
    Part->>Dom: Validar capacidad (max_participants)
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

---

## 8. Reglas de negocio relevantes


| ID    | Regla                                                          | Impacto arquitectónico                                |
| ----- | -------------------------------------------------------------- | ----------------------------------------------------- |
| RB-01 | Usuarios distinguibles con credenciales                        | `User` con perfil + `password_hash`; sesión **JWT** (`sub`, `username`, `phone`, `email`, `admin`) — ADR-012/014/015/016 |
| RB-02 | Capacidad máxima al sumarse                                    | Validación en dominio + persistencia atómica          |
| RB-03 | Reglas climáticas propias por actividad                        | WeatherRule embebido/enlazado a Activity              |
| RB-04 | Alternativas dentro del rango del organizador                  | ReschedulingPolicy en generador                       |
| RB-05 | Alternativas auto solo con clima aceptable                     | Evaluador en generador, testeable sin red             |
| RB-06 | Solo participantes votan                                       | Autorización en RegistrarVoto                         |
| RB-07 | Resolución automática al cerrar votación                       | Motor de votaciones + planificador                    |
| RB-08 | Consistencia actividad–participantes–votaciones–notificaciones | Transacciones o compensación; idempotencia en monitor |


---

## 9. Requisitos no funcionales (impacto arquitectónico)


| Requisito                     | Implicación de diseño                                                                          |
| ----------------------------- | ---------------------------------------------------------------------------------------------- |
| **Testabilidad**              | Dominio de clima, alternativas y votaciones sin proveedor externo; dobles de prueba en puertos |
| **Escalabilidad**             | Monitor stateless o con locks; caché clima; sin colas manuales (consigna)                      |
| **Resiliencia clima**         | Caché, reintentos, distinguir "desfavorable" vs "no consultable"; app usable sin clima         |
| **Idempotencia**              | No duplicar votaciones/notificaciones/resoluciones por mismo evento                            |
| **Concurrencia**              | Capacidad, votos simultáneos, cierre vs voto, monitor concurrente                              |
| **Seguridad**                 | JWT en endpoints; secretos por configuración; validación entrada; admin por claim booleano `admin` (ADR-015) |
| **Portabilidad**              | Contenedor + composición local reproducible; despliegue nube sin perder local                  |
| **API documentada**           | Contratos REST desde entrega 1 (OpenAPI recomendado en consigna)                               |
| **Usabilidad / promoción**    | Frontend + integración Telegram (condición promoción, PDF)                                     |
| **Load test**                 | Arquitectura medible (latencia, concurrencia, monitor)                                         |
| **Uso responsable API clima** | Caché, límites, agrupación, control frecuencia — ver §10 *Caché meteorológica* |


### Contratos API orientativos (entrega 1+)

Recursos expuestos con `{external_id}` (UUID). Endpoints protegidos con **`Authorization: Bearer <JWT>`** salvo rutas públicas documentadas.


| Área           | Operaciones conceptuales                                                                       |
| -------------- | ---------------------------------------------------------------------------------------------- |
| Auth           | `POST /auth/login`, `POST /auth/register` — emiten JWT *(públicos)*                            |
| Usuarios       | `GET /users/{external_id}`, `GET /users/{external_id}/activities`                              |
| Actividades    | `POST/GET /activities`, `GET /activities/{external_id}`                                      |
| Participantes  | `POST/DELETE /activities/{external_id}/participants`                                           |
| Invitación     | `GET /activities/{external_id}/join` *(público)* → luego JWT para sumarse                      |
| Clima          | `GET /activities/{external_id}/weather`, `PUT /activities/{external_id}/weather-rules`         |
| Reprogramación | `PUT /activities/{external_id}/rescheduling-policy`, `POST .../rescheduling-options`           |
| Votaciones     | `GET .../votings/open`, `POST /votings/{external_id}/votes`, `GET .../results`                 |
| Notificaciones | `GET /users/{external_id}/notifications`                                                       |
| Admin          | `GET /admin/statistics` — requiere claim `admin: true`                                         |


### Criterios de aceptación arquitectónicos

- ¿Testeo reglas climáticas sin Internet? **Sí** (dominio + pronósticos ficticios).
- ¿Reemplazo proveedor clima sin tocar dominio? **Sí** (puerto/adaptador).
- ¿Reemplazo memoria por MongoDB sin reescribir casos de uso? **Sí** (puertos persistencia).
- ¿Evito votaciones duplicadas por mismo evento? **Diseño con idempotencia** (pendiente detalle §10).
- ¿Caída del proveedor deja operativas funciones no climáticas? **Sí** (degradación graceful).

---

## 10. Conflictos y decisiones pendientes

Puntos abiertos de la consigna que **no** se cierran en este documento. Las decisiones cerradas están en `arquitecture_decisions.md`.

### Conflictos entre fuentes


| Tema                  | PDF                                           | Especificación                    | Estado                                                                                           |
| --------------------- | --------------------------------------------- | --------------------------------- | ------------------------------------------------------------------------------------------------ |
| Resultado de votación | Menciona reprogramar, **mantener** o cancelar | Reprogramar o cancelar por quórum | **Pendiente** — validar con cátedra si "mantener" implica no reprogramar ante clima desfavorable |
| Telegram              | Obligatorio para **promoción**                | Mencionado como canal             | Alineado — arquitectura prevé canal conversacional desde diseño                                  |


### Modelo de datos

- ~~Elegir entre DER normalizado y desnormalizado~~ → **desnormalizado (ADR-013)**.
- Unidad de `required_quorum` en Voting: cantidad absoluta vs porcentaje de participantes.

### Votaciones (pendiente equipo/cátedra)

- Duración de votación abierta y momento de cierre.
- Definición de quórum (cantidad absoluta, porcentaje participantes, otro).
- Desempate entre alternativas.
- ¿Cambio de voto permitido?
- ¿Un voto por usuario por votación?

### Actividades (pendiente)

- Evento exacto `PROPUESTA` → `CONFIRMADA`.
- ¿Mínimo de participantes afecta confirmación?
- Plazo para sumarse/bajarse.
- ¿Cancelación manual por organizador?

### Monitoreo (pendiente)

- Frecuencia de reevaluación del pronóstico.
- Inicio del monitoreo respecto a la fecha de actividad.
- Comportamiento si proveedor no responde cerca del horario.

### Caché meteorológica (pendiente)

La consigna exige caché y agrupación de consultas, pero no define granularidad ni TTL. La caché es **independiente** de `WeatherObservation`: la caché es efímera y compartida; la observación es bitácora por actividad (auditoría, idempotencia, HU-14).

#### Estrategia de clave de caché — opciones en evaluación

| Opción | Descripción | Pros | Contras |
|--------|-------------|------|---------|
| **A — Por ciudad** | Clave = `location_name` + bucket temporal | Simple | Imprecisa; dos puntos distintos de la misma ciudad comparten pronóstico; no aplica si la actividad solo tiene coordenadas |
| **B — Por coordenada exacta** | Clave = `(lat, lon)` sin normalizar + bucket temporal | Máxima precisión | Casi sin hits de caché; actividades cercanas no comparten entrada |
| **C — Por grilla geográfica** *(recomendada)* | Clave = `(geo_cell, forecast_time_bucket)` | Balance precisión/reutilización; alineada con APIs meteorológicas | Hay que definir resolución de celda |
| **D — Grilla del proveedor** | Misma resolución que la grilla nativa del proveedor externo | Cero discrepancia caché ↔ API | Acopla la clave al adaptador del proveedor |

#### Sub-opciones para grilla geográfica (opción C)

| Sub-opción | Mecanismo | Resolución orientativa |
|------------|-----------|------------------------|
| **C1 — Redondeo lat/lon** | Truncar coordenadas a N decimales | 2 decimales ≈ 1,1 km *(default sugerido)*; 3 decimales ≈ 110 m |
| **C2 — Geohash** | String geohash de precisión fija | Precisión 5 ≈ 5 km; precisión 6 ≈ 1,2 km |
| **C3 — H3** | Índice hexagonal (Uber) | Resolución 7 ≈ 1,2 km; más uniforme, mayor complejidad |

#### Otros puntos pendientes de la caché

- **Bucket temporal:** truncar `scheduled_at` a hora (`2026-08-22T15`) u otra resolución según el proveedor.
- **Geocodificación:** si la actividad solo tiene `location_name`, geocodificar una vez y luego aplicar la grilla elegida sobre las coordenadas resultantes.
- **TTL por horizonte del pronóstico** *(valores orientativos, no cerrados)*:

  | Horizonte | TTL sugerido |
  |-----------|--------------|
  | Mismo día / &lt; 24 h | 15–30 min |
  | 1–3 días | 1–2 h |
  | &gt; 3 días | 4–6 h |

- **Agrupación en el monitor:** antes de llamar al proveedor, agrupar actividades por clave de caché para minimizar consultas externas (requerimiento de uso responsable de la API).
- **Capa de responsabilidad:** la grilla y la caché viven en el **puerto de clima** (infraestructura); el dominio solo recibe pronóstico normalizado.

#### Proveedores candidatos (pendiente)

Opciones viables para el **puerto de clima** (adaptador intercambiable). Cuotas free tier sujetas a cambio; verificar licencia comercial antes de producción.

| Proveedor | Free tier orientativo | Ubicación | Pronóstico | Geocodificación | Notas para el TP |
|-----------|----------------------|-----------|------------|-----------------|------------------|
| **[Open-Meteo](https://open-meteo.com/)** | ~10 000 req/día sin API key (uso no comercial) | `latitude`, `longitude` | Horario hasta 16 días; modelos 1–11 km | No incluida; requiere geocoder externo o coords en Activity | Muy conveniente para entrega 1 (sin key); licencia [CC BY 4.0](https://open-meteo.com/en/features); devuelve coords de la **celda de grilla** usada |
| **[OpenWeatherMap](https://openweathermap.org/api)** | ~1 000 req/día | `lat`, `lon` en todos los endpoints | One Call: minuto (1 h), horario (48 h), diario (8 d); grilla ~0,25° (horario) | [Geocoding API](https://docs.openweather.co.uk/api/geocoding-api) incluida | Más adoptado; documentación recomienda **no consultar la misma ubicación más de 1 vez cada 10 min** |
| **[Visual Crossing](https://www.visualcrossing.com/weather-api/)** | ~1 000 registros/día | Dirección, ciudad o `lat,lon` en path | Timeline unificado: histórico + actual + pronóstico horario | Geocodifica al resolver; devuelve `resolvedAddress` y coords efectivas | Endpoint [`timelinemulti`](https://www.visualcrossing.com/resources/documentation/weather-api/using-the-timeline-weather-api-with-multiple-locations-in-the-same-request/) agrupa varias ubicaciones en **una sola request** |
| **[Tomorrow.io](https://www.tomorrow.io/weather-api/)** | ~500 req/día (free) | `location=lat,lon` (Basic); polígonos en planes superiores | Timeline 1 h / 1 d; hasta 14 d; capas hiperlocales | No incluida en free; requiere coords | Modelos propios; respuesta incluye coords ajustadas del punto consultado |
| **Weatherstack / AccuWeather** | 50–100 req/día | Variable | Limitado en free | Parcial | Cuota muy baja para monitor periódico + muchas actividades — **descartados** para uso principal |

**Pendiente:** elegir proveedor (o primario + fallback) según cuota estimada del monitor, licencia del TP y variables requeridas (`pop`, temperatura, viento).

#### Caché por proveedor × estrategia

La estrategia óptima depende de **cómo el proveedor resuelve ubicación y tiempo**. Matriz orientativa (✅ adecuada · ⚠️ usable con trade-offs · ❌ desaconsejada):

##### Open-Meteo

| Estrategia | Evaluación | Comentario |
|------------|------------|------------|
| **A — Por ciudad** | ❌ | No acepta nombre de ciudad; exige coordenadas |
| **B — Coordenada exacta** | ⚠️ | Funciona, pero el API **snappea** a una celda de modelo; dos coords cercanas generan la misma respuesta y duplican llamadas |
| **C — Grilla propia** | ✅ | Buena opción genérica (geohash 5 o 2 decimales) |
| **D — Grilla del proveedor** | ✅ **Preferida** | La respuesta devuelve `latitude`/`longitude` de la **celda real** usada ([docs](https://open-meteo.com/en/docs)); usar esas coords + `forecast_time_bucket` como clave. Parámetro `cell_selection` (`land`/`sea`/`nearest`) alinea selección de celda |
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
| **Batch** | ❌ | Un `lat/lon` por request; Geocoding es llamada aparte → cachear también resultados de geocodificación (`location_name` → coords) |

##### Visual Crossing

| Estrategia | Evaluación | Comentario |
|------------|------------|------------|
| **A — Por ciudad** | ⚠️ | Acepta `"Buenos Aires, Argentina"` en el path; geocodifica internamente. Caché por string de ciudad **funciona** pero es frágil (ambigüedad, typos, acentos) |
| **B — Coordenada exacta** | ⚠️ | Acepta `lat,lon`; respuesta devuelve coords ligeramente distintas (`latitude`/`longitude` efectivas) |
| **C — Grilla propia** | ✅ | Normalizar antes de armar el path |
| **D — Grilla del proveedor** | ✅ **Preferida** | Clave = (`latitude`, `longitude` **de la respuesta**) + rango de fechas/`forecast_time_bucket`. Evita repetir llamadas cuando distintas coords resuelven al mismo punto |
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

#### Resumen: decisión compuesta pendiente

| Decisión | Opciones |
|----------|----------|
| **Proveedor** | Open-Meteo · OpenWeatherMap · Visual Crossing · Tomorrow.io |
| **Estrategia de caché** | A · B · C · D (ver matriz por proveedor arriba) |
| **Geocoder externo** | Necesario si proveedor no geocodifica y Activity solo tiene `location_name` (Open-Meteo, Tomorrow.io); OpenWeatherMap y Visual Crossing lo cubren parcialmente |
| **Estimación de cuota** | `(actividades activas / keys de caché únicas) × (ciclos del monitor por día)` + consultas bajo demanda HU-07 — calcular antes de elegir proveedor |

**Combinaciones sugeridas para evaluar en implementación:**

| Combo | Proveedor | Caché | Por qué |
|-------|-----------|-------|---------|
| **1 — TP / dev** | Open-Meteo | **D** (celda devuelta) + bucket horario | Sin API key, cuota generosa, ideal entrega 1 |
| **2 — Cuota ajustada** | OpenWeatherMap | **D** (0,25°) + TTL 10 min + geocoding cacheado | Ecosistema maduro; exige disciplina de cuota |
| **3 — Batch monitor** | Visual Crossing | **D** + `timelinemulti` por ciclo | Menos dependencia de caché si el monitor agrupa en una sola request |
| **4 — Hiperlocal** | Tomorrow.io | **C/D** + agrupación estricta | Solo si la cuota estimada entra en 500/día |


- Cantidad máxima de alternativas automáticas.
- Granularidad horaria de búsqueda.
- Duración estimada de la actividad en slots.

### Notificaciones (pendiente)

- Canales por entrega (UI, Telegram, otros).
- Confirmación de entrega e historial.

### Decisiones cerradas (referencia ADR)

| Tema | Decisión |
|------|----------|
| Identidad | Perfil + login/registro con password + **JWT** (`admin` booleano) (ADR-014, ADR-015, ADR-016) |
| Auth | Spring Security + JWT + `password_hash`; password longitud &gt; 2; admin solo en BD (ADR-016) |
| Backend | Java 21 (LTS) + Spring Boot 4.1, servicio único (ADR-010, ADR-011, ADR-018) |
| Workers | `@Scheduled` en el mismo servicio: Monitor, Notificador (ADR-011) |
| Frontend | React + Vite + shadcn + Nginx (ADR-010) |
| DER | Desnormalizado — opción B (ADR-013) |
| Persistencia E2+ | **MongoDB** (ADR-017) |
| Invitaciones | Link con UUID de actividad (ADR-009/012) |

