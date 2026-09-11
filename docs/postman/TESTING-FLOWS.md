# Flujos de Testing - PlanCast API

Este documento describe flujos completos de testing que cubren escenarios end-to-end de la aplicación.

## 🎯 Flujo 1: Usuario Nuevo → Crear Actividad → Otro Usuario se Une

### Paso 1: Registrar Usuario Organizador
**Colección**: `01-Auth`  
**Request**: `Signup`

```json
POST /api/auth/signup
{
  "email": "org1@example.com",
  "password": "password123"
}
```

El `username` se deriva del email (`org1`) y el `role` es `USER`.

✅ Guarda automáticamente el `token` en las variables.

### Paso 2: Crear Actividad
**Colección**: `02-Activities`  
**Request**: `Create Activity`

```json
POST /api/activities
Authorization: Bearer {{token}}
{
  "title": "Partido de fútbol",
  "scheduledAt": "2026-09-15T10:00:00Z",
  "minParticipants": 5,
  "maxParticipants": 10,
  ...
}
```

✅ Guarda automáticamente el `activityExternalId`.

### Paso 3: Registrar Segundo Usuario
**Colección**: `01-Auth`  
**Request**: `Signup` (cambiar el email)

```json
POST /api/auth/signup
{
  "email": "part1@example.com",
  "password": "password456"
}
```

✅ El nuevo token sobrescribe el anterior.

### Paso 4: Ver Preview de Join (público)
**Colección**: `04-Participants`  
**Request**: `Get Join Preview (Public)`

```
GET /api/activities/{{activityExternalId}}/join
```

✅ No requiere autenticación.

### Paso 5: Unirse a la Actividad
**Colección**: `04-Participants`  
**Request**: `Join Activity`

```
POST /api/activities/{{activityExternalId}}/participants
Authorization: Bearer {{token}}
```

✅ El usuario se agrega como participante.

### Paso 6: Verificar Estado de la Actividad
**Colección**: `02-Activities`  
**Request**: `Get Activity Detail`

```
GET /api/activities/{{activityExternalId}}
Authorization: Bearer {{token}}
```

✅ Verificar que `participantsCount` aumentó y que el estado puede haber cambiado a `CONFIRMADA` si se alcanzó `minParticipants`.

---

## 🌦️ Flujo 2: Monitor Climático → Votación → Reprogramación

### Prerequisitos
- Actividad CONFIRMADA con `scheduledAt` dentro de la ventana de `warningAnticipation`
- Monitor climático corriendo (job `@Scheduled` cada 10 min)

### Paso 1: Esperar a que el Monitor Abra Votación
El monitor corre automáticamente. Para simular:
- Configura una actividad con fecha cercana
- Espera el tick del monitor (10 min) o ejecuta manualmente el job

### Paso 2: Consultar Votación Abierta
**Colección**: `07-Votings`  
**Request**: `Get Open Voting by Activity`

```
GET /api/votings/open?activity={{activityExternalId}}
Authorization: Bearer {{token}}
```

✅ Guarda automáticamente el `votingExternalId` y `optionExternalId`.

### Paso 3: Ver Detalle de la Votación
**Colección**: `07-Votings`  
**Request**: `Get Voting Detail`

```
GET /api/votings/{{votingExternalId}}
Authorization: Bearer {{token}}
```

### Paso 4: El Organizador Agrega Alternativa Manual
**Colección**: `07-Votings`  
**Request**: `Add Manual Rescheduling Option (Organizer)`

```json
POST /api/activities/{{activityExternalId}}/rescheduling-options
Authorization: Bearer {{token}} (del organizador)
{
  "proposedAt": "2026-09-16T15:00:00Z"
}
```

### Paso 5: Cada Participante Vota
**Colección**: `07-Votings`  
**Request**: `Cast Vote`

