# Feature: Gestión de administradores

- **ID:** F-019
- **Entrega:** 3
- **Estado:** Ready
- **Casos de uso:** `ListarUsuariosAdmin`, `AsignarRolUsuario` (extensión de administración; sin HU de consigna)
- **ADR relacionados:** ADR-038, ADR-039, ADR-040, ADR-041

## Descripción

Pantalla y API restringidas a usuarios con **`role: ADMIN`** en base de datos para listar usuarios y asignar o quitar el rol de administrador. El alta sigue creando solo `USER` (F-002 / ADR-039); esta feature es el único camino de producto para cambiar `User.role` después del primer admin de bootstrap.

El guard de `/api/admin/**` ya existe (F-002). El backend resuelve el rol desde el repositorio en cada request (ADR-041): un cambio de rol tiene efecto inmediato en la API, aunque el claim `role` del JWT del afectado quede rancio hasta un nuevo login.

## Alcance

### Incluye
- `GET /api/admin/users` — JWT + authority `ROLE_ADMIN`; listado paginado con búsqueda y filtro de rol
- `PATCH /api/admin/users/{id}/role` — JWT + authority `ROLE_ADMIN`; body `{ "role": "ADMIN" | "USER" }`
- Servicio de aplicación + DTOs camelCase; no se expone `passwordHash`, `phone` ni identificadores internos ajenos a `User.id`
- En MongoDB y en memoria: mismos filtros y misma forma de respuesta
- Pantalla React **`/admin/users`** — subnav del panel admin (Estadísticas | Usuarios)
- Wireframe de referencia: `docs/frontend/design/admin-users.html` (FED-028)

### No incluye
- Alta de usuarios desde el panel (el registro sigue siendo `POST /api/auth/signup`)
- Update de perfil, email, username, teléfono o contraseña
- Promoción en el formulario de registro
- Eliminar usuarios
- El **primer** `ADMIN` de un entorno vacío: bootstrap al arranque (F-002), no esta API

## Criterios de aceptación

