# Arquitectura del sistema — 404 Sol not found

> Documento vivo mantenido por la skill `architecture-designer`.  
> Describe la arquitectura **sin tecnologías concretas**.  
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
| **2**   | Interfaz de usuario + persistencia NoSQL (solo infraestructura cambia)              |
| **3**   | Despliegue en nube manteniendo portabilidad y ejecución local                       |


### Fuera de alcance central (consigna)

- Autenticación/registro de usuarios como objetivo principal (sí se requiere identidad distinguible).
- Elección de stack tecnológico en este documento.

### Extensiones futuras a contemplar en el diseño

Reglas climáticas por tipo de actividad, sugerencia de mejores días, historial de reprogramaciones, alertas por cambios bruscos del pronóstico.

---

## 2. Actores


| Actor                       | Descripción                                                                                  | Interacción           |
| --------------------------- | -------------------------------------------------------------------------------------------- | --------------------- |
| **Usuario**                 | Persona identificable; busca actividades y participa                                         | UI, Telegram          |
| **Organizador**             | Usuario que crea actividad; define reglas climáticas, anticipación y rango de reprogramación | UI, Telegram          |
| **Participante**            | Usuario inscripto; recibe notificaciones y vota                                              | UI, Telegram          |
| **Administrador**           | Acceso a métricas de uso de la plataforma                                                    | UI                    |
| **Proveedor de clima**      | Sistema externo de pronósticos                                                               | Puerto de integración |
| **Canal de notificaciones** | Medio de entrega de eventos (UI, push, Telegram, etc.)                                       | Puerto de integración |


---

## 3. Historias de usuario / casos de uso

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
        UI[Interfaz de usuario]
        BOT[Canal conversacional / Telegram]
    end

    subgraph Application[Capa de aplicación]
        API[Orquestador de casos de uso]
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

    subgraph Async[Procesamiento automático]
        MONITOR[Monitor de actividades]
        SCHED[Planificador de tareas]
    end

    subgraph Ports[Puertos / adaptadores]
        WEATHER_PORT[Puerto de clima]
        NOTIF_PORT[Puerto de notificaciones]
        REPOS[Puertos de persistencia]
    end

    subgraph External[Servicios externos]
        WEATHER[Proveedor meteorológico]
        CHANNELS[Canales de notificación]
    end

    DB[(Persistencia NoSQL)]
    CACHE[(Caché meteorológica)]

    U --> UI
    U --> BOT
    UI --> API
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

    MONITOR --> WEATHER_RULES
    MONITOR --> RESCHEDULE
    MONITOR --> VOTING
    MONITOR --> NOTIF
    SCHED --> MONITOR

    ACT --> REPOS
    PART --> REPOS
    SEARCH --> REPOS
    VOTING --> REPOS
    STATS --> REPOS
    NOTIF --> REPOS

    WEATHER_RULES --> WEATHER_PORT
    RESCHEDULE --> WEATHER_PORT
    WEATHER_PORT --> CACHE
    WEATHER_PORT --> WEATHER

    NOTIF --> NOTIF_PORT
    NOTIF_PORT --> CHANNELS

    REPOS --> DB