Repetir con diferentes usuarios:
```json
POST /api/votings/{{votingExternalId}}/votes
Authorization: Bearer {{token}}
{
  "optionExternalId": "{{optionExternalId}}"
}
```

### Paso 6: Cambiar Voto (Opcional)
**Colección**: `07-Votings`  
**Request**: `Change Vote`

El mismo usuario puede cambiar su voto:
```json
POST /api/votings/{{votingExternalId}}/votes
Authorization: Bearer {{token}}
{
  "optionExternalId": "otro-uuid"
}
```

### Paso 7: Esperar Cierre de Votación
El job `VotingCloserJob` cierra automáticamente cuando se alcanza `closesAt`.

### Paso 8: Ver Resultados
**Colección**: `07-Votings`  
**Request**: `Get Voting Results`

```
GET /api/votings/{{votingExternalId}}/results
Authorization: Bearer {{token}}
```

✅ Verifica el `winnerOptionExternalId` y el nuevo estado de la actividad.

### Paso 9: Verificar Actividad Reprogramada
**Colección**: `02-Activities`  
**Request**: `Get Activity Detail`

```
GET /api/activities/{{activityExternalId}}
Authorization: Bearer {{token}}
```

✅ El `scheduledAt` debe estar actualizado si hubo reprogramación, o el estado puede ser `CANCELADA` si no hubo quórum o hubo empate.

---

## 📬 Flujo 3: Notificaciones End-to-End

### Paso 1: Participar en una Actividad
Seguir **Flujo 1** hasta el Paso 5.

### Paso 2: Esperar Evento que Genere Notificación
Eventos que generan notificaciones:
- Monitor abre votación → `UNFAVORABLE_WEATHER`, `VOTING_OPENED`
- Votación se cierra → `RESCHEDULED`, `MAINTAINED`, `CANCELLED`
- Actividad próxima a empezar → `STARTING_SOON`

### Paso 3: Consultar Notificaciones No Leídas
**Colección**: `08-Notifications`  
**Request**: `Get My Notifications - Unread (Default)`

```
GET /api/users/me/notifications
Authorization: Bearer {{token}}
```

✅ Guarda automáticamente el `notificationExternalId`.

### Paso 4: Marcar una Notificación como Leída
**Colección**: `08-Notifications`  
**Request**: `Mark Notification as Read`

```
PATCH /api/users/me/notifications/{{notificationExternalId}}/read
Authorization: Bearer {{token}}
```

### Paso 5: Marcar Múltiples como Leídas
**Colección**: `08-Notifications`  
**Request**: `Mark Multiple Notifications as Read`

```json
POST /api/users/me/notifications/read
Authorization: Bearer {{token}}
{
  "externalIds": ["uuid1", "uuid2", "uuid3"]
}
```

### Paso 6: Ver Notificaciones Leídas
**Colección**: `08-Notifications`  
**Request**: `Get My Notifications - Read`

```
GET /api/users/me/notifications?read=true
Authorization: Bearer {{token}}
```

---

## 👤 Flujo 4: Mis Actividades - Organizador y Participante

### Paso 1: Registrar Usuario
**Colección**: `01-Auth`  
**Request**: `Register User`

### Paso 2: Crear Varias Actividades (Como Organizador)
**Colección**: `02-Activities`  
**Request**: `Create Activity`

Crear 2-3 actividades diferentes.

### Paso 3: Unirse a Actividades de Otros
Usar otro usuario y el **Flujo 1** para unirse a actividades creadas por otros.

### Paso 4: Ver Todas Mis Actividades
**Colección**: `06-My-Activities`  
**Request**: `Get My Activities - All`

```
GET /api/users/me/activities
Authorization: Bearer {{token}}
```

✅ Incluye tanto las que organizo como las que participo.

### Paso 5: Filtrar Solo las que Organizo
**Colección**: `06-My-Activities`  
**Request**: `Get My Activities - Filter Organizer`

```
GET /api/users/me/activities?filter=organizer
Authorization: Bearer {{token}}
```

### Paso 6: Filtrar Solo las que Participo
**Colección**: `06-My-Activities`  
**Request**: `Get My Activities - Filter Participant`

```
GET /api/users/me/activities?filter=participant
Authorization: Bearer {{token}}
```

---

## 👨‍💼 Flujo 5: Admin - Estadísticas

### Paso 1: Crear Datos de Prueba
Ejecutar varios de los flujos anteriores para generar:
- Usuarios
- Actividades en diferentes estados
- Votaciones
- Notificaciones
- Consultas climáticas

### Paso 2: Promover Usuario a Admin (Manual)

**En MongoDB:**
```javascript
db.users.updateOne(
  { email: "admin@example.com" },
  { $set: { role: "ADMIN" } }
)
```

**En Memoria (E1):**
Modificar directamente el código o el repositorio en memoria.

### Paso 3: Login con Usuario Admin
**Colección**: `01-Auth`  
**Request**: `Login`

```json
POST /api/auth/login
{
  "email": "admin@example.com",
  "password": "admin123"
}
```

✅ Guarda el token en `{{adminToken}}` manualmente o en las variables de entorno.

### Paso 4: Obtener Estadísticas
**Colección**: `09-Admin`  
**Request**: `Get Statistics (Admin)`

```
GET /api/admin/statistics
Authorization: Bearer {{adminToken}}
```

✅ Verifica los conteos:
- `activitiesTotal`
- `activitiesActiveToday`
- `usersTotal`
- `rescheduledLast7d`
- `byStatus` (PROPUESTA, CONFIRMADA, etc.)
- `weatherObservationsTotal`
- `weatherObservationsCached` (total − suma de proveedores)
- `weatherByProvider` (`OPEN_METEO`, `OPENWEATHERMAP`, `VISUALCROSSING`)
- `notificationsTotal`

### Paso 5: Probar con Usuario No Admin (403)
**Colección**: `09-Admin`  
**Request**: `Get Statistics - Non Admin (403)`

```
GET /api/admin/statistics
Authorization: Bearer {{nonAdminToken}}
```

✅ Debe devolver 403 Forbidden.

---

## 🔍 Flujo 6: Búsqueda Avanzada

### Paso 1: Crear Actividades Variadas
Crear actividades con:
- Diferentes tipos (`DEPORTES`, `OUTDOOR`, `CULTURAL`, etc.)
- Diferentes ubicaciones
- Diferentes fechas

### Paso 2: Buscar Sin Filtros
**Colección**: `03-Search`  
**Request**: `Search Activities - All`

```
GET /api/activities
Authorization: Bearer {{token}}
```

✅ Devuelve todas las actividades activas (no CANCELADA ni FINALIZADA).

### Paso 3: Filtrar por Tipo
**Colección**: `03-Search`  
**Request**: `Search Activities - By Type`

```
GET /api/activities?type=DEPORTES
Authorization: Bearer {{token}}
```

### Paso 4: Filtrar por Ubicación
**Colección**: `03-Search`  
**Request**: `Search Activities - By Location`

```
GET /api/activities?location=Palermo
Authorization: Bearer {{token}}
```

✅ Búsqueda parcial, case-insensitive.

### Paso 5: Filtrar por Fecha
**Colección**: `03-Search`  
**Request**: `Search Activities - By Date`

```
GET /api/activities?date=2026-09-15
Authorization: Bearer {{token}}
```

### Paso 6: Combinar Filtros
**Colección**: `03-Search`  
**Request**: `Search Activities - Combined Filters`

```
GET /api/activities?type=DEPORTES&location=Palermo&date=2026-09-15
Authorization: Bearer {{token}}
```

### Paso 7: Paginación
**Colección**: `03-Search`  
**Request**: `Search Activities - With Pagination`

```
GET /api/activities?page=0&size=10
Authorization: Bearer {{token}}
```

