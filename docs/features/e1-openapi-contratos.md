# Feature: OpenAPI y Swagger (springdoc)

- **ID:** F-004
- **Entrega:** 1
- **Estado:** Done
- **Casos de uso:** *(documentación API — §9 arquitecture)*
- **ADR relacionados:** ADR-008, ADR-014, ADR-015, ADR-021, ADR-023

## Descripción

Generar **OpenAPI 3 automáticamente** desde los controllers (anotaciones + DTOs) con **springdoc-openapi**. La UI Swagger vive en **`/man/swagger`**. La fuente de verdad de request/response es el código alineado a **Contratos API** de cada feature; no un `openapi.yaml` escrito a mano.

## Alcance

### Incluye
- Dependencia `springdoc-openapi-starter-webmvc-ui` (compatible con Spring Boot 4.1)
- Anotaciones en API (`@Operation`, `@ApiResponse`, `@Schema` en DTOs) según contratos de F-002 y F-005–F-008 (E1); E2/E3 se documentan al implementar esos controllers
- Security scheme JWT Bearer (`Authorization`)
- Register DTO **sin** campo `admin`
- Swagger UI en `GET /man/swagger`
- JSON OpenAPI en `GET /man/api-docs`
- Habilitado en perfil `dev`; no publicado en perfil `prod` (responde 404)
- Rutas `/man/swagger/**` y `/man/api-docs/**` públicas en `dev` (F-001 Security)

### No incluye
- OpenAPI YAML mantenido a mano como fuente de verdad
- Endpoint para cambiar `admin`
- UI Swagger en producción

## Criterios de aceptación

- [x] Con perfil `dev`, `GET /man/swagger` abre Swagger UI
- [x] `GET /man/api-docs` devuelve OpenAPI 3 generado (no archivo estático)
- [x] Cada endpoint E1 implementado aparece con request, response y JWT sí/no
- [x] Schema de register no incluye `admin`
- [x] Errores 4xx/5xx reutilizan el schema `ApiError` (`code`, `message`) y los códigos de [`error_catalog.md`](../arquitecture/error_catalog.md)
- [x] En prod Swagger no queda expuesto (propiedad `springdoc.swagger-ui.enabled=false` o equivalente)

> **Verificación (revisión F-004).** Los seis criterios están cubiertos por `OpenApiControllerTest` (Swagger UI en `dev`, OpenAPI generado, schema `ApiError` y sus propiedades, `$ref` a `ApiError` en respuestas de error, `summary` y requisito de JWT por endpoint, register sin campo de rol) y `OpenApiProdHiddenTest` (404 en `prod`). Los 20 endpoints declaran `@Operation` y `@ApiResponses`; los 30 DTOs declaran `@Schema`.

### Observaciones abiertas

- `GET /api/users/me/notifications` y `GET /api/users/me/activities` no figuran en el **Mapeo por endpoint** de [`error_catalog.md`](../arquitecture/error_catalog.md). Se documentó `INVALID_QUERY_PARAMETER` según el comportamiento actual de `GlobalExceptionHandler`; confirmar y agregarlos al catálogo.
- Los códigos que comparten status HTTP se agrupan en la `description` de un único `@ApiResponse` (p. ej. el 409 de sumarse lista cinco códigos). El discriminador para el consumidor sigue siendo el campo `code`.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /man/swagger`, `GET /man/api-docs` *(públicos en `dev`)* |
| Auth | documenta `bearerAuth`; las rutas `/man/**` no piden JWT |
| Capa | api (controllers + DTOs) + config springdoc |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Contratos API

Configuración (ejemplo en `.properties`):

```properties
springdoc.api-docs.path=/man/api-docs
springdoc.swagger-ui.path=/man/swagger
springdoc.swagger-ui.enabled=true
```

(`enabled=false` fuera de `dev`, p. ej. en `application-prod.properties`.)

### `GET /man/swagger`

| | |
|--|--|
| **JWT** | no (público en `dev`) |
| **Request** | sin body; sin query requerida |
| **Response 200** | HTML de Swagger UI (springdoc; puede redirigir internamente a recursos de swagger-ui) |
| **Errores** | 404 si está deshabilitado |

### `GET /man/api-docs`

| | |
|--|--|
| **JWT** | no (público en `dev`) |
| **Request** | sin body |
| **Response 200** | documento OpenAPI 3 JSON (`openapi`, `info`, `paths`, `components`) generado desde controllers |
| **Errores** | 404 si está deshabilitado |

Permitir también subpaths que springdoc use (`/man/swagger/**`, `/man/api-docs/**`, webjars de swagger-ui si aplica).

## Casos de uso (Given / When / Then)

### SwaggerUi_dev — happy

**Given** perfil `dev` y springdoc habilitado
**When** `GET /man/swagger` sin JWT
**Then** 200 HTML de Swagger UI

### ApiDocs_generated — happy

**Given** controllers E1 con anotaciones
**When** `GET /man/api-docs`
**Then** 200 OpenAPI 3; paths de auth/activities; schema register **sin** `admin`; schemas camelCase; errores con schema `ApiError`

### Swagger_prodHidden — error

**Given** perfil distinto de `dev` (swagger deshabilitado)
**When** `GET /man/swagger`
**Then** 404

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — (herramienta de desarrollo, no SPA) |
| Componentes | — |
| API consumida | — |

## Modelo de datos (desnormalizado)

Schemas OpenAPI = DTOs de API (Activity embebida, User público sin `passwordHash`). No exponer `id` interno.

## Dependencias

- **Features:** F-001; se actualiza solo al implementar cada controller (F-002, F-005–F-008, luego E2/E3)
- **Pendientes arquitectura:** —

## Notas técnicas

- Contratos de cada feature mandan; springdoc los refleja, no los redefine. Schemas = camelCase (ADR-021).
- No versionar `openapi.yaml` a mano. Si hace falta un artefacto, exportar desde `/man/api-docs`.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | `/man/swagger` (dev) |
