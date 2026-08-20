# TP TACS 2026-C2 - Especificación funcional, arquitectura y modelo de datos

> Documento de diseño inicial basado en la consigna **"404 Sol not found"**.  
> El objetivo es describir **qué debe hacer el sistema**, **qué restricciones debe cumplir** y una **propuesta de arquitectura y modelo de datos independientes de tecnologías concretas**.

---

## 1. Objetivo del sistema

Construir una aplicación que permita a usuarios organizar actividades junto a otras personas y utilizar información meteorológica para decidir si pueden realizarse en la fecha y horario previstos.

El sistema debe permitir:

- crear y publicar actividades;
- definir qué condiciones climáticas son aceptables para cada actividad;
- permitir que otros usuarios encuentren actividades y se sumen;
- monitorear periódicamente el pronóstico asociado a cada actividad;
- notificar a los participantes cuando las condiciones dejen de ser aceptables;
- proponer fechas y horarios alternativos cuando el clima sea desfavorable;
- abrir y resolver votaciones entre participantes;
- reprogramar, mantener o cancelar una actividad según el resultado;
- mostrar al usuario sus actividades y votaciones pendientes;
- ofrecer información de uso de la plataforma a administradores.

La aplicación debe poder ejecutarse localmente de forma autocontenida y también publicarse en la nube.

---

## 2. Alcance funcional

### 2.1 Actores

#### Usuario

Persona identificable dentro de la aplicación. Puede buscar actividades, participar de ellas y consultar su estado.

#### Organizador

Usuario que crea una actividad. Además de las capacidades generales, define las reglas de clima, el rango permitido para una eventual reprogramación y administra las alternativas propuestas.

#### Participante

Usuario que se encuentra inscripto en una actividad. Puede recibir notificaciones y votar cuando exista una votación abierta.

#### Administrador

Usuario con acceso a métricas y estadísticas generales de uso de la plataforma.

#### Proveedor de clima

Sistema externo encargado de brindar información meteorológica actual y pronósticos.

#### Canal de notificaciones

Medio mediante el cual el sistema informa eventos importantes a los usuarios.

---

## 3. Funcionalidades esperadas

### 3.1 Gestión de actividades

El sistema debe permitir crear una actividad indicando como mínimo:

- título;
- descripción;
- tipo de actividad:
  - al aire libre;
  - techada;
  - mixta;
- ubicación:
  - ciudad; o
  - coordenadas;
- fecha y horario propuestos;
- cantidad mínima de participantes;
- cantidad máxima de participantes.

Una actividad debe mantener un estado que permita conocer su situación actual.

Estados requeridos por la consigna:

- `PROPUESTA`;
- `CONFIRMADA`;
- `REPROGRAMADA`;
- `CANCELADA`;
- `FINALIZADA`.

### 3.2 Reglas de clima por actividad

El organizador debe poder definir qué condiciones meteorológicas son aceptables para una actividad.

La consigna menciona, como mínimo:

- probabilidad máxima de lluvia;
- temperatura mínima;
- temperatura máxima;
- velocidad máxima de viento.

Estas reglas pertenecen a la actividad y deben poder evaluarse de manera independiente del proveedor externo de clima.

### 3.3 Ventana de anticipación

El organizador debe definir con cuánta anticipación desea ser notificado si el pronóstico resulta desfavorable.

Ejemplo de la consigna: `24 horas antes`.

### 3.4 Política de reprogramación

El organizador debe indicar dentro de qué rango pueden buscarse alternativas para una actividad.

Debe contemplarse al menos:

- cantidad de días hacia adelante permitidos;
- franja horaria habilitada.

Ejemplo: hasta tres días después, entre las 10:00 y las 20:00.

### 3.5 Búsqueda de actividades

Los usuarios deben poder buscar actividades disponibles.

La búsqueda debe contemplar filtros por:

- tipo de actividad;
- ubicación;
- fecha;
- otros criterios que puedan incorporarse posteriormente.

### 3.6 Gestión de participantes

