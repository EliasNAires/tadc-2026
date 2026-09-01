# Scripts — backend PlanCast

## `seed-demo-data` — usuarios y actividades de prueba

Crea **4 usuarios** y **8 actividades** (2 por usuario) en distintos barrios de CABA.

| Usuario | Email | Rol | Actividades |
|---------|-------|-----|-------------|
| `admin` | `admin@plancast.demo` | ADMIN *(vía MongoDB)* | Yoga techado (La Boca), Caminata mixta (Puerto Madero) |
| `user1` | `user1@plancast.demo` | USER | Running (Palermo), Picnic (Parque Centenario) |
| `user2` | `user2@plancast.demo` | USER | Meetup tech (Microcentro), Fotografía (Recoleta) |
| `user3` | `user3@plancast.demo` | USER | Feria (San Telmo), Bicicleta (Belgrano) |

**Contraseña por defecto:** `password123` (misma para los cuatro).

Los usernames se derivan del email (`admin`, `user1`, …) según ADR-039.

### Requisitos

1. API levantada en `http://localhost:8080` (o pasar otra URL).
2. Para **rol administrador**: MongoDB accesible y `mongosh` instalado. Con persistencia **en memoria** los usuarios y actividades se crean, pero `admin` queda como USER (sin panel Admin).

### Uso (Windows / PowerShell)

```powershell
# Desde la raíz del repo tadc-2026
cd spring-boot-app
.\mvnw.cmd spring-boot:run

# En otra terminal
cd ..
.\scripts\seed-demo-data.ps1
```

Con Docker Compose (Mongo + API):

```powershell
cd spring-boot-app
docker compose up --build -d
cd ..
.\scripts\seed-demo-data.ps1
```

### Uso (Linux / macOS)

```bash
chmod +x scripts/seed-demo-data.sh
./scripts/seed-demo-data.sh
```

Variables opcionales: `BASE_URL`, `PASSWORD`, `MONGO_URI`, `SKIP_MONGO=1`.

### Parámetros PowerShell

| Parámetro | Default | Descripción |
|-----------|---------|-------------|
| `-BaseUrl` | `http://localhost:8080` | URL de la API |
| `-Password` | `password123` | Contraseña de los usuarios demo |
| `-MongoUri` | `mongodb://localhost:27017/plancast` | URI para promover admin |
| `-SkipMongo` | — | No intenta asignar rol ADMIN |

### Notas

- Si el email ya existe, el script hace **login** en lugar de signup.
- **Re-ejecutar** el script vuelve a crear actividades (no es idempotente en actividades).
- Tipos de actividad usados: `AIRE_LIBRE`, `TECHADA`, `MIXTA`.
