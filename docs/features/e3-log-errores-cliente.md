# Feature: Log de errores de cliente (4xx)

- **ID:** F-024
- **Entrega:** 3
- **Estado:** Done
- **Casos de uso:** `RegistrarErrorDeCliente`
- **ADR relacionados:** ADR-001

## Descripción

Los handlers de errores anticipados de `GlobalExceptionHandler` (`handleDomain`, `handleValidation`, `handleInvalidQuery`, `handleNotFound`) dejan una línea de log `WARN` antes de responder, con el `code`, el status, el método y la ruta de la request. Sirve para saber qué pasó en una request que el cliente reporta como fallida. El log no lleva stack: son errores esperados, no bugs.

## Alcance

### Incluye
- Una línea `WARN` por request en cada handler 4xx de `GlobalExceptionHandler`
- Datos: método HTTP, ruta (sin query string), status, `code` y `message` de la respuesta
- Respuestas sin cambios (status y body iguales a los actuales)

### No incluye
- Stack trace en estos logs
- Query string, headers, body de la request ni datos del usuario
- 401 y 403 de Spring Security (`AuthenticationEntryPoint` / `AccessDeniedHandler`): no pasan por `GlobalExceptionHandler`; quedan registrados por el access log de F-025
- Cambios en `handleUnexpected` (F-022)

## Criterios de aceptación

- [ ] Un `DomainException` produce una línea `WARN` con método, ruta, status y `code`, sin stack
- [ ] Un error de validación (`VALIDATION_ERROR`) y uno de parámetro inválido (`INVALID_QUERY_PARAMETER`) producen la misma línea `WARN`
- [ ] Una ruta inexistente (`NOT_FOUND`) produce la línea `WARN`
- [ ] Ninguno de estos casos escribe un log `ERROR`
- [ ] El status y el body de las respuestas no cambian

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | Sin endpoints HTTP nuevos |
| Auth | — |
| Capa | api (`GlobalExceptionHandler`) |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Contratos API

Sin endpoints HTTP nuevos. Los contratos de error de todos los endpoints quedan iguales.

## Casos de uso (Given / When / Then)

### ErrorDeDominio_logueaWarn — happy

**Given** un endpoint que lanza `DomainException("ACTIVITY_NOT_FOUND", ..., 404)`
**When** se llama `GET` a ese endpoint
**Then** responde `404` con `code` `ACTIVITY_NOT_FOUND`; hay una línea `WARN` que contiene `GET`, la ruta, `404` y `ACTIVITY_NOT_FOUND`, sin throwable adjunto; no hay líneas `ERROR`

### ParametroInvalido_logueaWarn — happy

**Given** un endpoint con un `@RequestParam` obligatorio
**When** se llama sin ese parámetro
**Then** responde `400` con `code` `INVALID_QUERY_PARAMETER`; hay una línea `WARN` con método, ruta, `400` y `INVALID_QUERY_PARAMETER`

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — |
| API consumida | — |

## Modelo de datos (desnormalizado)

No toca colecciones.

## Dependencias

- **Features:** F-001, F-022
- **Pendientes arquitectura:** —

## Notas técnicas

- Nivel `WARN`: es un problema del lado del cliente, no del servidor. Sin throwable para no volcar stacks en errores esperados.
- Se loguea `request.getRequestURI()` (sin query string) para no registrar valores de búsqueda.
- Con F-025, cada línea lleva además el `traceId` de la request.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | Sin pantalla |
