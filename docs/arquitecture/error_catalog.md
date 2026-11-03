# Catálogo de errores de API — PlanCast

> Contrato central de errores para todos los endpoints funcionales bajo `/api/**`. Este documento es normativo: las features pueden agregar contexto, pero no inventar otro código para una condición ya catalogada.

## Formato de respuesta

Toda respuesta de error funcional usa JSON en camelCase y el siguiente formato:

```json
{
  "code": "ACTIVITY_NOT_FOUND",
  "message": "No se encontró la actividad solicitada."
}
```

Reglas:

- `code` es estable, está escrito en `UPPER_SNAKE_CASE` y es el valor que deben interpretar frontend y tests.
- `message` es una explicación legible; puede mejorar sin romper el contrato.
- No se devuelven stack traces, secretos, contraseñas, tokens, nombres de clases ni identificadores internos.
- Una misma condición debe producir el mismo `code` en todos los endpoints.
- Los endpoints técnicos `/actuator/**` y `/man/**` pueden conservar el formato provisto por Spring Boot/springdoc.

## Uso de status HTTP

| Status | Uso |
|--------|-----|
| `400 Bad Request` | Request, body o query inválidos. |
| `401 Unauthorized` | Falta autenticación o la credencial es inválida. |
| `403 Forbidden` | El usuario está autenticado, pero no posee la capacidad requerida. |
| `404 Not Found` | El recurso solicitado no existe o no pertenece al usuario autenticado. |
| `409 Conflict` | La operación entra en conflicto con el estado actual o con una unicidad existente. |
| `500 Internal Server Error` | Fallo inesperado no representado por un error funcional. |

## Errores generales

| HTTP | Código | Condición | Mensaje orientativo |
|------|--------|-----------|---------------------|
| 400 | `VALIDATION_ERROR` | Body incompleto, JSON que no parsea, JSON válido pero datos inválidos o lista requerida vacía. | `La solicitud contiene datos inválidos.` |
| 400 | `INVALID_QUERY_PARAMETER` | Query param desconocido, mal formado o con valor no admitido. | `Uno o más parámetros de búsqueda son inválidos.` |
| 401 | `AUTHENTICATION_REQUIRED` | No hay usuario autenticado en una ruta que lo exige: falta el header `Authorization: Bearer`, el JWT está mal formado o su firma es inválida, o el usuario del token ya no existe. | `Se requiere autenticación.` |
| 403 | `ADMIN_REQUIRED` | Hay usuario autenticado, pero su `role` no es `ADMIN`. | `Se requiere acceso de administrador.` |
| 500 | `INTERNAL_ERROR` | Excepción inesperada. El servidor la loguea (mensaje y stack); el body no la incluye (F-022). | `Ocurrió un error interno.` |

## Autenticación y usuarios

| HTTP | Código | Condición | Features |
|------|--------|-----------|----------|
| 401 | `INVALID_CREDENTIALS` | Email inexistente o contraseña incorrecta. No se distingue cuál falló. | F-002 |
| 409 | `USER_ALREADY_EXISTS` | Ya existe un usuario con ese `email` (comparación case-insensitive). Mensaje: `Este email ya está registrado.` | F-002 |
| 404 | `USER_NOT_FOUND` | No existe el usuario identificado por `id`. | F-019 |
| 409 | `CANNOT_CHANGE_OWN_ROLE` | Un administrador intenta cambiar su propio `role`. Mensaje: `No podés cambiar tu propio permiso.` | F-019 |
| 401 | `INVALID_TELEGRAM_SECRET` | El webhook recibe un secreto de Telegram ausente o incorrecto. | F-018 |

## Actividades y participantes

