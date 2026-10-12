# Feature: Log de errores no anticipados

- **ID:** F-022
- **Entrega:** 3
- **Estado:** Ready
- **Casos de uso:** `RegistrarErrorInesperado` (devolución del profesor)
- **ADR relacionados:** ADR-001

## Descripción

`GlobalExceptionHandler.handleUnexpected` sigue respondiendo `500` con `INTERNAL_ERROR` y, antes de responder, deja la excepción en el log (mensaje y stack). El body no incluye la traza, la clase ni datos internos.

## Alcance

### Incluye
- Log de error en el handler de `Exception` no mapeada, con la excepción completa
- Respuesta sin cambios: `500` y `{ "code": "INTERNAL_ERROR", "message": "Ocurrió un error interno." }`

### No incluye
- Códigos nuevos
- Loguear en el body o en un header
- Cambiar los handlers de `DomainException`, validación o 404

## Criterios de aceptación

- [ ] Una excepción que no tiene handler propio produce una línea de log de error con mensaje y stack
- [ ] Esa misma request responde `500` con `code` `INTERNAL_ERROR` y el mensaje genérico
- [ ] El JSON no contiene el nombre de la excepción, el stack ni el mensaje original
- [ ] Un `DomainException` sigue respondiendo su status y su `code`, sin pasar por este log de “inesperado”

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | Sin endpoints HTTP nuevos |
| Auth | — |
| Capa | api (`GlobalExceptionHandler.handleUnexpected`) |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Contratos API

Sin endpoints HTTP nuevos.

Cualquier endpoint funcional, ante un fallo no mapeado:

| | |
|--|--|
| **JWT** | el de esa ruta |
| **Request** | el de esa ruta |
| **Response 500** | `{ "code": "INTERNAL_ERROR", "message": "Ocurrió un error interno." }` |
| **Errores** | este es el caso `INTERNAL_ERROR` |

## Casos de uso (Given / When / Then)

### ErrorInesperado_logueaYresponde500 — error

**Given** un endpoint de prueba (o un colaborador forzado) que lanza una `RuntimeException` con mensaje propio
**When** se llama ese endpoint
**Then** el log de error contiene el mensaje y el stack de esa excepción; la respuesta es `500` con `{ "code": "INTERNAL_ERROR", "message": "Ocurrió un error interno." }`; el body no repite el mensaje de la `RuntimeException`

### ErrorDeDominio_noEsInesperado — happy

**Given** una request que el dominio rechaza con `DomainException` (por ejemplo actividad inexistente)
**When** se llama el endpoint
**Then** el status y el `code` son los de esa excepción; no se escribe el log de error inesperado

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — |
| API consumida | — El cliente sigue viendo `INTERNAL_ERROR` |

## Modelo de datos (desnormalizado)

No toca colecciones.

## Dependencias

- **Features:** F-001
- **Pendientes arquitectura:** —

## Notas técnicas

- Logger del handler (`error`, con la excepción como último argumento para que el stack salga).
- El test puede usar un `ListAppender` o el `OutputCapture` de Spring y un controller de test que lance.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | Sin pantalla. La devolución pidió que un 500 deje rastro en el servidor |
