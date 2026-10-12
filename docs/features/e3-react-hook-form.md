# Feature: Formularios con react-hook-form

- **ID:** F-026
- **Entrega:** 3
- **Estado:** Done
- **Casos de uso:** `CrearActividad` (HU-01–04), `EditarActividad` (F-020), `IniciarSesion`, `Registrarse` — sin cambios de comportamiento; cambia cómo se manejan los formularios en la SPA (devolución del profesor)
- **ADR relacionados:** ADR-010, ADR-035; FED-015, FED-034

## Descripción

Los formularios de la SPA dejan de tener un `useState` por campo y pasan a `react-hook-form`. La librería registra los inputs por ref, así que escribir en un campo no vuelve a ejecutar todo el componente. Cada regla de validación queda declarada junto a su campo, y el mensaje de error aparece debajo del input que lo causó, en vez de un único texto al final del formulario. Lo que se envía al backend y las pantallas no cambian.

## Alcance

### Incluye
- Dependencia `react-hook-form` en `tadc-2026-frontend`
- Migrar a `useForm` estos formularios:
  - `CreateActivityPage` en sus dos modos: alta y edición (`initial` → `defaultValues`)
  - `LoginPage`
  - `RegisterPage`
- `FormField` recibe un prop `error?: string`: si viene, se muestra en lugar del `hint`, en rojo, con `id="{htmlFor}-error"` y `role="alert"`; el input lleva `aria-invalid` y `aria-describedby` apuntando a ese id
- Validaciones de campo declaradas con las reglas de `register` (`required`, `min`, `max`, `pattern`, `minLength`, `validate`), con los mismos rangos que hoy valida el cliente y el backend (ADR-035):
  - alta/edición: título obligatorio; `minParticipants` ≥ 1; `maxParticipants` ≥ `minParticipants`; `requiredQuorum` entre `minParticipants` y `maxParticipants`; `scheduledAt` posterior a ahora; plazos ≥ 1; `maxRainProbability` entre 0 y 100; `maxDaysAfter` ≥ 1; ubicación elegida en el mapa
  - login: email y contraseña obligatorios
  - registro: email con formato válido (`isValidEmail`), contraseña de 3 caracteres o más, teléfono opcional en formato E.164
- Inputs numéricos con `valueAsNumber: true`, para que el body siga llevando números
- `LocationMapPicker` (componente controlado) conectado con `Controller`
- Estado de envío desde `formState.isSubmitting`; se borra el `useState` de `submitting`
- Error del backend (`{ code, message }`) mostrado como error de formulario (`setError('root.server', …)`) en el mismo lugar donde hoy se ve el mensaje general
- Textos que dependen de otros campos leídos con `useWatch`: el hint del quórum (min/max) vive en un componente `QuorumHint`, así que solo ese se vuelve a renderizar; el nombre visible derivado del email re-renderiza `RegisterPage`, que es chica

### No incluye
- Librería de esquemas (zod, yup) ni `@hookform/resolvers`
- Formularios de un solo campo o de filtros: alternativa manual de votación (`ActivityVotingCard`), voto (`VotingPage`), búsqueda de Explorar, Mis actividades y `/admin/users`
- Cambiar textos, layout, el body que se envía o los endpoints
- Mapear `VALIDATION_ERROR` del backend a un campo puntual: el contrato de error es `{ code, message }` sin campo
- Manejo de requests con caché (F-027). Esta feature no depende de esa

## Criterios de aceptación

