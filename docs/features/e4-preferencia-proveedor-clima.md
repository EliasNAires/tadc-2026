# Feature: Elegir proveedor de clima

- **ID:** F-029
- **Entrega:** 4
- **Estado:** Done
- **Casos de uso:** `ElegirProveedorClima` (entrega 4, historia 1)
- **ADR relacionados:** ADR-012, ADR-021, ADR-029, ADR-037, ADR-039, **ADR-048** (valor inicial `CURRENT`, para el alta y para los documentos sin el campo; sin migración).

## Descripción

Cada usuario elige, con un toggle, qué proveedor usa la aplicación para él: el proveedor actual (la cadena Open-Meteo → OpenWeatherMap → Visual Crossing de F-008) o el proveedor legacy (F-028 / F-030).

La preferencia es del usuario, no de la actividad. El signup sigue pidiendo solo `email` y `password` (ADR-039); el valor inicial lo pone el servidor y es `CURRENT` (ADR-048).

## Alcance

### Incluye
- Campo `weatherProvider` en el documento `users`: `CURRENT` o `LEGACY`.
- `GET /api/users/me/weather-provider` y `PUT /api/users/me/weather-provider`.
- Pantalla con el toggle. No hay wireframe: la ruta propuesta es `/settings`, a confirmar por frontend-designer.
- OpenAPI de los dos endpoints (F-004).

### No incluye
- Llamar al binario legacy (F-030).
- Cambiar el pronóstico, el monitor o Telegram en esta feature: persiste la preferencia y la devuelve.
- Un proveedor distinto por actividad.
- Editar email, teléfono o contraseña.

## Criterios de aceptación

- [x] Con JWT, `GET` devuelve `{ "provider": "CURRENT" }` o `{ "provider": "LEGACY" }`.
- [x] `PUT` con uno de esos dos valores lo persiste y lo devuelve.
- [x] `PUT` con otro valor, body vacío o JSON inválido → 400 `VALIDATION_ERROR`. El JSON que no parsea respondía 500 `INTERNAL_ERROR` en todos los endpoints con body: `GlobalExceptionHandler` lo mapea ahora a `VALIDATION_ERROR`.
- [x] Sin JWT → 401 `AUTHENTICATION_REQUIRED`.
- [x] Un usuario no puede leer ni escribir la preferencia de otro: no hay `userId` en el path.
- [x] El alta (`POST /api/auth/signup`) no gana campos nuevos.
- [x] La UI muestra las dos opciones y, al guardar, el siguiente `GET` devuelve la opción elegida.
- [x] Un documento `users` sin el campo se lee como `CURRENT` y no se reescribe (ADR-048).
- [x] El alta persiste `weatherProvider: CURRENT` sin cambiar el contrato del signup (ADR-048).

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/users/me/weather-provider`, `PUT /api/users/me/weather-provider` |
| Auth | JWT. El usuario es el del token, resuelto desde el repositorio (ADR-041). |
| Capa | aplicación + dominio (`User`) + infraestructura (documento Mongo) |
| Puertos | `UserRepository` (lectura y update del campo) |
| Scheduler | no |
| Colección(es) | `users.weatherProvider` |

## Contratos API

### `GET /api/users/me/weather-provider`

| | |
|--|--|
| **JWT** | sí |
| **Request** | sin body ni query |
| **Response 200** | `{ "provider": "CURRENT" }` o `{ "provider": "LEGACY" }` |
| **Errores** | 401 `AUTHENTICATION_REQUIRED` |

### `PUT /api/users/me/weather-provider`

| | |
|--|--|
| **JWT** | sí |
| **Request** | `{ "provider": "CURRENT" \| "LEGACY" }` |
| **Response 200** | el mismo cuerpo, ya persistido |
| **Errores** | 401 `AUTHENTICATION_REQUIRED`; 400 `VALIDATION_ERROR` si falta `provider`, no es un valor del enum o el JSON no parsea |

No se expone `id` interno. El `id` de `User` no cambia (ADR-037).

## Casos de uso (Given / When / Then)

### LeerPreferencia_guardada — happy

**Given** un usuario con `weatherProvider = LEGACY` y su JWT
**When** `GET /api/users/me/weather-provider`
**Then** 200 `{ "provider": "LEGACY" }`

### GuardarPreferencia_legacy — happy

**Given** un usuario con `weatherProvider = CURRENT` y su JWT
**When** `PUT /api/users/me/weather-provider` con `{ "provider": "LEGACY" }`
**Then** 200 `{ "provider": "LEGACY" }`; un `GET` siguiente devuelve `LEGACY`

### GuardarPreferencia_valorInvalido — error

**Given** un JWT válido
**When** `PUT` con `{ "provider": "OPEN_METEO" }`
**Then** 400 `{ "code": "VALIDATION_ERROR", "message": "La solicitud contiene datos inválidos." }`; el documento no cambia

### LeerPreferencia_sinJwt — error

**Given** sin header `Authorization`
**When** `GET /api/users/me/weather-provider`
**Then** 401 `AUTHENTICATION_REQUIRED`

### GuardarPreferencia_otroUsuario — error

**Given** el JWT del usuario A
**When** intenta escribir la preferencia de B (no hay path con id ajeno; un `PUT` a `/api/users/me/weather-provider` solo toca a A)
**Then** el documento de B queda igual

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/settings` (propuesta; no hay wireframe) |
| Componentes | toggle de dos opciones: "Proveedor actual" y "Proveedor legacy". Guardar llama al `PUT` y muestra error si la API responde 400. |
| API consumida | `GET` y `PUT /api/users/me/weather-provider` con `Authorization: Bearer` |

### Pendiente UI

No hay mock en `docs/frontend/design/`. La ubicación (ruta propia o control en el chip de usuario) la cierra frontend-designer. Hasta entonces la ruta de trabajo es `/settings`.

## Modelo de datos (desnormalizado)

`users.weatherProvider`: `CURRENT` | `LEGACY`.

Usuarios ya persistidos: no tienen el campo y **no se migran**; se leen como `CURRENT` al mapear a dominio (ADR-048). El campo aparece en el documento la primera vez que ese usuario se guarda. No se borra ni se reescribe el resto del documento.

## Dependencias

- **Features:** F-002, F-011. F-030 lee este campo.
- **Pendientes arquitectura:** ninguno. El valor inicial quedó resuelto en **ADR-048** y `data_model.md` ya documenta el campo.

## Notas técnicas

- `CURRENT` significa la cadena de F-008, no un vendor suelto.
- El default vive en un solo lugar: `WeatherProviderPreference.DEFAULT` en el dominio. `User.setWeatherProvider` lo aplica, así que ningún consumidor debe leer el campo crudo del documento ni repetir el default.
- Tests de controller con Mongo de test, mismo estilo que el resto de `/api/users/me`.
- Los dos endpoints están en el mapeo de `error_catalog.md` (`VALIDATION_ERROR` ya existía).

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| Entrega 4, historia 1 | `/settings` (pendiente de wireframe) |
