# Feature: Auth — login, registro y JWT

- **ID:** F-002
- **Entrega:** 1
- **Estado:** lista
- **Casos de uso:** *(identidad — ADR-014, ADR-015, ADR-016)*
- **ADR relacionados:** ADR-009, ADR-012, ADR-014, ADR-015, ADR-016

## Descripción

Implementar `POST /auth/register` y `POST /auth/login` (públicos). Registro crea `User` con `admin: false` y `password_hash`. Login identifica por `username` y verifica `password` contra el hash. Emite JWT con claim booleano `admin` leído de base. Filtro Spring Security valida `Authorization: Bearer` en el resto de endpoints.

## Alcance

### Incluye
- DTO register: `username`, `password`, `phone`, `email` → `admin: false` siempre; persistir `password_hash`
- DTO login: `username`, `password`
- Validación de contraseña: longitud **> 2** (mínimo 3 caracteres); sin otras reglas de complejidad
- Hash de contraseña (p. ej. BCrypt vía Spring Security); nunca persistir ni devolver la contraseña en claro
- JWT con claims: `sub`, `username`, `phone`, `email`, `admin`, `exp`, `iat` (sin `password` / `password_hash`)
- Filtro que extrae claims al contexto de seguridad
- Guard admin: endpoints `/admin/**` exigen `admin == true`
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

- [ ] `POST /auth/register` crea usuario con `admin: false`, `password_hash` y devuelve JWT
- [ ] Registro con `username` o `phone` o `email` duplicado → 409
- [ ] Registro con `password` de longitud ≤ 2 → 400
- [ ] `POST /auth/login` con `username` + `password` correctos → JWT con `admin` de BD
- [ ] Login con credenciales inválidas → 401
- [ ] Usuario con `admin: true` en BD recibe `"admin": true` en JWT al login
- [ ] Request a endpoint protegido sin header → 401
- [ ] `GET /admin/statistics` con `admin: false` → 403
- [ ] Respuestas de API no incluyen `password` ni `password_hash`

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `POST /api/auth/register`, `POST /api/auth/login` *(públicos)* |
| Auth | Spring Security + PasswordEncoder + filtro JWT |
| Capa | api, application (RegisterUser, LoginUser), domain (User), infra (JwtProvider, UserRepository) |
| Puertos | `UserRepository`, `TokenProvider`, `PasswordHasher` |
| Scheduler | no |
| Colección(es) | `users` — insert (register), findByUsername (login) |

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/login`, `/register` |
| Componentes | `LoginPage` (username + password), `RegisterPage` (username, password, phone, email) |
| API consumida | `POST /api/auth/login`, `POST /api/auth/register` |

## Modelo de datos (desnormalizado)

Documento `users`: `id`, `external_id`, `username`, `password_hash`, `phone`, `email`, **`admin`** (boolean, default `false`), `created_at`.

## Dependencias

- **Features:** F-001, F-003
- **Pendientes arquitectura:** —

## Notas técnicas

- `sub` = `User.external_id` (UUID).
- Promover admin: `db.users.updateOne({ username: "..." }, { $set: { admin: true } })` (ejemplo).
- Wireframes: `login.html`, `register.html` (FED-011).
- ADR-016: sin flujos de cambio/recuperación de contraseña ni update de usuario en estas entregas.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | `login.html`, `register.html` |