```



### Tabla de componentes


| Componente                   | Capa                 | Responsabilidad                                          | Interfaces expuestas                 |
| ---------------------------- | -------------------- | -------------------------------------------------------- | ------------------------------------ |
| Interfaz de usuario          | Presentación         | Pantallas y flujos para usuarios y admin                 | Casos de uso vía API                 |
| Canal Telegram               | Presentación         | Mismos casos de uso por canal conversacional             | Casos de uso vía API                 |
| Orquestador API              | Aplicación           | Coordina casos de uso, autorización funcional            | REST (contratos orientativos)        |
| Gestión de actividades       | Aplicación           | CRUD actividad, transiciones de estado                   | Repositorio actividades, dominio     |
| Gestión de participantes     | Aplicación           | Alta/baja, validación de capacidad                       | Repositorio participantes, dominio   |
| Búsqueda                     | Aplicación           | Filtros por tipo, ubicación, fecha                       | Repositorio actividades              |
| Evaluación reglas climáticas | Aplicación + Dominio | Evalúa pronóstico normalizado vs reglas                  | Dominio (sin red)                    |
| Generación de alternativas   | Aplicación + Dominio | Propone fechas/horarios válidos con buen clima           | Política reprogramación, pronósticos |
| Motor de votaciones          | Aplicación + Dominio | Abrir, registrar votos, cerrar, quórum, ganador          | Repositorio votaciones, dominio      |
| Orquestación notificaciones  | Aplicación           | Decide qué notificar; delega entrega                     | Puerto notificaciones                |
| Estadísticas                 | Aplicación           | Métricas admin (creadas, reprogramadas, consultas clima) | Repositorios, observaciones clima    |
| Monitor de actividades       | Async                | Ciclo: evaluar clima → votación → notificar              | Repositorios, clima, votaciones      |
| Planificador                 | Async                | Dispara monitor periódicamente                           | Monitor                              |
| Puerto de clima              | Infraestructura      | Adapta proveedor externo, caché, límites, errores        | Modelo interno de pronóstico         |
| Puerto de notificaciones     | Infraestructura      | Entrega por canal configurado                            | Eventos de dominio                   |
| Puertos de persistencia      | Infraestructura      | Almacenamiento intercambiable (memoria → NoSQL)          | Contratos por agregado               |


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
| **A — Normalizado** | [`diagrams/der-normalized.md`](diagrams/der-normalized.md) | Entidad por concepto; `WeatherRule`, `ReschedulingPolicy`, `ActivityParticipant` y `VotingOption` separadas |
| **B — Desnormalizado** | [`diagrams/der-denormalized.md`](diagrams/der-denormalized.md) | Agregados con datos embebidos; fusiona reglas 1:1 en `Activity`, participantes y opciones en arrays |

La entrega 2 exige NoSQL; ambas opciones incluyen mapeo sugerido a colecciones/documentos. La decisión entre A y B queda pendiente (§10).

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
| RB-01 | Usuarios distinguibles sin auth completa                       | Identificador en User; estrategia por definir (§10)   |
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
| **Seguridad**                 | Secretos por configuración; validación entrada; autorización por rol                           |
| **Portabilidad**              | Contenedor + composición local reproducible; despliegue nube sin perder local                  |
| **API documentada**           | Contratos REST desde entrega 1 (OpenAPI recomendado en consigna)                               |
| **Usabilidad / promoción**    | Frontend + integración Telegram (condición promoción, PDF)                                     |
| **Load test**                 | Arquitectura medible (latencia, concurrencia, monitor)                                         |
| **Uso responsable API clima** | Caché, límites, agrupación, control frecuencia                                                 |


### Contratos API orientativos (entrega 1+)

Los path parameters `{id}` usan `**external_id**` (UUID), no el `id` interno de persistencia.


| Área           | Operaciones conceptuales                                                                       |
| -------------- | ---------------------------------------------------------------------------------------------- |
| Actividades    | `POST/GET /activities`, `GET /activities/{external_id}`, `GET /users/{external_id}/activities` |
| Participantes  | `POST/DELETE /activities/{external_id}/participants/{user_external_id}`                        |
| Clima          | `GET /activities/{external_id}/weather`, `PUT /activities/{external_id}/weather-rules`         |
| Reprogramación | `PUT /activities/{external_id}/rescheduling-policy`, `POST .../rescheduling-options`           |
| Votaciones     | `GET .../votings/open`, `POST /votings/{external_id}/votes`, `GET .../results`                 |
| Notificaciones | `GET /users/{external_id}/notifications`                                                       |
| Admin          | `GET /admin/statistics`                                                                        |


### Criterios de aceptación arquitectónicos

- ¿Testeo reglas climáticas sin Internet? **Sí** (dominio + pronósticos ficticios).
- ¿Reemplazo proveedor clima sin tocar dominio? **Sí** (puerto/adaptador).
- ¿Reemplazo memoria por NoSQL sin reescribir casos de uso? **Sí** (puertos persistencia).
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


### Modelo de datos (pendiente)

- Elegir entre DER normalizado (opción A) y desnormalizado (opción B) al implementar persistencia NoSQL.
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
- TTL de caché meteorológica.
- Comportamiento si proveedor no responde cerca del horario.

### Alternativas (pendiente)

- Cantidad máxima de alternativas automáticas.
- Granularidad horaria de búsqueda.
- Duración estimada de la actividad en slots.

### Notificaciones (pendiente)

- Canales por entrega (UI, Telegram, otros).
- Confirmación de entrega e historial.

### Identidad (pendiente)

- Representación de usuarios en entregas sin auth completa.
- Distinción administrador vs usuario común.