---

## 🧪 Flujo 7: Testing de Validaciones y Errores

### Autenticación (401/403)
1. `Register User - Short Password (400)` → Password ≤ 2 caracteres
2. `Register User - Duplicate Username (409)` → Username ya existe
3. `Login - Invalid Credentials (401)` → Credenciales incorrectas
4. Cualquier endpoint protegido sin JWT → 401

### Actividades (400/404/409)
1. `Create Activity - Invalid Cupo (400)` → maxParticipants < minParticipants
2. `Create Activity - Missing Coords (400)` → Sin latitude/longitude
3. `Cancel Activity - After Deadline (409)` → Cancelar después del plazo
4. `Get Activity Detail` con UUID inexistente → 404

### Participantes (404/409)
1. `Join Activity - Duplicate (409)` → Usuario ya inscripto
2. `Join Activity - Full Capacity (409)` → Cupo lleno
3. `Join Activity - After Deadline (409)` → Después de joinClosesHoursBefore
4. `Join Activity - Schedule Conflict (409)` → Horario (`scheduledAt`) coincidente con otra actividad activa inscripta
5. `Leave Activity - Not Participant (404)` → Usuario no inscripto
6. `Leave Activity - After Deadline (409)` → Después de leaveClosesHoursBefore

### Votaciones (403/404/409)
1. `Add Manual Option - Not Organizer (403)` → Solo organizador puede agregar opciones
2. `Cast Vote - Not Participant (403)` → Solo participantes pueden votar
3. `Cast Vote - Voting Closed (409)` → Votación ya cerrada
4. `Get Open Voting - Not Found (404)` → Sin votación abierta

### Notificaciones (400/404)
1. `Mark Multiple - Empty List (400)` → Lista vacía de IDs
2. Marcar notificación de otro usuario → 404

### Admin (403)
1. `Get Statistics - Non Admin (403)` → Usuario sin privilegios admin

---

## 📊 Tips para Testing Efectivo

### 1. Usar el Entorno
Importa `PlanCast-Local.postman_environment.json` y configura:
```json
{
  "baseUrl": "http://localhost:8080",
  "token": "auto-populated",
  "adminToken": "manual",
  "nonAdminToken": "manual"
}
```

### 2. Aprovechar los Scripts de Test
Los scripts automáticos guardan IDs y tokens. Ejecuta los requests en orden y las variables se poblarán solas.

### 3. Usar Collection Runner
Para ejecutar flujos completos:
1. Click derecho en la colección → **Run collection**
2. Selecciona los requests en orden
3. Configura delays entre requests si es necesario

### 4. Datos de Prueba Realistas
- Fechas futuras para `scheduledAt`
- Coordenadas reales para lat/lng (ej: Buenos Aires: -34.6037, -58.3816)
- Teléfonos en formato E.164 (`+5491123456789`)
- Emails válidos

### 5. Probar Casos Límite
- Actividad con `minParticipants = 1` → debe crear en estado CONFIRMADA
- Votación con empate y quórum → debe cancelar la actividad
- Join exactamente en el límite de `joinClosesHoursBefore`

---

## 🐛 Debugging

### Ver Logs del Backend
```bash
# En la terminal donde corriste ./mvnw spring-boot:run
# Logs de Spring Boot mostrarán las peticiones HTTP
```

### Console de Postman
- `View` → `Show Postman Console` (Alt+Ctrl+C)
- Muestra todos los requests/responses y los resultados de los scripts

### Validar JSON
Si un request falla con 400, verifica:
- Formato de fechas ISO 8601: `2026-09-15T10:00:00Z`
- Nombres de campos en camelCase
- Tipos correctos (strings con comillas, números sin comillas)

---

**Tip Final**: Guarda tu progreso exportando las colecciones con las variables pobladas. Esto te permite retomar testing donde lo dejaste sin tener que recrear todo.
