# Feature: Bootstrap Spring Boot + capas + contenedor

- **ID:** F-001
- **Entrega:** 1
- **Estado:** Ready
- **Casos de uso:** *(infraestructura)*
- **ADR relacionados:** ADR-001, ADR-010, ADR-011, ADR-015, ADR-018, ADR-021, ADR-023

## Descripción

Esqueleto del servicio único Java 21 + Spring Boot con arquitectura en capas (presentación → aplicación → dominio → puertos/adaptadores), configuración base, health check y contenedor Docker reproducible localmente.

## Alcance

### Incluye
- Proyecto Maven con Java 21 (LTS) y Spring Boot 4.1.1 (ADR-018)
- Paquetes por capa: `api` (`controller`, `dto`, `mapper`), `application` (`service`, `command`, `query`), `domain` (`model`, `service`, `port`), `infrastructure` (`persistence`, integraciones) — ADR-001, ADR-029
- Configuración externa en `.properties`: `application.properties` (general), `application-dev.properties` (desarrollo local), `application-prod.properties` (producción)
- Endpoint de salud (`/actuator/health` o equivalente)
- `Dockerfile` + `docker-compose.yml` mínimo (API sola en E1)
- Spring Security configurado con rutas públicas: `/api/auth/login`, `/api/auth/register`, `/api/activities/*/join`, `/actuator/health`, y en `dev` `/man/swagger/**` + `/man/api-docs/**` (F-004)

### No incluye
- Lógica de negocio de actividades
- Emisión/validación JWT completa (F-002)
- Implementación de repositorios (F-003)
- Workers `@Scheduled` (E2)

## Criterios de aceptación

- [ ] El proyecto compila y arranca con Maven Wrapper: `.\mvnw.cmd spring-boot:run` en Windows o `./mvnw spring-boot:run` en Linux/macOS
- [ ] Estructura de paquetes refleja capas ADR-001 sin acoplar dominio a Spring Web
- [ ] Contenedor levanta la API en puerto configurable
- [ ] Health check responde 200
- [ ] `application.properties` define defaults compartidos (puerto, actuator, JWT secret vía env)
- [ ] `application-dev.properties` activa el perfil `dev` para desarrollo local (logging, overrides de puerto/CORS si aplica)
- [ ] Arranque local usa el perfil `dev` (`spring.profiles.active=dev` o equivalente)

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /actuator/health` (público) |
| Auth | Spring Security: deny-all por defecto salvo rutas explícitas públicas |
| Capa | infraestructura (config), api (controllers vacíos/stub) |
| Puertos | Interfaces vacías de repositorio en `domain` o `application` |
| Scheduler | no |
| Colección(es) | — |

## Contratos API

### `GET /actuator/health`

| | |
|--|--|
| **JWT** | no (público) |
| **Request** | sin body |
| **Response 200** | `{ "status": "UP" }` (formato Actuator) |

## Casos de uso (Given / When / Then)

### HealthUp — happy

**Given** la aplicación arrancó con perfil `dev`
**When** `GET /actuator/health` sin JWT
**Then** 200 y body con `status` `UP`

### ContextLoads — smoke

**Given** `pom.xml` con Java 21 y Spring Boot 4.1.1
**When** se ejecuta `@SpringBootTest`
**Then** el contexto carga; paquetes `api` / `application` / `domain` / `infrastructure` existen; dominio no importa Spring Web

### DenyAllUnprotected — error

**Given** Security deny-all salvo rutas públicas
**When** `GET /api/activities` sin JWT
**Then** 401

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — |
| API consumida | — |

## Modelo de datos (desnormalizado)

Sin persistencia en esta feature; preparar interfaces de puertos para `users` (incl. campo `admin`), `activities`.

## Dependencias

- **Features:** ninguna
- **Pendientes arquitectura:** —

## Notas técnicas

- Un solo artefacto JAR (ADR-011); reservar paquete `scheduler` para E2.
- Maven Wrapper es el único mecanismo oficial de build; no se usa Gradle ni el Maven global.
- Secret JWT vía variable de entorno, nunca en repo.
- JSON y persistencia: camelCase (Jackson / Spring Data Mongo default); **no** `SNAKE_CASE` global (ADR-021).
- `src/main/resources/application.properties`: configuración general (server, actuator, `plancast.persistence=memory`, JWT secret vía env).
- `src/main/resources/application-dev.properties`: overrides de desarrollo local; no commitear secretos.
- `src/main/resources/application-prod.properties`: overrides de producción (vacío hasta F-016); no commitear secretos. Persistencia se cambia con `plancast.persistence`, no con otro perfil Spring (F-003 / F-011).
- Tests: contexto Spring carga sin errores (`@SpringBootTest` smoke).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | — |
