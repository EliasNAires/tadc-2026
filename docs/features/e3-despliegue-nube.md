# Feature: Despliegue en nube reproducible

- **ID:** F-016
- **Entrega:** 3
- **Estado:** lista
- **Casos de uso:** *(infraestructura despliegue)*
- **ADR relacionados:** ADR-010, ADR-011

## Descripción

Desplegar stack completo (Nginx + API + MongoDB) en proveedor cloud con ejecución local equivalente vía docker-compose. Variables de entorno para secretos, URLs y perfiles.

## Alcance

### Incluye
- Imágenes Docker versionadas (API, nginx con SPA)
- `docker-compose.yml` producción-like local
- Manifest cloud (Render/Fly.io/AWS ECS/etc. — elegir en implementación)
- Health checks y restart policy
- Documentación README despliegue

### No incluye
- CI/CD complejo *(opcional)*
- Multi-región
- Kubernetes salvo requisito cátedra

## Criterios de aceptación

- [ ] `docker compose up` levanta sistema funcional end-to-end en máquina limpia
- [ ] Despliegue cloud accesible por URL pública
- [ ] JWT secret y credenciales DB solo por env vars
- [ ] SPA y API operativos tras deploy
- [ ] Rollback documentado (tag imagen anterior)

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | mismo `GET /actuator/health` (F-001) |
| Auth | — |
| Capa | infra (config cloud) |
| Puertos | — |
| Scheduler | sí (workers activos en mismo contenedor) |
| Colección(es) | — |

## Contratos API

Sin endpoints nuevos. Health: F-001. API detrás de nginx.

## Casos de uso (Given / When / Then)

### ComposeUpLocal — happy

**Given** máquina limpia con Docker
**When** `docker compose up`
**Then** SPA + API + Mongo responden; `GET /actuator/health` 200

### SecretosPorEnv — happy

**Given** JWT secret y URI Mongo solo en env
**When** se inspecciona la imagen/repo
**Then** no hay secretos commiteados

### DeployCloudUrl — happy

**Given** stack publicado
**When** se abre la URL pública
**Then** SPA y API operativos (login + health)

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | todas — build estático en nginx |
| Componentes | — |
| API consumida | `/api` vía proxy |

## Modelo de datos (desnormalizado)

Persistencia MongoDB en servicio gestionado o contenedor (ADR-017).

## Dependencias

- **Features:** F-009, F-011, features E2 completas
- **Pendientes arquitectura:** proveedor cloud concreto

## Notas técnicas

- Load test consigna: preparar script k6/JMeter contra URL desplegada.
- Mismo JAR local y cloud (ADR-011).
- Perfil cloud: `application-prod.properties` + env vars (JWT, Mongo). No YAML de Spring.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | — |
