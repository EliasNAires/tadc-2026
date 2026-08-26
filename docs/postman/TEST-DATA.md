# Test Data - Datos de Prueba para PlanCast

Este documento contiene datos de prueba listos para usar en las colecciones de Postman.

## 👤 Usuarios de Prueba

### Usuario 1 - Organizador
```json
{
  "username": "organizador1",
  "password": "password123",
  "phone": "+5491123456789",
  "email": "org1@plancast.com"
}
```

### Usuario 2 - Participante
```json
{
  "username": "participante1",
  "password": "password456",
  "phone": "+5491198765432",
  "email": "part1@plancast.com"
}
```

### Usuario 3 - Admin
```json
{
  "username": "admin",
  "password": "admin123",
  "phone": "+5491187654321",
  "email": "admin@plancast.com"
}
```
**Nota**: Luego de registrar, promover a admin manualmente en la BD:
```javascript
db.users.updateOne({ username: "admin" }, { $set: { admin: true } })
```

### Usuario 4 - Participante 2
```json
{
  "username": "participante2",
  "password": "password789",
  "phone": "+5491176543210",
  "email": "part2@plancast.com"
}
```

---

## 🏃 Actividades de Ejemplo

### Actividad 1 - Partido de Fútbol (Deportes)
```json
{
  "title": "Partido de fútbol 11 en Palermo",
  "description": "Fútbol 11 en cancha de pasto sintético. Todos los niveles bienvenidos.",
  "activityType": "DEPORTES",
  "locationName": "Parque Tres de Febrero, Palermo",
  "latitude": -34.5747,
  "longitude": -58.4161,
  "scheduledAt": "2026-09-15T10:00:00Z",
  "minParticipants": 10,
  "maxParticipants": 22,
  "warningAnticipation": "PT24H",
  "joinClosesHoursBefore": 12,
  "leaveClosesHoursBefore": 6,
  "votingClosesHoursBefore": 6,
  "requiredQuorum": 8,
  "maxRainProbability": 40,
  "minTemperature": 10,
  "maxTemperature": 32,
  "maxWindSpeed": 30,
  "maxDaysAfter": 7,
  "allowedFrom": "08:00",
  "allowedTo": "20:00"
}
```

### Actividad 2 - Picnic en el Rosedal (Outdoor)
```json
{
  "title": "Picnic en el Rosedal",
  "description": "Almuerzo al aire libre en el Jardín Botánico. Traer tu propia comida.",
  "activityType": "OUTDOOR",
  "locationName": "Jardín Botánico Carlos Thays",
  "latitude": -34.5812,
  "longitude": -58.4196,
  "scheduledAt": "2026-09-20T12:00:00Z",
  "minParticipants": 3,
  "maxParticipants": 15,
  "warningAnticipation": "PT12H",
  "joinClosesHoursBefore": 6,
  "leaveClosesHoursBefore": 3,
  "votingClosesHoursBefore": 3,
  "requiredQuorum": 3,
  "maxRainProbability": 20,
  "minTemperature": 15,
  "maxTemperature": 30,
  "maxWindSpeed": 25,
  "maxDaysAfter": 5,
  "allowedFrom": "10:00",
  "allowedTo": "18:00"
}
```

### Actividad 3 - Recital al Aire Libre (Cultural)
```json
{
  "title": "Recital de música en vivo",
  "description": "Banda local de rock en el parque. Entrada libre.",
  "activityType": "CULTURAL",
  "locationName": "Parque Centenario",
  "latitude": -34.6079,
  "longitude": -58.4357,
  "scheduledAt": "2026-09-22T18:00:00Z",
  "minParticipants": 5,
  "maxParticipants": 50,
  "warningAnticipation": "PT24H",
  "joinClosesHoursBefore": 8,
  "leaveClosesHoursBefore": 4,
  "votingClosesHoursBefore": 4,
  "requiredQuorum": 10,
  "maxRainProbability": 30,
  "minTemperature": 12,
  "maxTemperature": 28,
  "maxWindSpeed": 35,
  "maxDaysAfter": 7,
  "allowedFrom": "16:00",
  "allowedTo": "22:00"
}
```

### Actividad 4 - Caminata Matinal (Fitness)
```json
{
  "title": "Caminata saludable por la costanera",
  "description": "5km de caminata a ritmo moderado. Ideal para comenzar el día.",
  "activityType": "FITNESS",
  "locationName": "Costanera Norte",
  "latitude": -34.5562,
  "longitude": -58.4194,
  "scheduledAt": "2026-09-18T07:00:00Z",
  "minParticipants": 2,
  "maxParticipants": 20,
  "warningAnticipation": "PT12H",
  "joinClosesHoursBefore": 2,
  "leaveClosesHoursBefore": 1,
  "votingClosesHoursBefore": 1,
  "requiredQuorum": 2,
  "maxRainProbability": 30,
  "minTemperature": 8,
  "maxTemperature": 25,
  "maxWindSpeed": 20,
  "maxDaysAfter": 3,
  "allowedFrom": "06:00",
  "allowedTo": "10:00"
}
```

