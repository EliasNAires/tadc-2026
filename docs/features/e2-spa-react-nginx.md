# Feature: SPA React + Vite + shadcn + Nginx

- **ID:** F-009
- **Entrega:** 2
- **Estado:** Done
- **Casos de uso:** *(infraestructura frontend)*
- **ADR relacionados:** ADR-010

## Descripción

Bootstrap del frontend productivo: React 18+, Vite, shadcn/ui, React Router, cliente HTTP con interceptor JWT. Nginx sirve estáticos y hace reverse proxy `/api` al backend.

## Alcance

### Incluye
- Proyecto Vite + TypeScript
- shadcn/ui instalado (Button, Card, Input, Form, Badge, etc.)
- `AuthProvider` — token de F-002, header Bearer automático
- React Router con layout (header nav FED-003)
- `docker-compose` con servicios `api`, `frontend-build`, `nginx`
- Variables `VITE_API_BASE_URL`

### No incluye
- Pantallas de negocio completas (F-010, F-011)
- Telegram (F-018)

## Criterios de aceptación

- [x] `npm run dev` levanta SPA con hot reload
- [x] Build producción genera assets en `dist/`
- [x] Nginx sirve SPA y proxea `/api` al backend
- [x] Interceptor agrega `Authorization: Bearer` cuando hay token
- [x] 401 global redirige a `/login`
- [x] Estética alineada a tokens de `docs/frontend/design/styles/main.css`
- [ ] Redirigir a pagina de inicio si un usuario ya logeado entra a `/login` 

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | CORS configurado para origen del SPA |
| Auth | — |
| Capa | api (WebConfig CORS) |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Contratos API

Sin endpoints HTTP propios. CORS en backend para el origen del SPA. El cliente llama `/api` (contratos de F-002+).

## Casos de uso (Given / When / Then)

### SpaDevServer — happy

**Given** dependencias npm instaladas
**When** `npm run dev`
**Then** SPA con HMR; layout con header

### NginxProxyApi — happy

**Given** compose con nginx + API
**When** el browser pide `/api/actuator/health` vía nginx
**Then** llega al backend; SPA en `/`

### InterceptorJwt — happy

**Given** token en `AuthProvider`
**When** el `apiClient` hace un GET autenticado
**Then** header `Authorization: Bearer …`

### Interceptor401 — happy

**Given** la API responde 401
**When** el interceptor lo captura
**Then** redirige a `/login`

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | layout shell, `/login`, `/register`, fallback 404 |
| Componentes | `AppLayout`, `Header`, `AuthProvider`, `apiClient` |
| API consumida | base `/api` |

## Modelo de datos (desnormalizado)

— 

## Dependencias

- **Features:** F-002 (API auth disponible)
- **Pendientes arquitectura:** —

## Notas técnicas

- Implementación en repo `tadc-2026-frontend`: Vite + React + Tailwind (componentes shadcn-like), `nginx/nginx.common.conf` + `nginx.local.conf` / `nginx.prod.conf`, `Dockerfile`, `compose.yaml`.
- Migrar wireframes HTML a componentes; no duplicar CSS global innecesariamente — usar shadcn tokens.
- Rutas sugeridas en `design/README.md`.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | shell común de todas las pantallas |