| HTTP | Código | Condición | Features |
|------|--------|-----------|----------|
| 404 | `ACTIVITY_NOT_FOUND` | No existe la actividad identificada por `externalId`. | F-005, F-007, F-008, F-012 |
| 409 | `ACTIVITY_FULL` | La actividad alcanzó `maxParticipants`. | F-007 |
| 409 | `ALREADY_PARTICIPATING` | El usuario ya es participante activo de la actividad. | F-007 |
| 404 | `PARTICIPATION_NOT_FOUND` | El usuario intenta abandonar una actividad en la que no participa activamente. | F-007 |
| 409 | `JOIN_DEADLINE_PASSED` | `now ≥ scheduledAt − joinClosesHoursBefore` (ADR-031). | F-007 |
| 409 | `LEAVE_DEADLINE_PASSED` | `now ≥ scheduledAt − leaveClosesHoursBefore` (ADR-031). | F-007, F-005 |
| 409 | `ACTIVITY_ALREADY_CANCELLED` | La actividad ya está `CANCELADA`. | F-005 |
| 403 | `SCHEDULE_CONFLICT` | El organizador ya tiene una actividad programada en ese horario. | F-005, F-020 |
| 403 | `ORGANIZER_REQUIRED` | La operación solo puede realizarla el organizador de la actividad. En `PUT /api/activities/{externalId}` también puede realizarla un usuario con `role: ADMIN` resuelto desde base (F-020). | F-005, F-012, F-020 |
| 409 | `ACTIVITY_NOT_EDITABLE` | La actividad está `CANCELADA` o `FINALIZADA` y no admite edición. Mensaje: `La actividad ya no se puede editar.` | F-020 |
| 409 | `ORGANIZER_CANNOT_LEAVE` | El organizador de la actividad no puede darse de baja de la misma. | F-007 |
| 409 | `VOTING_IN_PROGRESS` | No se permiten cambios de participantes ni editar los datos de la actividad mientras exista una votación de reprogramación abierta. Mensaje: `No se permiten cambios en la actividad mientras hay una votación en curso.` | F-007, F-020 |
| 409 | `SCHEDULE_CONFLICT` | El usuario ya participa u organiza otra actividad activa programada en el mismo horario (`scheduledAt`). | F-007 |

## Votaciones y reprogramación

| HTTP | Código | Condición | Features |
|------|--------|-----------|----------|
| 404 | `VOTING_NOT_FOUND` | No existe la votación identificada por `externalId`. | F-012, F-013 |
| 404 | `OPEN_VOTING_NOT_FOUND` | La actividad no posee una votación abierta. | F-012 |
| 404 | `VOTING_OPTION_NOT_FOUND` | La opción indicada no pertenece a la votación. | F-013 |
| 403 | `PARTICIPANT_REQUIRED` | El usuario no participa de la actividad asociada a la votación. | F-013 |
| 409 | `VOTING_NOT_OPEN` | Se intenta agregar una opción o votar cuando la votación no está `OPEN`. | F-012, F-013 |
| 409 | `RESCHEDULING_OPTION_OUTSIDE_POLICY` | La alternativa manual queda fuera de la política de reprogramación. | F-012 |
| 409 | `CONCURRENT_MODIFICATION` | La votación fue modificada por otro request mientras se agregaba la alternativa (control optimista con `@Version`) y el reintento también chocó. | F-012 |

## Notificaciones

| HTTP | Código | Condición | Features |
|------|--------|-----------|----------|
| 404 | `NOTIFICATION_NOT_FOUND` | La notificación no existe o no pertenece al usuario autenticado. | F-014 |

## Mapeo por endpoint