### Actividad 5 - Actividad Individual (minParticipants = 1)
```json
{
  "title": "Yoga al amanecer",
  "description": "Práctica personal de yoga. Puedes unirte si quieres.",
  "activityType": "FITNESS",
  "locationName": "Bosques de Palermo",
  "latitude": -34.5723,
  "longitude": -58.4200,
  "scheduledAt": "2026-09-25T06:30:00Z",
  "minParticipants": 1,
  "maxParticipants": 5,
  "warningAnticipation": "PT6H",
  "joinClosesHoursBefore": 1,
  "leaveClosesHoursBefore": 1,
  "votingClosesHoursBefore": 1,
  "requiredQuorum": 1,
  "maxRainProbability": 10,
  "minTemperature": 10,
  "maxTemperature": 22,
  "maxWindSpeed": 15,
  "maxDaysAfter": 2,
  "allowedFrom": "06:00",
  "allowedTo": "09:00"
}
```
**Nota**: Esta actividad se creará directamente en estado `CONFIRMADA` (ADR-024).

---

## 📍 Ubicaciones de Buenos Aires

### Parques y Espacios Abiertos
```json
[
  {
    "name": "Parque Tres de Febrero, Palermo",
    "latitude": -34.5747,
    "longitude": -58.4161
  },
  {
    "name": "Jardín Botánico Carlos Thays",
    "latitude": -34.5812,
    "longitude": -58.4196
  },
  {
    "name": "Parque Centenario",
    "latitude": -34.6079,
    "longitude": -58.4357
  },
  {
    "name": "Costanera Norte",
    "latitude": -34.5562,
    "longitude": -58.4194
  },
  {
    "name": "Bosques de Palermo",
    "latitude": -34.5723,
    "longitude": -58.4200
  },
  {
    "name": "Reserva Ecológica Costanera Sur",
    "latitude": -34.6128,
    "longitude": -58.3505
  },
  {
    "name": "Parque Chacabuco",
    "latitude": -34.6383,
    "longitude": -58.4447
  },
  {
    "name": "Plaza Francia, Recoleta",
    "latitude": -34.5878,
    "longitude": -58.3930
  }
]
```

### Canchas y Complejos Deportivos
```json
[
  {
    "name": "Club de Amigos, Palermo",
    "latitude": -34.5650,
    "longitude": -58.4234
  },
  {
    "name": "Polideportivo Parque Roca",
    "latitude": -34.6593,
    "longitude": -58.3869
  }
]
```

---

## 🌦️ Reglas Climáticas - Variaciones

### Reglas Estrictas (Actividades Sensibles)
```json
{
  "maxRainProbability": 10,
  "minTemperature": 18,
  "maxTemperature": 25,
  "maxWindSpeed": 15
}
```
**Uso**: Picnics, yoga, actividades con equipamiento delicado.

### Reglas Moderadas (Uso General)
```json
{
  "maxRainProbability": 30,
  "minTemperature": 10,
  "maxTemperature": 32,
  "maxWindSpeed": 30
}
```
**Uso**: Deportes, caminatas, eventos culturales al aire libre.

### Reglas Permisivas (Actividades Resistentes)
```json
{
  "maxRainProbability": 50,
  "minTemperature": 5,
  "maxTemperature": 35,
  "maxWindSpeed": 40
}
```
**Uso**: Deportes de contacto, actividades bajo techo con espacios abiertos.

---

## 🗳️ Opciones de Votación - Ejemplos

### Opción Automática (Generada por el Monitor)
```json
{
  "externalId": "auto-generated-uuid",
  "proposedAt": "2026-09-16T10:00:00Z",
  "source": "AUTOMATIC"
}
```

### Opción Mantener Fecha Original (Siempre Presente)
```json
{
  "externalId": "keep-uuid",
  "proposedAt": "2026-09-15T10:00:00Z",
  "source": "KEEP"
}
```

### Opción Manual (Agregada por Organizador)
```json
{
  "proposedAt": "2026-09-17T15:00:00Z"
}
```
**Request**: `POST /api/activities/{externalId}/rescheduling-options`

---

## 🔔 Tipos de Notificaciones

### UNFAVORABLE_WEATHER
```json
{
  "type": "UNFAVORABLE_WEATHER",
  "title": "Clima desfavorable detectado",
  "cta": "VIEW_ACTIVITY"
}
```

### VOTING_OPENED
```json
{
  "type": "VOTING_OPENED",
  "title": "Votación abierta para reprogramar",
  "cta": "VOTE"
}
```

### RESCHEDULED
```json
{
  "type": "RESCHEDULED",
  "title": "Actividad reprogramada",
  "cta": "VIEW_ACTIVITY"
}
```

