# Feature: Auth — login, registro y JWT

- **ID:** F-002
- **Entrega:** 1
- **Estado:** Ready
- **Casos de uso:** *(identidad — ADR-014, ADR-015, ADR-016, ADR-022)*
- **ADR relacionados:** ADR-009, ADR-012, ADR-014, ADR-015, ADR-016, ADR-021, ADR-022, ADR-023

## Descripción

Implementar `POST /api/auth/register` y `POST /api/auth/login` (públicos). Registro crea `User` con `admin: false` y `passwordHash`. Login identifica por `username` y verifica `password` contra el hash. Emite JWT con claim booleano `admin` leído de base. Filtro Spring Security valida `Authorization: Bearer` en el resto de endpoints.

## Alcance

### Incluye
- DTO register: `username`, `password`, `phone`, `email` → `admin: false` siempre; persistir `passwordHash`
- DTO login: `username`, `password`
- Validación de contraseña: longitud **> 2** (mínimo 3 caracteres); sin otras reglas de complejidad
- Hash de contraseña (p. ej. BCrypt vía Spring Security); nunca persistir ni devolver la contraseña en claro
- JWT con claims: `sub`, `username`, `phone`, `email`, `admin`, `iat` (sin `exp`, sin `password` / `passwordHash`). **El token no expira** (ADR-022)
- Filtro que extrae claims al contexto de seguridad; valida firma, no tiempo
- Guard admin: endpoints `/api/admin/**` exigen `admin == true`
- Respuestas 401/403/409/400 coherentes

### No incluye
- OAuth / proveedores externos
- Cambio de contraseña
- Recuperación de contraseña (“forgot password”)
- Update de usuario / perfil (`PUT`/`PATCH` user)
- API/UI para promover admin (solo BD)
- Refresh token
- Pantallas React (E2 — F-010)

## Criterios de aceptación

- [ ] `POST /api/auth/register` crea usuario con `admin: false`, `passwordHash` y devuelve JWT
- [ ] Registro con `username` o `phone` o `email` duplicado → 409
- [ ] Registro con `password` de longitud ≤ 2 → 400
- [ ] `POST /api/auth/login` con `username` + `password` correctos → JWT con `admin` de BD
- [ ] Login con credenciales inválidas → 401
- [ ] Usuario con `admin: true` en BD recibe `"admin": true` en JWT al login
- [ ] Request a endpoint protegido sin header → 401
- [ ] `GET /api/admin/statistics` con `admin: false` → 403
- [ ] JWT emitido **sin** claim `exp`; request con token antiguo de firma válida → 200 (no 401 por tiempo)
- [ ] Respuestas de API no incluyen `password` ni `passwordHash`

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `POST /api/auth/register`, `POST /api/auth/login` *(públicos)* |
| Auth | Spring Security + PasswordEncoder + filtro JWT |
| Capa | api, application (RegisterUser, LoginUser), domain (User), infra (JwtProvider, UserRepository) |
| Puertos | `UserRepository`, `TokenProvider`, `PasswordHasher` |
| Scheduler | no |
| Colección(es) | `users` — insert (register), findByUsername (login) |

## Contratos API

Header de éxito común: `Content-Type: application/json`. Cuerpos **nunca** incluyen `password` ni `passwordHash`.

### `POST /api/auth/register`

| | |
|--|--|
| **JWT** | no (público) |
| **Request** | body `{ "username", "password", "phone", "email" }` — `password` longitud &gt; 2; `phone` E.164 |
| **Response 201** | `{ "token", "tokenType": "Bearer", "user": { "externalId", "username", "phone", "email", "admin": false } }` |
| **Errores** | 400 validación; 409 `username`/`phone`/`email` duplicado |

### `POST /api/auth/login`

| | |
|--|--|
| **JWT** | no (público) |
| **Request** | body `{ "username", "password" }` |
| **Response 200** | mismo shape que register; `user.admin` según BD |
| **Errores** | 401 credenciales inválidas; 400 body incompleto |

Claims del JWT: `sub` (= `user.externalId`), `username`, `phone`, `email`, `admin`, `iat`. **Sin `exp`** (ADR-022).

## Casos de uso (Given / When / Then)

### RegisterUser — happy

**Given** no existe usuario con ese `username`, `phone` ni `email`
**When** `POST /api/auth/register` con `password` de longitud &gt; 2
**Then** 201; body `token`, `tokenType` `Bearer`, `user.admin` `false`; persistido `passwordHash` (no el password); JWT sin `exp`, con `iat` y `sub` = `user.externalId`

### RegisterUser_duplicate — error

**Given** ya existe un usuario con el mismo `username` (o `phone` o `email`)
**When** `POST /api/auth/register`
**Then** 409 `{ "code", "message" }`

### RegisterUser_shortPassword — error

**Given** body de registro válido salvo `password` de longitud ≤ 2
**When** `POST /api/auth/register`
**Then** 400

### LoginUser — happy

**Given** un usuario persistido con `passwordHash` y `admin` según BD
**When** `POST /api/auth/login` con `username` y `password` correctos
**Then** 200; mismo shape que register; claim `admin` igual al de BD; sin `exp`

### LoginUser_invalid — error

**Given** credenciales incorrectas
**When** `POST /api/auth/login`
**Then** 401; no distinguir si falló username o password

### ProtectedWithoutJwt — error

**Given** un endpoint que exige JWT
**When** request sin `Authorization`
**Then** 401

### AdminGuard_forbidden — error

**Given** JWT con `admin` `false`
**When** `GET /api/admin/statistics`
**Then** 403

### JwtDoesNotExpire — happy

**Given** un JWT de firma válida emitido hace mucho (sin `exp`)
**When** request a un endpoint protegido con ese Bearer
**Then** 200 (no 401 por tiempo)

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/login`, `/register` |
| Componentes | `LoginPage` (username + password), `RegisterPage` (username, password, phone, email) |
| API consumida | `POST /api/auth/login`, `POST /api/auth/register` |

## Modelo de datos (desnormalizado)

Documento `users`: `id`, `externalId`, `username`, `passwordHash`, `phone`, `email`, **`admin`** (boolean, default `false`), `createdAt`.

## Dependencias

- **Features:** F-001, F-003
- **Pendientes arquitectura:** —

## Notas técnicas

- `sub` = `User.externalId` (UUID).
- JWT **sin expiración** (ADR-022): no setear `exp`; decoder sin validar timestamp de caducidad.
- Promover admin: `db.users.updateOne({ username: "..." }, { $set: { admin: true } })` (ejemplo).
- Wireframes: `login.html`, `register.html` (FED-011).
- ADR-016: sin flujos de cambio/recuperación de contraseña ni update de usuario en estas entregas.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | `login.html`, `register.html` |