Un usuario debe poder:

- sumarse a una actividad;
- bajarse de una actividad.

Debe respetarse la capacidad máxima configurada para la actividad.

### 3.7 Consulta de clima

Para las actividades en las que participa un usuario, el sistema debe permitir visualizar:

- estado actual del clima;
- pronóstico correspondiente al lugar, fecha y horario de la actividad.

### 3.8 Monitoreo automático del pronóstico

Las actividades deben permanecer bajo observación hasta que dejen de requerir monitoreo.

El sistema debe:

1. identificar las actividades activas que requieren control;
2. consultar o recuperar el pronóstico correspondiente;
3. evaluar el pronóstico contra las reglas de clima de cada actividad;
4. detectar cuándo las condiciones dejan de ser aceptables;
5. ejecutar las acciones correspondientes sin intervención manual.

### 3.9 Notificación por clima desfavorable

Cuando el pronóstico no cumpla las condiciones definidas para una actividad y se alcance la ventana de anticipación correspondiente, todos los participantes deben ser notificados.

### 3.10 Generación de alternativas

Ante un pronóstico desfavorable, el sistema debe poder generar automáticamente alternativas de fecha y horario.

Las alternativas automáticas deben:

- encontrarse dentro del rango de reprogramación definido por el organizador;
- respetar la franja horaria habilitada;
- corresponder a momentos cuyo pronóstico resulte compatible con las reglas climáticas de la actividad.

El organizador también debe poder agregar alternativas manualmente, siempre dentro del rango permitido.

### 3.11 Votaciones

Ante un pronóstico desfavorable debe abrirse una votación entre los participantes.

La votación debe permitir:

- presentar alternativas de fecha y horario;
- registrar el voto de cada participante;
- mostrar el resultado parcial;
- cerrar la votación;
- resolver el resultado.

### 3.12 Resolución de votaciones

Al finalizar una votación:

- si una alternativa alcanza las condiciones necesarias, la actividad debe reprogramarse automáticamente a la alternativa más votada;
- si ninguna alternativa alcanza el quórum mínimo, la actividad debe cancelarse.

La definición exacta de `quórum mínimo` y del momento de cierre de la votación no está especificada en la consigna y deberá definirse como decisión funcional del equipo.

### 3.13 Panel personal del usuario

Cada usuario debe poder consultar:

- actividades que organiza;
- actividades a las que se sumó;
- votaciones abiertas en las que puede participar;
- estado actual de cada actividad.

### 3.14 Notificaciones generales

El usuario debe recibir notificaciones cuando:

- una actividad de su interés esté por comenzar;
- una actividad sea reprogramada;
- una actividad sea cancelada;
- el pronóstico se vuelva desfavorable según las reglas configuradas.

### 3.15 Estadísticas de administración

El administrador debe poder visualizar estadísticas de la plataforma.

La consigna menciona, entre otras:

- actividades creadas;
- actividades reprogramadas;
- actividades canceladas por clima;
- cantidad de consultas realizadas al servicio meteorológico.

---

## 4. Funcionalidades previstas para etapas posteriores

La consigna anticipa funcionalidades que no necesariamente forman parte de las primeras entregas, pero que conviene contemplar en el diseño para evitar bloquear su incorporación futura:

- reglas climáticas personalizadas por tipo de actividad;
- sugerencia automática de los mejores días para realizar una actividad;
- historial de reprogramaciones;
- alertas por cambios bruscos del pronóstico.

Estas capacidades deben considerarse **extensiones futuras** y no confundirse con requisitos obligatorios de la primera iteración.

---

## 5. Reglas de negocio principales

### RB-01 - Identificación de usuarios

La creación y autenticación de usuarios no es el objetivo del TP, pero el sistema debe poder distinguir inequívocamente a los usuarios para aplicar los casos de uso.

### RB-02 - Capacidad

Un usuario solo puede sumarse a una actividad si existe disponibilidad dentro de su cantidad máxima de participantes.

### RB-03 - Reglas climáticas propias de cada actividad

