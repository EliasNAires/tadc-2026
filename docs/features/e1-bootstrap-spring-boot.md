# Feature: Bootstrap Spring Boot + capas + contenedor

- **ID:** F-001
- **Entrega:** 1
- **Estado:** lista
- **Casos de uso:** *(infraestructura)*
- **ADR relacionados:** ADR-001, ADR-010, ADR-011, ADR-015

## Descripción

Esqueleto del servicio único Java 21 + Spring Boot con arquitectura en capas (presentación → aplicación → dominio → puertos/adaptadores), configuración base, health check y contenedor Docker reproducible localmente.

## Alcance

### Incluye
- Proyecto Maven con Java 21 (LTS) y Spring Boot 4.1 (ADR-018)
- Paquetes por capa: `api`, `application`, `domain`, `infrastructure`
- Configuración externa (`application.yml`) para puerto, JWT secret, perfiles
- Endpoint de salud (`/actuator/health` o equivalente)
- `Dockerfile` + `docker-compose.yml` mínimo (API sola en E1)
- Spring Security configurado con rutas públicas: `/auth/login`, `/auth/register`, `/activities/*/join`

### No incluye
- Lógica de negocio de actividades
- Emisión/validación JWT completa (F-002)
- Implementación de repositorios (F-003)
- Workers `@Scheduled` (E2)

## Criterios de aceptación

- [ ] El proyecto compila y arranca con `mvn spring-boot:run` (o Gradle equivalente)
- [ ] Estructura de paquetes refleja capas ADR-001 sin acoplar dominio a Spring Web
- [ ] Contenedor levanta la API en puerto configurable
- [ ] Health check responde 200
- [ ] Perfil `dev` documentado para desarrollo local

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /actuator/health` (público) |
| Auth | Spring Security: deny-all por defecto salvo rutas explícitas públicas |
| Capa | infraestructura (config), api (controllers vacíos/stub) |
| Puertos | Interfaces vacías de repositorio en `domain` o `application` |
| Scheduler | no |
| Colección(es) | — |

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
- Secret JWT vía variable de entorno, nunca en repo.
- Tests: contexto Spring carga sin errores (`@SpringBootTest` smoke).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | — |
