# Colecciones Postman - PlanCast Backend API

Este directorio contiene las colecciones de Postman organizadas por features del backend de PlanCast.

## 📦 Colecciones Disponibles

| Archivo | Feature ID | Descripción | Entrega |
|---------|-----------|-------------|---------|
| `01-Auth.postman_collection.json` | F-002 | Autenticación: registro y login con JWT | E1 |
| `02-Activities.postman_collection.json` | F-005 | Crear, consultar y cancelar actividades | E1 |
| `03-Search.postman_collection.json` | F-006 | Buscar y filtrar actividades | E1 |
| `04-Participants.postman_collection.json` | F-007 | Sumarse y bajarse de actividades (join/leave) | E1 |
| `05-Weather.postman_collection.json` | F-008 | Consultar pronóstico climático con failover | E1 |
| `06-My-Activities.postman_collection.json` | F-015 | Mis actividades (organizo/participo) | E2 |
| `07-Votings.postman_collection.json` | F-012/F-013 | Votaciones: opciones, votos y resultados | E2 |
| `08-Notifications.postman_collection.json` | F-014 | Notificaciones in-app | E2 |
| `09-Admin.postman_collection.json` | F-017 | Estadísticas administrativas | E3 |

## 🚀 Cómo Usar

### Opción 1: Importar desde Swagger UI (Recomendada)

1. Levantá el backend en modo `dev`:
   ```bash
   cd spring-boot-app
   ./mvnw spring-boot:run
   ```

2. En Postman: **Import** → **Link** → pegá:
   ```
   http://localhost:8080/man/api-docs
   ```

### Opción 2: Importar Colecciones Manualmente

1. Abrí Postman
2. Click en **Import**
3. Arrastrá los archivos `.json` o seleccioná la carpeta completa
4. Las colecciones se importarán con todas las variables y tests configurados

## ⚙️ Variables de Colección

Cada colección incluye variables predefinidas:

- **`baseUrl`**: URL base del backend (default: `http://localhost:8080`)
- **`token`**: JWT obtenido del login/register (se actualiza automáticamente)
- **`activityExternalId`**: UUID de actividad creada (se actualiza automáticamente)
- **`votingExternalId`**: UUID de votación (se actualiza automáticamente)
- **`notificationExternalId`**: UUID de notificación (se actualiza automáticamente)

### Variables Globales Sugeridas

Podés configurar variables globales en Postman para compartir entre colecciones:

- `baseUrl`: `http://localhost:8080`
- `adminToken`: JWT de un usuario con `role: ADMIN`
- `nonAdminToken`: JWT de un usuario con `role: USER`

## 📝 Orden Sugerido de Prueba

### Entrega 1 (E1)

1. **Auth** → Registrá un usuario y obtené el token
2. **Activities** → Creá actividades
3. **Search** → Buscá actividades creadas
4. **Participants** → Sumarse/bajarse de actividades
5. **Weather** → Consultá pronóstico

### Entrega 2 (E2)

6. **My Activities** → Listá tus actividades
7. **Votings** → Probá votaciones (requiere que el monitor haya abierto una votación)
8. **Notifications** → Revisá notificaciones generadas

### Entrega 3 (E3)

9. **Admin** → Estadísticas (requiere usuario admin)

## 🔐 Autenticación

La mayoría de los endpoints requieren JWT. El flujo típico es:

1. **Registrarse**: `POST /api/auth/signup`
   - Body: solo `email` y `password` (ADR-039)
   - Se genera automáticamente un token
   - El usuario tiene `role: "USER"` por defecto y un `username` derivado del email

2. **Login**: `POST /api/auth/login`
   - Body: `email` y `password` (ADR-027)
   - Obtiene un nuevo token
   - El `role` se lee de la base de datos

3. **Usar el token**: Las colecciones usan Bearer Auth automáticamente
   - Variable `{{token}}` se actualiza con los scripts de test

### Crear Usuario Admin

Para probar endpoints de admin, necesitás promover un usuario manualmente en la BD:

```javascript
// MongoDB
db.users.updateOne(
  { email: "admin@example.com" },
  { $set: { role: "ADMIN" } }
)

// Memoria (solo para E1)
// Modificar directamente el mapa en InMemoryUserRepository
```

Luego hacé login con ese usuario y guardá el token en `{{adminToken}}`.

## 🧪 Scripts de Test Incluidos

Muchos requests incluyen scripts de test que:

- **Guardan automáticamente** IDs y tokens en variables
- **Validan** códigos de respuesta esperados
- **Extraen** datos necesarios para requests subsiguientes

Ejemplo:
```javascript
// Script en "Signup"
if (pm.response.code === 201 || pm.response.code === 200) {
    const response = pm.response.json();
    pm.collectionVariables.set('token', response.token);
    pm.collectionVariables.set('userId', response.user.id);
}
```

## 📖 Casos de Éxito y Error

Cada colección incluye:

- **Casos happy path**: Flujos normales esperados (200, 201, 204)
- **Casos de error**: Validaciones (400, 401, 403, 404, 409)

Ejemplo en Auth:
- ✅ `Register User` → 201
- ❌ `Register User - Duplicate Username` → 409
- ❌ `Register User - Short Password` → 400
- ❌ `Login - Invalid Credentials` → 401

## 🔗 Recursos Adicionales

- **Documentación de features**: `docs/features/`
- **Swagger UI**: http://localhost:8080/man/swagger (solo en modo `dev`)
- **OpenAPI JSON**: http://localhost:8080/man/api-docs
- **Arquitectura**: `docs/arquitecture/arquitecture.md`
- **Contratos API**: Ver sección "Contratos API" en cada feature

## 🐛 Troubleshooting

### El backend no responde
- Verificá que esté corriendo en `http://localhost:8080`
- Revisá que el perfil sea `dev` para tener Swagger habilitado

### 401 Unauthorized
- Verificá que la variable `{{token}}` tenga un valor válido
- Los JWTs de PlanCast **no expiran** (ADR-022), pero si reiniciás el backend en modo memoria perderás los datos

### 404 Not Found en recursos
- Los `externalId` de actividades, votaciones, etc. deben existir en la BD
- Usá los scripts de test para capturar IDs automáticamente

### Variables no se actualizan
- Revisá la consola de Postman para ver si hay errores en los scripts de test
- Asegurate de que el response code sea el esperado (ej: 201 para crear)

## 📧 Contacto

Para dudas sobre la API, revisá:
1. La documentación de la feature correspondiente en `docs/features/`
2. Los contratos API detallados en cada feature
3. El catálogo de errores en `docs/arquitecture/error_catalog.md`

---

**Nota**: Estas colecciones se mantienen sincronizadas con las features implementadas. Si encontrás discrepancias, reportalas al equipo.