La validez del pronóstico se determina contra las condiciones configuradas específicamente para la actividad.

### RB-04 - Reprogramaciones válidas

Toda alternativa, automática o manual, debe encontrarse dentro del rango de reprogramación establecido por el organizador.

### RB-05 - Alternativas automáticas con clima aceptable

Una alternativa generada automáticamente solo puede proponerse si satisface las reglas climáticas de la actividad.

### RB-06 - Participación en votaciones

Solo los participantes de una actividad deberían poder votar sobre su reprogramación.

> Esta regla es una interpretación natural del requerimiento "como participante quiero votar" y conviene validarla con la cátedra.

### RB-07 - Resolución automática

Al cerrar una votación, el sistema debe resolverla sin intervención manual según el resultado y el quórum configurado.

### RB-08 - Trazabilidad de estado

Toda operación que cambie el estado de una actividad debe mantener la consistencia entre actividad, participantes, votaciones y notificaciones asociadas.

---

## 6. Ciclo de vida propuesto para una actividad

El siguiente modelo de estados es una propuesta de diseño basada en los estados explícitamente pedidos por la consigna.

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

La consigna no define formalmente qué evento transforma una actividad de `PROPUESTA` a `CONFIRMADA`, por lo que esta transición deberá acordarse con el equipo/cátedra.

---

# 7. Arquitectura lógica propuesta

La arquitectura se describe en términos de **responsabilidades**, no de frameworks, lenguajes ni proveedores concretos.

## 7.1 Vista general

```mermaid
flowchart TB
    U[Usuario / Administrador]

    subgraph Presentation[Canales de interacción]
        UI[Interfaz de usuario]
        BOT[Canal conversacional / Telegram]
    end

    subgraph Application[Aplicación]
        API[API / Casos de uso]
        ACT[Gestión de actividades]
        PART[Gestión de participantes]
        SEARCH[Búsqueda]
        WEATHER_RULES[Evaluación de reglas climáticas]
        RESCHEDULE[Generación de alternativas]
        VOTING[Votaciones]
        NOTIF[Orquestación de notificaciones]
        STATS[Estadísticas]
    end

    subgraph Async[Procesamiento automático]
        MONITOR[Monitor de actividades]
        SCHED[Planificación de tareas]
    end

    subgraph Ports[Interfaces externas]
        WEATHER_PORT[Puerto de clima]
        NOTIF_PORT[Puerto de notificaciones]
        REPOSITORIES[Puertos de persistencia]
    end

    subgraph External[Servicios externos]
        WEATHER[Proveedor meteorológico]
        CHANNELS[Canales de notificación]
    end

    DB[(Persistencia)]
    CACHE[(Cache meteorológica)]

    U --> UI
    U --> BOT
    UI --> API
    BOT --> API

    API --> ACT
    API --> PART
    API --> SEARCH
    API --> VOTING
    API --> STATS

    MONITOR --> WEATHER_RULES
    MONITOR --> RESCHEDULE
    MONITOR --> VOTING
    MONITOR --> NOTIF
    SCHED --> MONITOR

    ACT --> REPOSITORIES
    PART --> REPOSITORIES
    SEARCH --> REPOSITORIES
    VOTING --> REPOSITORIES
    STATS --> REPOSITORIES

    WEATHER_RULES --> WEATHER_PORT
    RESCHEDULE --> WEATHER_PORT
    WEATHER_PORT --> CACHE
    WEATHER_PORT --> WEATHER

    NOTIF --> NOTIF_PORT
    NOTIF_PORT --> CHANNELS

    REPOSITORIES --> DB
```

---

## 7.2 Componentes y responsabilidades

### Capa de presentación

Responsable de exponer las funcionalidades a los usuarios.

Debe permitir al menos:

- crear y consultar actividades;
- buscar actividades;
- sumarse y bajarse;
- consultar clima;
- participar de votaciones;
- consultar notificaciones y estado de actividades;
- consultar estadísticas si el usuario es administrador.

