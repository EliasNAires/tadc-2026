# Feature: Prettier en el frontend

- **ID:** F-023
- **Entrega:** 3
- **Estado:** Done
- **Casos de uso:** `FormatearCodigoFrontend` (devolución del profesor)
- **ADR relacionados:** ADR-010; FED-033

## Descripción

El repo `tadc-2026-frontend` tiene Prettier con una config versionada y scripts para formatear y verificar el formato. El formato deja de depender de lo que tenga configurado cada editor. oxlint sigue siendo el linter; Prettier solo formatea.

## Alcance

### Incluye
- Dependencia de desarrollo `prettier`
- `.prettierrc.json` con el estilo que ya usa el código: comillas simples, sin punto y coma, comas finales, 2 espacios
- `.prettierignore` (`dist`, `node_modules`, `package-lock.json`, `public`)
- Scripts `format` (escribe) y `format:check` (verifica) en `package.json`
- Una pasada de `npm run format` sobre `src/` en un commit separado, sin otros cambios
- Sección corta en el `README.md` del frontend con los dos comandos

### No incluye
- Cambiar reglas de oxlint ni reemplazarlo por ESLint
- Sacar o agregar `void` en los effects (FED-033: se mantiene como está)
- Hooks de pre-commit (husky, lint-staged)
- Pipeline de CI (el repo no tiene)
- Formatear el backend o los docs de `tadc-2026`

## Criterios de aceptación

- [x] `npm install` deja `prettier` como `devDependency` con versión fija en `package-lock.json`
- [x] `npm run format` formatea `src/` y los archivos de config del root sin errores
- [x] Después de la pasada, `npm run format:check` termina con exit code 0
- [x] Un archivo con comillas dobles o punto y coma hace fallar `npm run format:check`
- [x] `npm run lint`, `npm run build` y `npm run test:run` siguen pasando después de la pasada
- [x] La pasada de formato no cambia comportamiento: el commit solo toca espacios, comillas, punto y coma y saltos de línea

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | — |
| Auth | — |
| Capa | — |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Contratos API

Sin endpoints HTTP.

## Casos de uso (Given / When / Then)

### FormatCheck_codigoFormateado — happy

**Given** el repo después de correr `npm run format`
**When** se corre `npm run format:check`
**Then** termina con exit code 0 y no lista archivos

### FormatCheck_archivoSinFormato — error

**Given** un archivo en `src/` con `import x from "y";`
**When** se corre `npm run format:check`
**Then** termina con exit code distinto de 0 y lista ese archivo

### Format_corrigeEstilo — happy

**Given** el mismo archivo con `import x from "y";`
**When** se corre `npm run format`
**Then** el archivo queda con `import x from 'y'`

### Format_noRompeLintBuildTests — happy

**Given** el repo después de la pasada de formato
**When** se corren `npm run lint`, `npm run build` y `npm run test:run`
**Then** los tres terminan con exit code 0

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — Solo formato del código existente |
| API consumida | — |
| Archivos nuevos | `.prettierrc.json`, `.prettierignore` |
| Scripts | `"format": "prettier --write ."`, `"format:check": "prettier --check ."` |

Config propuesta:

```json
{
  "singleQuote": true,
  "semi": false,
  "trailingComma": "all",
  "tabWidth": 2,
  "printWidth": 100
}
```

## Modelo de datos (desnormalizado)

No toca colecciones.

## Dependencias

- **Features:** F-009
- **Pendientes arquitectura:** —

## Notas técnicas

- El código ya usa comillas simples y sin punto y coma; la config sigue ese estilo para que la pasada inicial sea chica. `printWidth` en 100 evita cortar en exceso los JSX con clases de Tailwind.
- La pasada de formato va en un commit propio para que el diff de la feature y el de formato se revisen por separado.
- Prettier y oxlint no chocan: oxlint no tiene reglas de estilo activas en `.oxlintrc.json`.
- Si alguien usa la extensión de Prettier en el editor, toma `.prettierrc.json` del repo.
- Implementación: `endOfLine: "auto"` porque con `core.autocrlf=true` la copia de trabajo en Windows queda en CRLF y `format:check` fallaba en todos los archivos; Git sigue guardando LF. `.prettierignore` suma `.claude` y `docs` para no formatear documentación.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | Sin pantalla. La devolución pidió un formateador estricto (FED-033) |