- [x] `react-hook-form` figura en `dependencies` con versión fija en `package-lock.json`
- [x] `CreateActivityPage`, `LoginPage` y `RegisterPage` no tienen `useState` por campo; los valores salen de `useForm`
- [x] En crear actividad, ningún componente observa valores mientras se escribe salvo `QuorumHint` (antes de enviar, `errors` e `isSubmitting` no cambian al tipear)
- [x] Un campo inválido muestra su mensaje debajo del input, con `aria-invalid="true"`, y el formulario no llama a la API
- [x] Quórum fuera de [mín, máx] → mensaje en el campo quórum y no hay request
- [x] Fecha pasada → mensaje en el campo fecha y no hay request
- [x] Sin punto en el mapa → mensaje en la sección ubicación y no hay request
- [x] Un formulario válido envía exactamente el mismo body que antes (mismas claves, números como números, `scheduledAt` en ISO)
- [x] En edición, el formulario arranca con los valores de la actividad y guardar llama a `PUT /api/activities/{externalId}`
- [x] Un error del backend se muestra como mensaje general del formulario y el botón vuelve a habilitarse
- [x] Mientras se envía, el botón queda deshabilitado con el texto de envío (“Publicando…”, “Guardando…”, “Ingresando…”, “Registrando…”)
- [x] Los tests existentes de crear actividad, login y registro pasan; los dos de registro que miraban los atributos `minlength` y `pattern` pasan a verificar el mensaje del campo; se suman los casos de abajo
- [x] `npm run lint`, `npm run build`, `npm run test:run` y `npm run format:check` terminan con exit code 0

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | — Reutiliza los existentes |
| Auth | — |
| Capa | — |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Contratos API

Sin endpoints HTTP nuevos. Reutiliza los contratos de F-002 (`POST /api/auth/login`, `POST /api/auth/signup`), F-005 (`POST /api/activities`) y F-020 (`PUT /api/activities/{externalId}`) sin cambios.

## Casos de uso (Given / When / Then)

Un bloque = un test de componente (Vitest + Testing Library), con la API mockeada.

### CrearActividad_formularioValido — happy

**Given** la página de alta; punto elegido en el mapa; todos los campos con valores válidos
**When** el usuario toca “Publicar actividad”
**Then** se llama una vez a `createActivity` con el mismo body que hoy (números como `number`, `scheduledAt` en ISO); navega a `/activities/{externalId}`

### CrearActividad_quorumFueraDeRango — error

**Given** mínimo 2, máximo 12 y quórum 20
**When** el usuario envía el formulario
**Then** debajo del campo quórum aparece “El quórum requerido debe estar entre 2 y 12.”; el input tiene `aria-invalid="true"`; no se llama a `createActivity`

### CrearActividad_maxMenorQueMin — error

**Given** mínimo 10 y máximo 5
**When** el usuario envía el formulario
**Then** aparece un mensaje en el campo máximo; no se llama a `createActivity`

### CrearActividad_fechaPasada — error

**Given** fecha y horario anteriores a ahora
**When** el usuario envía el formulario
**Then** aparece “La fecha y horario tienen que ser posteriores a ahora.” en el campo fecha; no se llama a `createActivity`

### CrearActividad_sinUbicacion — error

**Given** todos los campos válidos y ningún punto elegido en el mapa
**When** el usuario envía el formulario
**Then** aparece “Elegí un punto en el mapa antes de publicar.” en la sección ubicación; no se llama a `createActivity`

### CrearActividad_errorBackend — error

**Given** formulario válido; `createActivity` rechaza con `{ code: "VALIDATION_ERROR", message: "…" }`
**When** el usuario envía el formulario
**Then** se muestra ese `message` con `role="alert"`; el botón “Publicar actividad” vuelve a estar habilitado

### EditarActividad_precargaYGuarda — happy

**Given** `CreateActivityPage` con `initial` de una actividad existente
**When** se renderiza, el usuario cambia el título y toca “Guardar cambios”
**Then** los inputs arrancan con los valores de `initial`; se llama a `updateActivity(externalId, body)` con el título nuevo y el resto igual

### IniciarSesion_camposVacios — error

**Given** la página de login sin datos
**When** el usuario toca “Ingresar”
**Then** aparecen los mensajes de campo obligatorio en email y contraseña; no se llama a `loginRequest`

### Registrarse_emailInvalido — error

**Given** la página de registro con email `vos@` y contraseña válida
**When** el usuario envía el formulario
**Then** debajo del email aparece “Ingresá un email válido, por ejemplo vos@ejemplo.com”; no se llama a `signupRequest`

### Registrarse_passwordCorta — error

**Given** email válido y contraseña `ab`
**When** el usuario envía el formulario
**Then** aparece un mensaje en el campo contraseña; no se llama a `signupRequest`