La lógica de negocio no debe depender del canal de interacción elegido.

### Capa de aplicación / casos de uso

Coordina las operaciones del sistema y aplica autorizaciones funcionales.

Ejemplos de casos de uso:

- `CrearActividad`;
- `BuscarActividades`;
- `SumarseAActividad`;
- `BajarseDeActividad`;
- `ConsultarPronosticoActividad`;
- `EvaluarClimaActividad`;
- `AbrirVotacion`;
- `RegistrarVoto`;
- `CerrarVotacion`;
- `ReprogramarActividad`;
- `CancelarActividad`;
- `ObtenerMisActividades`;
- `ObtenerEstadisticas`.

### Dominio

Contiene las reglas que deberían poder ejecutarse sin infraestructura externa.

Especialmente:

- evaluación de clima;
- validación de capacidad;
- validación de alternativas;
- generación de alternativas a partir de pronósticos ya obtenidos;
- registro y conteo de votos;
- resolución de votaciones;
- transiciones de estado de una actividad.

Esto es importante porque la consigna exige poder testear la lógica de clima, generación de alternativas y votaciones **sin depender del servicio meteorológico externo**.

### Persistencia

Responsable de almacenar y recuperar la información del dominio.

La arquitectura debe evitar que las reglas de negocio dependan directamente de la forma específica de persistencia.

Esto permite que:

- la primera entrega pueda trabajar en memoria;
- una entrega posterior pueda reemplazarla por una base de datos sin reescribir la lógica central.

### Integración meteorológica

Debe existir una abstracción propia del sistema para consultar clima y pronósticos.

Responsabilidades:

- convertir una solicitud interna en una consulta al proveedor;
- adaptar la respuesta externa al modelo interno;
- aplicar caché;
- controlar límites de consultas;
- tratar errores;
- soportar indisponibilidad temporal del proveedor.

La aplicación no debería propagar al dominio los modelos específicos del proveedor externo.

### Monitor de actividades

Proceso encargado de revisar periódicamente las actividades que requieren seguimiento.

Debe:

1. obtener actividades activas;
2. determinar cuáles requieren una evaluación en ese momento;
3. obtener el pronóstico;
4. evaluar reglas;
5. detectar cambios relevantes;
6. abrir una votación cuando corresponda;
7. generar notificaciones;
8. evitar procesar varias veces el mismo evento de manera inconsistente.

### Generador de alternativas

Responsable de buscar posibles nuevas fechas y horarios dentro de la política definida por el organizador y filtrarlas según sus condiciones meteorológicas.

Debe funcionar sobre información meteorológica ya obtenida, permitiendo que su lógica sea testeable de manera aislada.

### Motor de votaciones

Responsable de:

- abrir votaciones;
- registrar votos;
- impedir votos inválidos o duplicados según la política definida;
- calcular resultados parciales;
- cerrar la votación;
- determinar una alternativa ganadora;
- evaluar quórum;
- disparar la reprogramación o cancelación correspondiente.

### Notificaciones

La lógica de negocio debe expresar **qué evento debe notificarse**, mientras que el mecanismo concreto de entrega debe encontrarse desacoplado.

Eventos mínimos:

- clima desfavorable;
- actividad próxima a comenzar;
- actividad reprogramada;
- actividad cancelada.

### Estadísticas

Debe permitir calcular o almacenar información para la vista administrativa, incluyendo las métricas explícitamente requeridas por la consigna.

---

# 8. Flujos principales

## 8.1 Crear una actividad

```mermaid
sequenceDiagram
    actor User as Organizador
    participant App as Aplicación
    participant Domain as Dominio
    participant Repo as Persistencia

    User->>App: Crear actividad + reglas + política de reprogramación
    App->>Domain: Validar datos
    Domain-->>App: Actividad válida
    App->>Repo: Guardar actividad
    Repo-->>App: Confirmación
    App-->>User: Actividad creada
```

## 8.2 Detectar clima desfavorable

