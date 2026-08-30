# Feature: Auth — signup, login y JWT

- **ID:** F-002
- **Entrega:** 1
- **Estado:** Done
- **Casos de uso:** *(identidad — ADR-014, ADR-022, ADR-037, ADR-038, ADR-039, ADR-040, ADR-041)*
- **ADR relacionados:** ADR-009, ADR-012, ADR-014, ADR-015, ADR-016, ADR-021, ADR-022, ADR-023, ADR-027, ADR-037, ADR-038, ADR-039, ADR-040, ADR-041, ADR-042

## Descripción

Implementar `POST /api/auth/signup` y `POST /api/auth/login` (públicos). El alta pide **solo `email` y `password`**: crea un `User` con `role: USER`, `passwordHash` y un `username` derivado del email. El login identifica por `email` y verifica la contraseña contra el hash. Ambos emiten un JWT con claims mínimos (`sub`, `role`, `iat`, sin `exp`).

En el resto de los endpoints, un filtro de Spring Security lee el `Authorization: Bearer`, valida la firma y **carga el usuario desde el repositorio** por el `sub`. Ese lookup por request es el mecanismo de revocación que compensa que el token no expire. El filtro nunca corta la cadena: solo puebla el `SecurityContext`, y la autorización la decide la `SecurityFilterChain`.

## Alcance

### Incluye
- DTO signup: `email`, `password` → `role: USER` siempre; persistir `passwordHash`; `username` derivado de la parte del email anterior a la `@`
- DTO login: `email`, `password`
- Normalización del email a `trim().toLowerCase()` en alta y en búsqueda; unicidad case-insensitive
- Validación de contraseña: longitud **> 2** (mínimo 3 caracteres); sin otras reglas de complejidad
- Hash de contraseña (BCrypt vía Spring Security); nunca persistir ni devolver la contraseña en claro
- JWT con claims: `sub` (UUID del usuario), `role`, `iat`. **Sin `exp`** (ADR-022)
- `UserPrincipal` (envoltorio de `User` como `UserDetails`) y `CustomUserDetailsService` que resuelve el `sub` contra el repositorio
- Filtro que puebla el contexto de seguridad sin cortar la cadena; `FilterRegistrationBean` deshabilitado para evitar la doble ejecución
- Guard admin: endpoints `/api/admin/**` exigen la authority `ROLE_ADMIN`
- Secreto de firma por perfil, sin default en producción y de al menos 32 caracteres
- Respuestas 401/403/409/400 coherentes con el catálogo de errores

### No incluye
- Validación de formato del email (la validación real sería un mail de confirmación, fuera de alcance)
- Unicidad del `username`
- Mitigación de enumeración de usuarios (ni por mensaje ni por timing)
- OAuth / proveedores externos
- Cambio de contraseña
- Recuperación de contraseña (“forgot password”)
- Update de usuario / perfil (`PUT`/`PATCH` user)
- API/UI para promover admin (solo BD)
- Refresh token
- Pantallas React (E2 — F-010)

## Criterios de aceptación

- [x] `POST /api/auth/signup` crea usuario con `role: USER`, `passwordHash` y devuelve JWT
- [x] El `username` se deriva del email (`ana.perez@example.com` → `ana.perez`)
- [x] Signup con email duplicado, incluso en distinto casing → 409 `USER_ALREADY_EXISTS`
- [x] Signup con `password` de longitud ≤ 2 → 400
- [x] `POST /api/auth/login` con `email` + `password` correctos → JWT con el `role` de BD
- [x] Login con email en distinto casing o con espacios → 200 (se normaliza)
- [x] Login con credenciales inválidas → 401, sin distinguir si falló el email o la contraseña
- [x] Request a endpoint protegido sin header → 401 `AUTHENTICATION_REQUIRED`
- [x] Request a endpoint protegido con token corrupto → 401 `AUTHENTICATION_REQUIRED` (no existe `INVALID_TOKEN`)
- [x] Request a ruta **pública** con header `Authorization` malformado → se procesa normalmente
- [x] Token de firma válida cuyo usuario ya no existe en el repositorio → 401
- [x] Token con claim `role: ADMIN` de un usuario que en base es `USER` → 403 (el claim no se lee)
- [x] `GET /api/admin/statistics` con `role: USER` → 403 `ADMIN_REQUIRED`
- [x] JWT emitido **sin** claim `exp`; request con token antiguo de firma válida → 200 (no 401 por tiempo)
- [x] Respuestas de API no incluyen `password` ni `passwordHash`
- [x] Con el perfil `prod` y sin `PLANCAST_JWT_SECRET`, la aplicación no arranca; con un secreto de menos de 32 caracteres, tampoco

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `POST /api/auth/signup`, `POST /api/auth/login` *(públicos)* |
| Auth | Spring Security + `PasswordEncoder` + filtro JWT + `UserDetailsService` propio |
| Capa | api, application (SignupUser, LoginUser), domain (User, Role), infra (JwtTokenProvider, UserPrincipal, CustomUserDetailsService, UserRepository) |
| Puertos | `UserRepository`, `TokenProvider`, `PasswordHasher` |
| Scheduler | no |
| Colección(es) | `users` — insert (signup), `findByEmail` (login), `findById` (cada request autenticado) |

## Contratos API

Header de éxito común: `Content-Type: application/json`. Cuerpos **nunca** incluyen `password` ni `passwordHash`.

### `POST /api/auth/signup`

| | |
|--|--|
| **JWT** | no (público) |
| **Request** | body `{ "email", "password" }` — `password` longitud &gt; 2 |
| **Response 201** | `{ "token", "tokenType": "Bearer", "user": { "id", "username", "email", "role": "USER" } }` |
| **Errores** | 400 validación; 409 `USER_ALREADY_EXISTS` (email duplicado) |

### `POST /api/auth/login`

| | |
|--|--|
| **JWT** | no (público) |
| **Request** | body `{ "email", "password" }` |
| **Response 200** | mismo shape que signup; `user.role` según BD |
| **Errores** | 401 `INVALID_CREDENTIALS`; 400 body incompleto |

Claims del JWT: `sub` (= `User.id`, UUID), `role`, `iat`. **Sin `exp`** (ADR-022). El claim `role` es para el front; el backend no lo lee (ADR-040).

## Casos de uso (Given / When / Then)

### Signup — happy

**Given** no existe usuario con ese `email`
**When** `POST /api/auth/signup` con `password` de longitud &gt; 2
**Then** 201; body `token`, `tokenType` `Bearer`, `user.role` `USER`, `user.username` derivado del email; persistido `passwordHash` (no el password); JWT sin `exp`, con `iat` y `sub` = `user.id`

### Signup_duplicateEmail — error

**Given** ya existe un usuario con ese email (aunque escrito con otro casing)
**When** `POST /api/auth/signup`
**Then** 409 `USER_ALREADY_EXISTS` con mensaje `Este email ya está registrado.`

### Signup_shortPassword — error

**Given** body de alta válido salvo `password` de longitud ≤ 2
**When** `POST /api/auth/signup`
**Then** 400 `VALIDATION_ERROR`

### Login — happy

**Given** un usuario persistido con `passwordHash` y `role` según BD
**When** `POST /api/auth/login` con `email` (en cualquier casing) y `password` correctos
**Then** 200; mismo shape que signup; `user.role` igual al de BD; token sin `exp`

### Login_invalid — error

**Given** credenciales incorrectas, o un email que no existe
**When** `POST /api/auth/login`
**Then** 401 `INVALID_CREDENTIALS`; no se distingue cuál falló

### ProtectedWithoutJwt — error

**Given** un endpoint que exige JWT
**When** request sin `Authorization`
**Then** 401 `AUTHENTICATION_REQUIRED`

### ProtectedWithMalformedJwt — error

**Given** un endpoint que exige JWT
**When** request con `Authorization: Bearer basura`
**Then** 401 `AUTHENTICATION_REQUIRED` (el filtro no corta; responde el `AuthenticationEntryPoint`)

### PublicRouteWithMalformedHeader — happy

**Given** una ruta pública (`POST /api/auth/login`)
**When** la request lleva un header `Authorization` malformado
**Then** se procesa normalmente (200), porque el filtro solo puebla el contexto

### RevokedUser — error

**Given** un JWT de firma válida cuyo usuario ya no existe en el repositorio
**When** request a un endpoint protegido
**Then** 401 (revocación por lookup, ADR-041)

### ForgedRoleClaim — error

**Given** un JWT de firma válida con claim `role: ADMIN` de un usuario que en base es `USER`
**When** `GET /api/admin/statistics`
**Then** 403 `ADMIN_REQUIRED` (el rol se resuelve desde base, no del claim)

### AdminGuard_forbidden — error

**Given** un usuario con `role: USER`
**When** `GET /api/admin/statistics`
**Then** 403 `ADMIN_REQUIRED`

### JwtDoesNotExpire — happy

**Given** un JWT de firma válida emitido hace mucho (sin `exp`)
**When** request a un endpoint protegido con ese Bearer
**Then** 200 (no 401 por tiempo)

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/login`, `/signup` |
| Componentes | `LoginPage` (email + password), `SignupPage` (email + password) |
| API consumida | `POST /api/auth/login`, `POST /api/auth/signup` |

El front puede leer el claim `role` del token para decidir si muestra el panel de administración, sin pegarle a la API.

## Modelo de datos (desnormalizado)

Documento `users`: `_id` (UUID generado en el dominio, ADR-037), `username`, `passwordHash`, `phone` (opcional), `email` (UK, normalizado), **`role`** (`USER` \| `ADMIN`, default `USER`), `createdAt`. Único índice propio: el único de `email`.

## Dependencias

- **Features:** F-001, F-003
- **Pendientes arquitectura:** —

## Notas técnicas

- `sub` = `User.id` (UUID). Es el mismo valor que se expone como `user.id` en la API y al que apuntan `organizerId` y `userId` en el resto de los agregados.
- JWT **sin expiración** (ADR-022): no setear `exp`; el filtro valida firma, no tiempo. La revocación se resuelve porque el `CustomUserDetailsService` consulta el repositorio en cada request (ADR-041).
- El `JwtAuthenticationFilter` está anotado `@Component`; Spring Boot registraría ese bean también en la cadena de servlets general, así que `SecurityConfig` declara un `FilterRegistrationBean` con `setEnabled(false)` para que no corra dos veces por request.
- Secreto de firma (ADR-042): `plancast.jwt.secret` solo en `application-dev.properties` (≥ 32 caracteres) y en `application-prod.properties` como `${PLANCAST_JWT_SECRET}` sin default. HS256 exige 256 bits: un secreto más corto hace fallar el arranque, a propósito.
- Promover admin: `db.users.updateOne({ email: "..." }, { $set: { role: "ADMIN" } })` (ejemplo).
- Wireframes: `login.html`, `register.html` (FED-011) — la pantalla de alta pide solo email y contraseña.
- ADR-016: sin flujos de cambio/recuperación de contraseña ni update de usuario en estas entregas.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | `login.html`, `register.html` |
