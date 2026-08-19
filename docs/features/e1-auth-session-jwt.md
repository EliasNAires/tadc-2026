# Feature: Auth — login, registro y JWT

- **ID:** F-002
- **Entrega:** 1
- **Estado:** lista
- **Casos de uso:** *(identidad — ADR-014, ADR-015)*
- **ADR relacionados:** ADR-009, ADR-012, ADR-014, ADR-015

## Descripción

Implementar `POST /auth/register` y `POST /auth/login` (públicos). Registro crea `User` con `admin: false`. Login identifica por `phone` y emite JWT con claim booleano `admin` leído de base. Filtro Spring Security valida `Authorization: Bearer` en el resto de endpoints.

## Alcance

### Incluye
- DTO register: `username`, `phone`, `email` → `admin: false` siempre
- DTO login: `phone`
- Normalización E.164 de `phone`
- JWT con claims: `sub`, `username`, `phone`, `email`, `admin`, `exp`, `iat`
- Filtro que extrae claims al contexto de seguridad
- Guard admin: endpoints `/admin/**` exigen `admin == true`
- Respuestas 401/403/409 coherentes

### No incluye
- Contraseña u OAuth
- API/UI para promover admin (solo BD)
- Refresh token
- Pantallas React (E2 — F-010)

## Criterios de aceptación

- [ ] `POST /auth/register` crea usuario con `admin: false` y devuelve JWT
- [ ] Intento de registro con `phone` duplicado → 409
- [ ] `POST /auth/login` con `phone` existente devuelve JWT con `admin` de BD
- [ ] Login con `phone` inexistente → 404
- [ ] Usuario con `admin: true` en BD recibe `"admin": true` en JWT al login
- [ ] Request a endpoint protegido sin header → 401
- [ ] `GET /admin/statistics` con `admin: false` → 403
- [ ] `phone` inválido → 400

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `POST /api/auth/register`, `POST /api/auth/login` *(públicos)* |
| Auth | Spring Security + filtro JWT |
| Capa | api, application (RegisterUser, LoginUser), domain (User), infra (JwtProvider, UserRepository) |
| Puertos | `UserRepository`, `TokenProvider` |
| Scheduler | no |
| Colección(es) | `users` — insert (register), findByPhone (login) |

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/login`, `/register` |
| Componentes | `LoginPage` (teléfono), `RegisterPage` (username, phone, email) |
| API consumida | `POST /api/auth/login`, `POST /api/auth/register` |

## Modelo de datos (desnormalizado)

Documento `users`: `id`, `external_id`, `username`, `phone`, `email`, **`admin`** (boolean, default `false`), `created_at`.

## Dependencias

- **Features:** F-001, F-003
- **Pendientes arquitectura:** —

## Notas técnicas

- `sub` = `User.external_id` (UUID).
- Promover admin: `db.users.updateOne({ phone: "..." }, { $set: { admin: true } })` (ejemplo).
- Wireframes: `login.html`, `register.html` (FED-002, FED-010).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | `login.html`, `register.html` |
