# Feature: SPA React + Vite + shadcn + Nginx

- **ID:** F-009
- **Entrega:** 2
- **Estado:** lista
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

- [ ] `npm run dev` levanta SPA con hot reload
- [ ] Build producción genera assets en `dist/`
- [ ] Nginx sirve SPA y proxea `/api` al backend
- [ ] Interceptor agrega `Authorization: Bearer` cuando hay token
- [ ] 401 global redirige a `/login`
- [ ] Estética alineada a tokens de `docs/frontend/design/styles/main.css`

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | CORS configurado para origen del SPA |
| Auth | — |
| Capa | api (WebConfig CORS) |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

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

- Migrar wireframes HTML a componentes; no duplicar CSS global innecesariamente — usar shadcn tokens.
- Rutas sugeridas en `design/README.md`.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | shell común de todas las pantallas |