- [ ] `GET /api/admin/users` y `PATCH /api/admin/users/{id}/role` sin JWT → 401 `AUTHENTICATION_REQUIRED`
- [ ] JWT de usuario con `role: USER` en BD → 403 `ADMIN_REQUIRED`
- [ ] JWT con claim `role: ADMIN` pero el usuario en BD tiene `role: USER` → 403 `ADMIN_REQUIRED` (ADR-041)
- [ ] Admin autenticado → `GET /api/admin/users` 200 con `{ items, page, size, total }`; cada ítem es `{ id, username, email, role }`; nunca `password` ni `passwordHash`
- [ ] `q` filtra por substring case-insensitive de `email` o `username`; sin matches → 200 `{ "items": [], "total": 0 }` (no 404)
- [ ] `role=USER` o `role=ADMIN` filtra por ese valor; otro valor → 400 `INVALID_QUERY_PARAMETER`
- [ ] `PATCH` con `{ "role": "ADMIN" }` sobre un `USER` existente → 200 y el documento queda `ADMIN`
- [ ] `PATCH` con `{ "role": "USER" }` sobre otro `ADMIN` → 200 y el documento queda `USER`
- [ ] `PATCH` al mismo `role` que ya tiene el usuario → 200 idempotente (sin error)
- [ ] `PATCH` sobre el `id` del admin autenticado con un `role` distinto al actual → 409 `CANNOT_CHANGE_OWN_ROLE`
- [ ] `PATCH` con `id` inexistente → 404 `USER_NOT_FOUND`
- [ ] `PATCH` con `role` fuera de `USER` \| `ADMIN` → 400 `VALIDATION_ERROR`
- [ ] Tras un `PATCH` a `USER`, ese usuario recibe 403 en `/api/admin/**` aunque su JWT aún lleve claim `ADMIN`
- [ ] OpenAPI documenta ambos endpoints, schemas y 401/403/404/409
- [ ] Ruta `/admin/users` lista usuarios y permite asignar/quitar administrador; no admin no ve el enlace Admin y recibe 403 si entra por URL
- [ ] La fila del usuario autenticado no ofrece acción de cambio de rol (copy “Sos vos”)
- [ ] Copy visible usa “Administrador” / “Usuario”; no muestra `role`, `ADMIN` crudo ni rutas HTTP (FED-018)

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/admin/users`, `PATCH /api/admin/users/{id}/role` |
| Auth | JWT obligatorio; `SecurityConfig`: `/api/admin/**` → `hasRole("ADMIN")` (authority desde `User.role` en BD, ADR-038, ADR-041) |
| Capa | application (`ListAdminUsersQuery` / `AssignUserRoleCommand`), api (`AdminController` o `AdminUsersController` + DTOs), domain (`User.role`) |
| Puertos | `UserRepository` — listado paginado con `q`/`role` + `findById` + `save` |
| Scheduler | no |
| Colección(es) | `users` — solo campo `role` (y lectura de `id`, `username`, `email`) |

**Estado actual (E2):** no hay listado de usuarios ni mutación de `role` por API. El primer admin de un entorno se sigue creando fuera de esta feature.

## Contratos API

### `GET /api/admin/users`

| | |
|--|--|
| **JWT** | sí — usuario con **`role: ADMIN`** resuelto desde repositorio |
| **Request** | query opcional: `q` (string; substring de `email` o `username`), `role` (`USER` \| `ADMIN`), `page` (default 0), `size` (default 20) |
| **Response 200** | ver ejemplo abajo |
| **Errores** | 401 `AUTHENTICATION_REQUIRED`; 403 `ADMIN_REQUIRED`; 400 `INVALID_QUERY_PARAMETER` |

**Response 200 (ejemplo):**

```json
{
  "items": [
    {
      "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
      "username": "admin",
      "email": "admin@example.com",
      "role": "ADMIN"
    },
    {
      "id": "7c9e6679-7425-40de-944b-e07fc1f90ae7",
      "username": "maria_outdoor",
      "email": "maria@example.com",
      "role": "USER"
    }
  ],
  "page": 0,
  "size": 20,
  "total": 2
}
```

| Campo | Tipo | Definición |
|-------|------|------------|
| `items` | array | Usuarios de la página; orden `username` ascendente |
| `items[].id` | string (UUID) | `User.id` (ADR-037) |
| `items[].username` | string | Nombre visible |
| `items[].email` | string | Email normalizado |
| `items[].role` | string | `USER` \| `ADMIN` |
| `page` | number | Página pedida (0-based) |
| `size` | number | Tamaño de página |
| `total` | number | Total que matchea los filtros (no el total global si hay `q`/`role`) |

### `PATCH /api/admin/users/{id}/role`

| | |
|--|--|
| **JWT** | sí — usuario con **`role: ADMIN`** resuelto desde repositorio |
| **Request** | path `id` = `User.id` (UUID); body `{ "role": "ADMIN" }` o `{ "role": "USER" }` |
| **Response 200** | `{ "id", "username", "email", "role" }` del usuario actualizado |
| **Errores** | 401 `AUTHENTICATION_REQUIRED`; 403 `ADMIN_REQUIRED`; 400 `VALIDATION_ERROR`; 404 `USER_NOT_FOUND`; 409 `CANNOT_CHANGE_OWN_ROLE` |

No se reemite JWT. El afectado conserva su token; la autorización efectiva sale de la BD (ADR-041).

## Casos de uso (Given / When / Then)

### ListarUsuariosAdmin_sinJwt — error

**Given** sin header `Authorization`  
**When** `GET /api/admin/users`  
**Then** 401 `AUTHENTICATION_REQUIRED`

### ListarUsuariosAdmin_noAdmin — error

**Given** JWT válido de un usuario con `role: USER` en BD  
**When** `GET /api/admin/users`  
**Then** 403 `ADMIN_REQUIRED`; body `{ "code": "ADMIN_REQUIRED", "message": "Se requiere acceso de administrador." }`

### ListarUsuariosAdmin_admin — happy

**Given** JWT válido de un usuario con `role: ADMIN` en BD; existen usuarios `USER` y `ADMIN`  
**When** `GET /api/admin/users`  
**Then** 200; `items` paginado; cada ítem tiene `id`, `username`, `email`, `role`; ningún ítem incluye `password` ni `passwordHash`

### ListarUsuariosAdmin_filtroQ — happy

**Given** admin autenticado; existe un usuario con email `maria@example.com`  
**When** `GET /api/admin/users?q=maria`  
**Then** 200; `items` contiene ese usuario; `total` es la cantidad que matchea `q`

### ListarUsuariosAdmin_sinResultados — happy

**Given** admin autenticado  
**When** `GET /api/admin/users?q=zzz-inexistente`  
**Then** 200 `{ "items": [], "page": 0, "size": 20, "total": 0 }`

### ListarUsuariosAdmin_roleInvalido — error

**Given** admin autenticado  
**When** `GET /api/admin/users?role=SUPER`  
**Then** 400 `INVALID_QUERY_PARAMETER`

### AsignarRolUsuario_promover — happy

**Given** admin autenticado; existe usuario `id=U2` con `role: USER`  
**When** `PATCH /api/admin/users/U2/role` body `{ "role": "ADMIN" }`  
**Then** 200; body `role: "ADMIN"`; el documento en `users` queda `ADMIN`

### AsignarRolUsuario_quitar — happy

**Given** admin autenticado (`id=A1`); existe otro usuario `id=A2` con `role: ADMIN`  
**When** `PATCH /api/admin/users/A2/role` body `{ "role": "USER" }`  
**Then** 200; body `role: "USER"`; requests posteriores de `A2` a `/api/admin/**` → 403 `ADMIN_REQUIRED`

### AsignarRolUsuario_idempotente — happy

**Given** admin autenticado; usuario `id=U2` ya tiene `role: ADMIN`  
**When** `PATCH /api/admin/users/U2/role` body `{ "role": "ADMIN" }`  
**Then** 200; `role` sigue `ADMIN`

### AsignarRolUsuario_propio — error

**Given** admin autenticado con `id=A1` y `role: ADMIN`  
**When** `PATCH /api/admin/users/A1/role` body `{ "role": "USER" }`  
**Then** 409 `CANNOT_CHANGE_OWN_ROLE`; el documento de `A1` no cambia

### AsignarRolUsuario_inexistente — error

**Given** admin autenticado  
**When** `PATCH /api/admin/users/{uuid-inexistente}/role` body `{ "role": "ADMIN" }`  
**Then** 404 `USER_NOT_FOUND`

### AsignarRolUsuario_roleInvalido — error

**Given** admin autenticado; existe `id=U2`  
**When** `PATCH /api/admin/users/U2/role` body `{ "role": "SUPER" }`  
**Then** 400 `VALIDATION_ERROR`

### AsignarRolUsuario_tokenAdminForged — error

**Given** JWT con claim `role: ADMIN` pero el usuario en BD tiene `role: USER`  
**When** `PATCH /api/admin/users/{id}/role`  
**Then** 403 `ADMIN_REQUIRED`

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/admin/users` — ruta protegida; subnav compartido con `/admin` (F-017) |
| Componentes | `AdminUsersPage`; `AdminSubnav` (Estadísticas \| Usuarios); filas con badge de permiso y acción |
| API consumida | `GET /api/admin/users`, `PATCH /api/admin/users/{id}/role` — header `Authorization: Bearer` |
| Wireframe | `admin-users.html` (FED-028) |

**Comportamiento UI:**

- Título “Usuarios”; aviso de panel restringido.
- Búsqueda por nombre o email, pills Todos / Administradores / Usuarios y paginación (Anterior / Siguiente; se oculta si entra en una sola página).
- Acción “Hacer administrador” o “Quitar administrador” según el permiso actual.
- La fila del usuario autenticado no tiene acción; texto “Sos vos”.
- Tras promover a otra persona: toast/mensaje de éxito; esa persona ve el enlace Admin recién cuando vuelva a iniciar sesión (el claim `role` del JWT no se actualiza).
- Si 403: mismo copy que F-017 (“No tenés permisos para ver esta sección”).
- Estados loading, error y listado vacío (FED-018).

## Modelo de datos (desnormalizado)

| Colección | Uso |
|-----------|-----|
| `users` | Lectura de `id`, `username`, `email`, `role`; escritura **solo** de `role` |

No hay campo `admin` booleano (ADR-038). No se tocan otras colecciones.

## Dependencias

- **Features:** F-002 (guard admin + `User.role`), F-009 (shell React + navbar), F-011 (MongoDB / repos), F-017 (panel `/admin` y subnav)
- **Pendientes arquitectura:** ADR-038, `data_model.md` y `arquitecture.md` todavía dicen que el rol `ADMIN` se asigna solo en base. El primer admin pasa a bootstrap F-002; esta feature es el camino de producto para los siguientes. Actualizar esos textos vía `architecture-designer`.

## Notas técnicas

- Tests: guard 401/403 (mismo patrón que F-017) + GWT de listado, filtros, promoción, quitar, idempotencia y `CANNOT_CHANGE_OWN_ROLE`.
- `UserRepository` hoy no lista ni filtra: agregar métodos de lectura paginada en el puerto; la query Mongo (`$regex` case-insensitive o equivalente) vive en infra (ADR-028).
- Impedir cambiar el rol propio evita quedarse sin ningún admin por la API. Quitar a *otro* admin está permitido.
- El front usa el `role` del JWT solo para mostrar el enlace Admin (ADR-040). Un usuario recién promovido debe volver a loguearse para ver el nav; la API ya lo autoriza.
- Datos demo: el primer admin lo crea el bootstrap de F-002 (`admin@plancast.demo`); el seed hace login, no mongosh.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — (extensión admin) | `admin-users.html` → `/admin/users` (`AdminUsersPage`) |