### Registrarse_nombreVisibleDerivado — happy

**Given** la página de registro
**When** el usuario escribe `ana@ejemplo.com` en email
**Then** el hint muestra “Tu nombre visible va a ser “ana”.”

### FormField_muestraError — happy

**Given** un `FormField` con `htmlFor="title"`, `hint="Ayuda"` y `error="Obligatorio"`
**When** se renderiza
**Then** se ve “Obligatorio” con `id="title-error"` y `role="alert"`; no se ve “Ayuda”

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/new`, `/activities/:externalId/edit`, `/login`, `/register` |
| Componentes | `CreateActivityPage`, `LoginPage`, `RegisterPage` con `useForm`; `FormField` con prop `error`; `LocationMapPicker` vía `Controller` |
| API consumida | Sin cambios: `POST /api/activities`, `PUT /api/activities/{externalId}`, `POST /api/auth/login`, `POST /api/auth/signup` — `Authorization: Bearer` donde ya aplica |
| Dependencia nueva | `react-hook-form` |
| Wireframe | `activity-create.html`, `login.html`, `register.html` (sin cambios visuales) |

Forma de los valores del alta (los nombres coinciden con el body):

```ts
type ActivityFormValues = {
  title: string
  description: string
  activityType: 'AIRE_LIBRE' | 'TECHADA' | 'MIXTA'
  scheduledAtLocal: string
  minParticipants: number
  maxParticipants: number
  location: LocationSelection | null
  maxRainProbability: number
  maxWindSpeed: number
  minTemperature: number
  maxTemperature: number
  warningAnticipation: string
  joinClosesHoursBefore: number
  leaveClosesHoursBefore: number
  votingClosesHoursBefore: number
  requiredQuorum: number
  maxDaysAfter: number
  allowedFrom: string
  allowedTo: string
}
```

## Modelo de datos (desnormalizado)

No toca colecciones.

## Dependencias

- **Features:** F-002, F-005, F-010, F-020
- **Pendientes arquitectura:** —

## Notas técnicas

- `useForm({ defaultValues, mode: 'onSubmit', reValidateMode: 'onChange' })`: el primer error aparece al enviar y, a partir de ahí, se corrige mientras el usuario escribe. Mostrar errores en cada tecla desde el inicio sería molesto en un formulario largo.
- Reglas cruzadas (quórum contra mín/máx, máx contra mín) con `validate` y `getValues`. Mín y máx declaran `deps` sobre los campos que dependen de ellos, así el error del quórum no queda viejo cuando cambian.
- Con `valueAsNumber`, un input numérico vacío llega como `NaN`; las reglas numéricas lo tratan como “Completá este campo.”.
- `scheduledAt` se sigue convirtiendo con `localDateTimeToIso` en el submit; el formulario guarda el valor local del `datetime-local`.
- Edición: `EditActivityPage` ya monta `CreateActivityPage` con `key={externalId}`, así que alcanza con `defaultValues` calculados de `initial`; no hace falta `reset`.
- Los `<form>` llevan `noValidate`: así el navegador no frena el submit antes que react-hook-form y el mensaje del campo siempre aparece. Los atributos `required`, `min` y `max` quedan en los inputs porque los lectores de pantalla anuncian el campo obligatorio y los pickers de fecha y número los usan. `minLength` y `pattern` se sacaron: solo validaban, y esa regla ahora vive en `register`.
- `fieldErrorProps(htmlFor, error)` (`src/lib/form.ts`) arma `aria-invalid` y `aria-describedby` hacia el `id` que pinta `FormField`.
- En registro se usa `useWatch` y no `watch`: oxlint marca `watch` como incompatible con el memoizado del React Compiler.
- Implementación: React 19 pasa `ref` como prop, y `Input`, `Select`, `Textarea` y `PasswordInput` ya la reenvían con el spread de props; no hizo falta `forwardRef`.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-01–04 | `/activities/new`, `/activities/:externalId/edit` (`activity-create.html`) |
| — | `/login`, `/register` (`login.html`, `register.html`) |
| Devolución del profesor | FED-034 |