```mermaid
sequenceDiagram
    participant Scheduler as Planificador
    participant Monitor as Monitor
    participant Repo as Persistencia
    participant Weather as Servicio de clima
    participant Domain as Evaluador climático
    participant Vote as Votaciones
    participant Notify as Notificaciones

    Scheduler->>Monitor: Ejecutar ciclo de monitoreo
    Monitor->>Repo: Obtener actividades a evaluar
    Repo-->>Monitor: Actividades
    Monitor->>Weather: Obtener pronóstico
    Weather-->>Monitor: Pronóstico normalizado
    Monitor->>Domain: Evaluar pronóstico contra reglas
    Domain-->>Monitor: Desfavorable
    Monitor->>Vote: Generar alternativas y abrir votación
    Monitor->>Notify: Notificar participantes
```

## 8.3 Resolver una votación

```mermaid
sequenceDiagram
    participant Scheduler as Planificador
    participant Vote as Votaciones
    participant Repo as Persistencia
    participant Activity as Actividad
    participant Notify as Notificaciones

    Scheduler->>Vote: Cerrar votaciones vencidas
    Vote->>Repo: Obtener votos y alternativas
    Repo-->>Vote: Datos de votación
    Vote->>Vote: Calcular resultado y quórum

    alt Existe alternativa ganadora válida
        Vote->>Activity: Reprogramar actividad
        Activity->>Repo: Persistir nueva fecha/estado
        Vote->>Notify: Notificar reprogramación
    else No se alcanza quórum
        Vote->>Activity: Cancelar actividad
        Activity->>Repo: Persistir cancelación
        Vote->>Notify: Notificar cancelación
    end
```

---

# 9. Modelo de datos conceptual

Aunque una de las entregas exige una base NoSQL, conviene definir primero un **modelo conceptual independiente del motor de persistencia**. Luego este modelo podrá mapearse a documentos, agregados o colecciones según las decisiones del equipo.

## 9.1 DER conceptual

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
        string display_name
        string role
    }

    ACTIVITY {
        string id PK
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
        string activity_id FK
        string status
        datetime opened_at
        datetime closes_at
        decimal quorum
    }

    VOTING_OPTION {
        string id PK
        string voting_id FK
        datetime proposed_at
        string source
    }

    VOTE {
        string id PK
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
        string user_id FK
        string activity_id FK
        string type
        string status
        datetime created_at
        datetime sent_at
    }