### MAINTAINED
```json
{
  "type": "MAINTAINED",
  "title": "Se mantiene la fecha original",
  "cta": "VIEW_ACTIVITY"
}
```

### CANCELLED
```json
{
  "type": "CANCELLED",
  "title": "Actividad cancelada",
  "cta": null
}
```

### STARTING_SOON
```json
{
  "type": "STARTING_SOON",
  "title": "Tu actividad comienza pronto",
  "cta": "VIEW_ACTIVITY"
}
```

---

## 📅 Fechas y Duraciones

### Formato de Fechas (ISO 8601)
```
2026-09-15T10:00:00Z
```
- `2026-09-15`: Fecha (YYYY-MM-DD)
- `T`: Separador
- `10:00:00`: Hora (HH:MM:SS)
- `Z`: UTC timezone

### Duraciones ISO 8601 (para `warningAnticipation`)
```
PT6H   = 6 horas
PT12H  = 12 horas
PT24H  = 24 horas (1 día)
PT48H  = 48 horas (2 días)
P3D    = 3 días
```

### Rangos Horarios (para `allowedFrom` / `allowedTo`)
```
"06:00" - "10:00"  = Mañana temprano
"08:00" - "20:00"  = Horario amplio diurno
"10:00" - "18:00"  = Horario laboral
"16:00" - "22:00"  = Tarde/noche
"18:00" - "23:00"  = Nocturno
```

---

## 🎭 Escenarios de Prueba Específicos

### Escenario 1: Alcanzar minParticipants
1. Crear actividad con `minParticipants: 3`, `maxParticipants: 10`
2. Estado inicial: `PROPUESTA` (organizador cuenta como 1)
3. Join de usuario 2 → sigue `PROPUESTA` (2 participantes)
4. Join de usuario 3 → cambia a `CONFIRMADA` (3 participantes, alcanza mínimo)

### Escenario 2: Cupo Lleno
1. Crear actividad con `maxParticipants: 3`
2. Organizador + 2 joins → cupo lleno
3. Intento de join del 4to usuario → **409 Conflict**

### Escenario 3: Empate en Votación con Quórum
1. Actividad con `requiredQuorum: 4`, 4 participantes
2. Votación con 3 opciones: A, B, KEEP
3. Votos: 2 para A, 2 para B, 0 para KEEP
4. Cierre: **Sin ganador**, actividad pasa a `CANCELADA` (ADR-030)

### Escenario 4: Votación Sin Quórum
1. Actividad con `requiredQuorum: 5`, 8 participantes
2. Solo 3 participantes votan
3. Cierre: Ninguna opción alcanza quórum → `CANCELADA`

### Escenario 5: Clima Unavailable (Fecha Lejana)
1. Crear actividad con `scheduledAt` mayor a 16 días en el futuro
2. `GET /api/activities/{id}/weather` → `evaluation: "UNAVAILABLE"`
3. No se realizan llamadas HTTP a proveedores externos

---

## 🔧 Variables de Entorno Sugeridas

### Development
```json
{
  "baseUrl": "http://localhost:8080",
  "persistenceMode": "memory"
}
```

### Local con MongoDB
```json
{
  "baseUrl": "http://localhost:8080",
  "persistenceMode": "mongodb",
  "mongoUri": "mongodb://localhost:27017/plancast"
}
```

### Docker Compose
```json
{
  "baseUrl": "http://localhost:8080",
  "persistenceMode": "mongodb",
  "mongoUri": "mongodb://mongo:27017/plancast"
}
```

---

## 📝 Notas Importantes

### Passwords
- Mínimo **3 caracteres** (validación: `length > 2`)
- Sin requisitos de complejidad adicionales en E1/E2

### Teléfonos
- Formato E.164: `+[código país][número]`
- Ejemplo Argentina: `+5491123456789`
- No se valida formato exacto, pero se recomienda consistencia

### ExternalIds
- UUID v4 generado automáticamente por el backend
- No enviar en requests de creación
- Usar en todos los endpoints de consulta/modificación

### JWT
- **No expira** (ADR-022): sin claim `exp`
- Incluye: `sub`, `username`, `phone`, `email`, `admin`, `iat`
- **No** incluye: `password`, `passwordHash`, `id` interno

### Estados de Actividad
- `PROPUESTA`: Creada pero no alcanza `minParticipants`
- `CONFIRMADA`: Alcanza `minParticipants` o `minParticipants == 1`
- `REPROGRAMADA`: Reprogramada tras votación exitosa
- `CANCELADA`: Cancelada manualmente, sin quórum, o empate
- `FINALIZADA`: Ya ocurrió (transitado por el sistema)

---

**Tip**: Guarda estos datos en un archivo JSON local o en variables de entorno de Postman para reutilizarlos fácilmente entre pruebas.