| Endpoint | Códigos propios posibles |
|----------|--------------------------|
| `POST /api/auth/signup` | `VALIDATION_ERROR`, `USER_ALREADY_EXISTS` |
| `POST /api/auth/login` | `VALIDATION_ERROR`, `INVALID_CREDENTIALS` |
| `POST /api/activities` | `VALIDATION_ERROR`, `SCHEDULE_CONFLICT` |
| `GET /api/activities` | `INVALID_QUERY_PARAMETER` |
| `GET /api/activities/{externalId}` | `ACTIVITY_NOT_FOUND` |
| `PUT /api/activities/{externalId}` | `VALIDATION_ERROR`, `ACTIVITY_NOT_FOUND`, `ORGANIZER_REQUIRED`, `ACTIVITY_NOT_EDITABLE`, `VOTING_IN_PROGRESS`, `SCHEDULE_CONFLICT` |
| `POST /api/activities/{externalId}/cancel` | `ACTIVITY_NOT_FOUND`, `ORGANIZER_REQUIRED`, `LEAVE_DEADLINE_PASSED`, `ACTIVITY_ALREADY_CANCELLED` |
| `GET /api/activities/{externalId}/join` | `ACTIVITY_NOT_FOUND` |
| `POST /api/activities/{externalId}/participants` | `ACTIVITY_NOT_FOUND`, `ACTIVITY_FULL`, `ALREADY_PARTICIPATING`, `JOIN_DEADLINE_PASSED`, `ACTIVITY_ALREADY_CANCELLED`, `VOTING_IN_PROGRESS`, `SCHEDULE_CONFLICT` |
| `DELETE /api/activities/{externalId}/participants/me` | `ACTIVITY_NOT_FOUND`, `PARTICIPATION_NOT_FOUND`, `LEAVE_DEADLINE_PASSED`, `ORGANIZER_CANNOT_LEAVE`, `ACTIVITY_ALREADY_CANCELLED`, `VOTING_IN_PROGRESS` |
| `GET /api/activities/{externalId}/weather` | `ACTIVITY_NOT_FOUND` |
| `POST /api/activities/{externalId}/rescheduling-options` | `ACTIVITY_NOT_FOUND`, `VOTING_NOT_FOUND`, `ORGANIZER_REQUIRED`, `VOTING_NOT_OPEN`, `RESCHEDULING_OPTION_OUTSIDE_POLICY`, `CONCURRENT_MODIFICATION` |
| `GET /api/votings/open?activity=...` | `ACTIVITY_NOT_FOUND`, `OPEN_VOTING_NOT_FOUND` |
| `GET /api/votings/{externalId}` | `VOTING_NOT_FOUND`, `PARTICIPANT_REQUIRED` |
| `POST /api/votings/{externalId}/votes` | `VOTING_NOT_FOUND`, `VOTING_OPTION_NOT_FOUND`, `PARTICIPANT_REQUIRED`, `VOTING_NOT_OPEN` |
| `GET /api/votings/{externalId}/results` | `VOTING_NOT_FOUND`, `PARTICIPANT_REQUIRED` |
| `PATCH /api/users/me/notifications/{externalId}/read` | `NOTIFICATION_NOT_FOUND` |
| `POST /api/users/me/notifications/read` | `VALIDATION_ERROR`, `NOTIFICATION_NOT_FOUND` |
| `GET /api/users/me/weather-provider` | — |
| `PUT /api/users/me/weather-provider` | `VALIDATION_ERROR` |
| `GET /api/admin/statistics` | `ADMIN_REQUIRED` |
| `GET /api/admin/weather-providers/history` | `ADMIN_REQUIRED`, `INVALID_QUERY_PARAMETER` |
| `GET /api/admin/users` | `ADMIN_REQUIRED`, `INVALID_QUERY_PARAMETER` |
| `PATCH /api/admin/users/{id}/role` | `ADMIN_REQUIRED`, `VALIDATION_ERROR`, `USER_NOT_FOUND`, `CANNOT_CHANGE_OWN_ROLE` |
| `POST /api/telegram/webhook` | `VALIDATION_ERROR`, `INVALID_TELEGRAM_SECRET` |

Además de los códigos propios, todo endpoint protegido puede responder `AUTHENTICATION_REQUIRED`. Cualquier endpoint funcional puede responder `INTERNAL_ERROR` ante un fallo inesperado.

> **Nota (ADR-041):** no existe un código `INVALID_TOKEN`. El filtro JWT no rechaza requests: si el token es inválido o su usuario no existe, la request sigue **sin autenticar** y es la cadena de Spring Security la que responde `AUTHENTICATION_REQUIRED` (401) si la ruta lo exigía. Como efecto lateral, un header `Authorization` malformado contra una ruta pública ya no produce error: la request se procesa normalmente.

## Casos que no son errores HTTP

- Una búsqueda sin resultados responde `200` con `items: []`.
- Si los tres proveedores meteorológicos fallan, `GET /api/activities/{externalId}/weather` responde `200` con `evaluation: "UNAVAILABLE"`.
- Cambiar un voto existente es una operación válida y responde `200`.
- Marcar como leída una notificación ya leída es idempotente y responde `200`.

## Implementación esperada

- Un `@RestControllerAdvice` transforma excepciones de aplicación/dominio en este contrato.
- Spring Security usa un `AuthenticationEntryPoint` para `AUTHENTICATION_REQUIRED` y un `AccessDeniedHandler` para errores `403`. El filtro JWT no escribe respuestas de error: el manejo queda concentrado en esos dos handlers (ADR-041).
- OpenAPI declara el mismo schema `ApiError` para respuestas `4xx` y `500`.
- Los tests verifican status HTTP y `code`; no deben depender del texto exacto de `message`.