```

---

## 9.2 Entidades

### User

Representa a una persona identificable dentro del sistema.

Como la autenticación no forma parte central del TP, el modelo solo necesita mantener la identidad suficiente para asociar actividades, participaciones, votos y notificaciones.

### Activity

Agregado principal del sistema.

Contiene:

- datos descriptivos;
- ubicación;
- fecha y horario;
- capacidad;
- organizador;
- estado;
- anticipación para alertas.

### ActivityParticipant

Representa la relación entre usuarios y actividades.

Permite saber:

- quién participa;
- cuándo se sumó;
- si continúa activo en la actividad.

### WeatherRule

Agrupa las restricciones climáticas de la actividad.

Separarlo conceptualmente permite que en el futuro existan distintos conjuntos de reglas o reglas reutilizables por tipo de actividad.

### ReschedulingPolicy

Define el espacio dentro del cual pueden proponerse nuevas fechas y horarios.

### Voting

Representa una instancia de votación asociada a una actividad.

Una misma actividad podría atravesar más de una reprogramación a lo largo de su vida, por lo que conviene modelar las votaciones como entidades independientes.

### VotingOption

Fecha y horario alternativo ofrecido en una votación.

Debe indicar si fue:

- generada automáticamente;
- agregada manualmente por el organizador.

### Vote

Elección realizada por un participante dentro de una votación.

Debería existir una restricción lógica que evite más de un voto incompatible por usuario dentro de la misma votación, según la modalidad finalmente elegida por el equipo.

### WeatherObservation

Registro del pronóstico utilizado durante un monitoreo.

No es obligatorio que toda consulta se persista para el funcionamiento básico, pero contar con este concepto facilita:

- auditoría;
- estadísticas de consultas;
- evitar evaluaciones repetidas;
- diagnóstico de decisiones tomadas por el sistema.

### Notification

Representa una notificación que debe enviarse o fue enviada a un usuario a causa de un evento de una actividad.

---

# 10. Decisiones de diseño importantes

## 10.1 Separar dominio de servicios externos

La evaluación de clima debe recibir un pronóstico ya normalizado y devolver si satisface o no las reglas.

De esta forma puede testearse con datos controlados sin ejecutar una llamada real a un proveedor meteorológico.

## 10.2 Reemplazabilidad de persistencia

La primera entrega requiere resolver el modelo en memoria y una posterior exige persistencia.

Por eso, los casos de uso deberían depender de contratos de almacenamiento y no de una implementación concreta.

## 10.3 Procesamiento automático desacoplado de las solicitudes del usuario

El monitoreo periódico del clima no debería depender de que un usuario tenga abierta la aplicación.

Debe existir un proceso de aplicación capaz de revisar las actividades en segundo plano.

## 10.4 Idempotencia

Los procesos automáticos deberían poder repetirse sin provocar efectos duplicados.

Ejemplos:

- no abrir dos votaciones por el mismo evento climático;
- no enviar varias veces la misma notificación por una única transición;
- no resolver dos veces una misma votación.

## 10.5 Concurrencia

La aplicación debe contemplar operaciones simultáneas, especialmente:

- varios usuarios intentando ocupar el último lugar disponible;
- múltiples votos emitidos al mismo tiempo;
- cierre de una votación mientras se registra un voto;
- ejecución concurrente del monitor sobre una misma actividad.

## 10.6 Tolerancia a fallos del proveedor meteorológico

La aplicación no puede quedar inutilizable si el proveedor de clima falla.

El sistema debe poder:

- reutilizar información reciente cuando sea apropiado;
- distinguir entre "clima desfavorable" y "no fue posible consultar el clima";
- reintentar posteriormente;
- limitar la cantidad de consultas externas;
- evitar que una indisponibilidad externa bloquee funcionalidades no relacionadas con clima.

---

# 11. Requerimientos no funcionales

## 11.1 Testabilidad

- Los tests forman parte de la definición de terminado de cada caso de uso.
- La evaluación de clima debe testearse sin acceder al proveedor externo.
- La generación de alternativas debe testearse sin acceder al proveedor externo.
- La resolución de votaciones debe testearse sin acceder al proveedor externo.
- Los componentes de infraestructura deben poder reemplazarse por dobles de prueba.

## 11.2 Escalabilidad

La solución debe diseñarse para soportar:

- gran cantidad de usuarios concurrentes;
- muchas actividades simultáneas;
- numerosas actividades bajo monitoreo periódico.

La consigna aclara que no se buscan colas virtuales ni mecanismos manuales para administrar la carga.

## 11.3 Disponibilidad y resiliencia

Una falla del servicio meteorológico externo no debe inutilizar la aplicación completa.

Debe existir manejo explícito de:

- timeouts;
- errores del proveedor;
- indisponibilidad;
- límites de requests;
- uso de caché;
- reintentos cuando corresponda.

## 11.4 Seguridad

El sistema debe cumplir requisitos mínimos de seguridad.

En particular:

- manejar de forma segura cualquier credencial;
- no versionar claves de servicios externos;
- obtener secretos mediante configuración externa al código;
- proteger recursos y operaciones según el usuario que los ejecuta;
- validar datos de entrada;
- no exponer información sensible innecesariamente.

La autenticación completa no constituye el objetivo central del TP, pero la aplicación debe poder distinguir usuarios.

## 11.5 Portabilidad

La aplicación debe poder ejecutarse de forma reproducible en un entorno local y ser portable hacia la nube.

La consigna exige una forma estandarizada de levantar la aplicación y sus dependencias con un único comando en el entorno local.

## 11.6 Contenedorización

La aplicación debe ejecutarse dentro de un contenedor.

Para el entorno local debe poder levantarse conjuntamente con sus dependencias de infraestructura mediante una definición de composición reproducible.

## 11.7 Mantenibilidad

- Los métodos no triviales deben encontrarse documentados.
- Las decisiones importantes deben quedar registradas.
- El README/Wiki debe explicar cómo levantar la aplicación.
- El README/Wiki debe registrar decisiones de código y diseño relevantes.
- Debe documentarse el uso realizado de herramientas de IA.

## 11.8 Documentación de la API

Desde la primera entrega deben definirse las rutas de la API y una forma de documentación de sus contratos.

## 11.9 Usabilidad

La aplicación debe contar con una interfaz amigable y sencilla de utilizar.

Para promoción, la consigna exige implementar tanto:

- frontend;
- integración con Telegram.

## 11.10 Rendimiento

La aplicación debe ser capaz de soportar pruebas de carga.

La arquitectura debería permitir medir al menos:

- latencia de operaciones principales;
- comportamiento bajo concurrencia;
- consumo de recursos;
- capacidad de procesamiento del monitoreo automático.

## 11.11 Uso responsable de servicios externos

Las consultas meteorológicas deben minimizarse mediante mecanismos como:

- reutilización de información;
- caché;
- agrupación de consultas cuando sea posible;
- control de frecuencia;
- tratamiento de límites del proveedor.

---

# 12. Contratos de API a contemplar

La consigna exige definir rutas REST desde la primera entrega. A nivel conceptual, el sistema debería contemplar operaciones equivalentes a las siguientes.

> Los paths son orientativos y no implican una tecnología específica.

### Actividades

- `POST /activities`
- `GET /activities`
- `GET /activities/{activityId}`
- `GET /users/{userId}/activities`

### Participantes

- `POST /activities/{activityId}/participants`
- `DELETE /activities/{activityId}/participants/{userId}`

### Clima

- `GET /activities/{activityId}/weather`
- `PUT /activities/{activityId}/weather-rules`

### Reprogramación

- `PUT /activities/{activityId}/rescheduling-policy`
- `POST /activities/{activityId}/rescheduling-options`

### Votaciones

- `GET /activities/{activityId}/votings/open`
- `POST /votings/{votingId}/votes`
- `GET /votings/{votingId}/results`

### Notificaciones

- `GET /users/{userId}/notifications`

### Administración

- `GET /admin/statistics`

La lista final deberá ajustarse al modelo de interacción elegido por el equipo.

---

# 13. Estrategia de entregas

## Entrega 1 - Esqueleto de la aplicación + setup de IA

Debe existir:

- modelo de actividades;
- modelo de participantes;
- modelo de reglas climáticas;
- almacenamiento en memoria;
- rutas REST definidas;
- documentación de la API;
- aplicación ejecutable dentro de un contenedor;
- setup y documentación del uso de IA, si el equipo la utiliza;
- decisiones de arquitectura registradas cuando corresponda.

### Objetivo de arquitectura para esta entrega

La lógica principal debe quedar preparada para que la persistencia en memoria pueda reemplazarse posteriormente sin modificar el dominio.

## Entrega 2 - Interfaz + persistencia

Debe incorporarse:

- interfaz de usuario;
- persistencia mediante base de datos;
- reemplazo del almacenamiento en memoria;
- base NoSQL, por requerimiento pedagógico de la consigna.

### Objetivo de arquitectura para esta entrega

La migración desde memoria hacia persistencia real debería afectar principalmente la infraestructura, no los casos de negocio.

## Entrega 3 - Cloud

La aplicación debe:

- estar desplegada en la nube;
- mantener su portabilidad;
- conservar la posibilidad de ejecución local definida anteriormente.

---

# 14. Aspectos a definir por el equipo

La consigna deja algunos puntos abiertos. Conviene resolverlos antes de implementar las funcionalidades asociadas.

### Votaciones

- ¿Cuánto tiempo permanece abierta una votación?
- ¿Cómo se define el quórum mínimo?
- ¿El quórum es cantidad de votos, porcentaje de participantes u otra regla?
- ¿Qué ocurre ante un empate?
- ¿Un participante puede cambiar su voto?
- ¿Cada usuario puede votar solo una alternativa?

### Actividades

- ¿Cuándo una actividad pasa de `PROPUESTA` a `CONFIRMADA`?
- ¿La cantidad mínima de participantes afecta la confirmación?
- ¿Hasta qué momento puede sumarse o bajarse un usuario?
- ¿Puede el organizador cancelar manualmente una actividad?

### Monitoreo

- ¿Con qué frecuencia debe reevaluarse el pronóstico?
- ¿Desde cuánto tiempo antes de la actividad comienza el monitoreo?
- ¿Cuánto tiempo puede considerarse válida una respuesta cacheada?
- ¿Qué hacer si el proveedor meteorológico no responde cerca del horario de la actividad?

### Alternativas

- ¿Cuántas alternativas automáticas se deben ofrecer?
- ¿Cuál es la granularidad horaria para buscarlas?
- ¿Las alternativas deben respetar alguna duración estimada de la actividad?

### Notificaciones

- ¿Qué canal o canales se utilizan en cada entrega?
- ¿Se necesita confirmación de entrega?
- ¿Se guardará historial de notificaciones?

### Identidad

- ¿Cómo se representarán los usuarios durante las primeras entregas si no se implementa autenticación completa?
- ¿Cómo se distinguirá a un administrador de un usuario común?

---

# 15. Criterios de aceptación arquitectónicos

Antes de considerar sólida la arquitectura, debería ser posible responder **sí** a estas preguntas:

- ¿Puedo testear una regla climática sin llamar a Internet?
- ¿Puedo testear la generación de alternativas con pronósticos ficticios?
- ¿Puedo testear una votación completamente en memoria?
- ¿Puedo reemplazar el proveedor meteorológico sin modificar el dominio?
- ¿Puedo reemplazar la persistencia en memoria por una base sin reescribir los casos de uso?
- ¿Una caída del proveedor de clima deja disponibles las funciones que no dependen de él?
- ¿Puedo evitar que dos procesos abran dos votaciones para el mismo evento?
- ¿Puedo evitar superar el máximo de participantes ante solicitudes concurrentes?
- ¿La interfaz de usuario depende solo de los casos de uso/API y no de la persistencia?
- ¿La aplicación puede ejecutarse localmente de forma reproducible?
- ¿Los secretos y claves externas permanecen fuera del repositorio?
- ¿Las decisiones importantes de arquitectura están documentadas?

---

# 16. Estructura conceptual sugerida del proyecto

Esta estructura representa responsabilidades y no carpetas o nombres obligatorios.

```text
application/
  activities/
  participation/
  search/
  weather/
  rescheduling/
  voting/
  notifications/
  statistics/

domain/
  activity/
  weather/
  voting/
  shared/

infrastructure/
  persistence/
  weather-provider/
  notifications/
  scheduling/
  cache/

interfaces/
  api/
  frontend/
  telegram/

tests/
  unit/
  integration/
  load/

docs/
  api/
  architecture/
  adr/
  ai-usage/
```

---

# 17. Resumen

El núcleo del TP no es solamente un CRUD de actividades. El problema principal combina cuatro capacidades:

1. **gestión colaborativa de actividades**;
2. **evaluación automática de condiciones meteorológicas**;
3. **reprogramación mediante alternativas y votaciones**;
4. **procesamiento periódico, resiliente y escalable**.

Por eso, la arquitectura debería mantener especialmente separados:

- las reglas de negocio;
- la integración meteorológica;
- la persistencia;
- los procesos automáticos;
- los canales de interacción y notificación.

Esa separación permite cumplir tanto los requisitos funcionales como los no funcionales de testabilidad, portabilidad, resiliencia, escalabilidad y mantenibilidad indicados en la consigna.
