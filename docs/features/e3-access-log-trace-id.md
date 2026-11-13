# Feature: Access log con traceId por request

- **ID:** F-025
- **Entrega:** 3
- **Estado:** Done
- **Casos de uso:** `RegistrarRequest`, `CorrelacionarLogsDeRequest`
- **ADR relacionados:** ADR-001

## Descripción

Un filtro HTTP asigna un `traceId` (UUID) a cada request, lo pone en el MDC de SLF4J y lo devuelve en el header de respuesta `X-Trace-Id`. Todas las líneas de log escritas durante esa request incluyen el `traceId`. Al terminar la request, el filtro escribe una línea de access log con método, ruta, status y duración.

Así se pueden juntar todas las líneas de una misma request (access log, errores de F-022/F-024, logs de servicios) y, si un usuario reporta un problema, ubicarlo a partir del `X-Trace-Id` que recibió.

## Alcance

### Incluye
- Filtro con la mayor precedencia, antes de Spring Security, para que los 401/403 también tengan `traceId` y access log
- `traceId` nuevo (UUID) por request, en MDC bajo la clave `traceId` y en el header `X-Trace-Id`
- Patrón de log con `[traceId]` en todos los perfiles
- Línea `INFO` de access log: método, ruta (sin query string), status y duración en ms
- MDC limpio al terminar la request, aunque haya excepción

### No incluye

> **Entrega 5 (ADR-055):** los dos primeros puntos de esta lista quedan reemplazados. El `traceId` pasa a ser el trace id W3C de OpenTelemetry, que puede venir del front por `traceparent`; el UUID propio queda solo para cuando OpenTelemetry está apagado. Lo implementa F-035.

- Aceptar un `traceId` enviado por el cliente o por Nginx (siempre se genera en el backend)
- Tracing distribuido (Micrometer Tracing, OpenTelemetry, spans)
- `traceId` en jobs `@Scheduled` (no son requests HTTP)
- Access log de `/actuator/**` (healthchecks); esas requests igual reciben `traceId`
- Query string, headers, body o identidad del usuario en el access log
- Cambios en el frontend

## Criterios de aceptación

- [ ] Toda respuesta HTTP trae el header `X-Trace-Id` con un UUID
- [ ] Dos requests distintas reciben `traceId` distintos
- [ ] Al terminar cada request (salvo `/actuator/**`) hay una línea `INFO` con método, ruta, status y duración
- [ ] Una request rechazada por Spring Security (401) también tiene `X-Trace-Id` y access log con status `401`
- [ ] Las líneas de log escritas durante la request (por ejemplo el `WARN` de F-024) muestran el mismo `traceId` que el header
- [ ] Después de la request, el MDC no conserva el `traceId`

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | Sin endpoints HTTP nuevos |
| Auth | — (el filtro corre antes de Spring Security) |
| Capa | infraestructura (`infrastructure/http/AccessLogFilter`) + `application.properties` |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Contratos API

Sin endpoints HTTP nuevos. Todas las respuestas suman el header:

| Header | Valor |
|--------|-------|
| `X-Trace-Id` | UUID de la request, p. ej. `3f2c1a8e-6b0d-4c55-9a8e-2d1f0b7c4e91` |

## Casos de uso (Given / When / Then)

### Request_devuelveTraceIdYLogueaAcceso — happy

**Given** la aplicación levantada
**When** se llama `GET /api/activities` sin JWT
**Then** responde `401` con header `X-Trace-Id` (UUID); hay una línea de access log con `GET /api/activities`, `401`, la duración y ese `traceId`

### RequestsDistintas_traceIdDistinto — happy

**Given** la aplicación levantada
**When** se hacen dos requests
**Then** los `X-Trace-Id` de las dos respuestas son distintos

### LogsDeLaRequest_compartenTraceId — happy

**Given** un endpoint que escribe un log durante la request
**When** se llama ese endpoint
**Then** esa línea de log tiene el mismo `traceId` que el header `X-Trace-Id`; al terminar, el MDC no tiene `traceId`

### Healthcheck_sinAccessLog — happy

**Given** la aplicación levantada
**When** se llama `GET /actuator/health`
**Then** la respuesta trae `X-Trace-Id` y no se escribe línea de access log

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — |
| API consumida | — (el header `X-Trace-Id` queda disponible para mostrar o reportar en el futuro) |

## Modelo de datos (desnormalizado)

No toca colecciones.

## Dependencias

- **Features:** F-001
- **Pendientes arquitectura:** —

## Notas técnicas

- `OncePerRequestFilter` con `@Order(Ordered.HIGHEST_PRECEDENCE)`, registrado como bean (Spring Boot lo agrega a la cadena de servlets antes que el filtro de Spring Security).
- El header se setea antes de ejecutar la cadena para que esté presente aunque la respuesta se escriba desde el `AuthenticationEntryPoint`.
- Patrón: `logging.pattern.correlation=[%X{traceId:-}] ` en `application.properties`; Spring Boot lo inserta en el patrón por defecto de consola y archivo.
- No se acepta el `traceId` del cliente para evitar inyección de contenido arbitrario en los logs.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | Sin pantalla |
