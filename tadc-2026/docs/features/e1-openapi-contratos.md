# Feature: OpenAPI y contratos REST

- **ID:** F-004
- **Entrega:** 1
- **Estado:** lista
- **Casos de uso:** *(documentación API — §9 arquitecture)*
- **ADR relacionados:** ADR-008, ADR-014, ADR-015

## Descripción

Documentar contratos REST de entrega 1 con OpenAPI 3: auth (login/registro), actividades, participantes, clima bajo demanda. Esquemas con `external_id` en respuestas; seguridad `bearerAuth` JWT con claim `admin`.

## Alcance

### Incluye
- `openapi.yaml` (o generado vía springdoc) versionado en repo
- Schemas: User (sin exponer manipulación de `admin` en register), Activity, Participant, WeatherForecast, Error
- Security scheme JWT Bearer; documentar claim `admin`
- Rutas públicas marcadas: `/auth/login`, `/auth/register`, `/activities/{external_id}/join` (GET preview)
- Swagger UI en dev (opcional, deshabilitable en prod)

### No incluye
- Endpoint para cambiar `admin`
- Endpoints de votaciones/notificaciones/admin completos (E2/E3)

## Criterios de aceptación

- [ ] OpenAPI describe todos los endpoints implementados en E1 (F-002, F-005–F-008)
- [ ] Schema RegisterUser no incluye campo `admin`
- [ ] Respuestas JWT documentan claim `admin` booleano
- [ ] Errores 4xx/5xx con cuerpo consistente (`code`, `message`)
- [ ] CI o build valida que OpenAPI es sintácticamente válido

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | documentación de todos los de E1 |
| Auth | `bearerAuth` en OpenAPI |
| Capa | api (anotaciones) + artefacto `openapi.yaml` |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | Cliente HTTP tipado manual o openapi-typescript *(opcional E2)* |
| API consumida | contratos de E1 |

## Modelo de datos (desnormalizado)

Schemas reflejan campos embebidos de Activity (reglas climáticas, política, `participants[]`). User incluye `admin` solo en respuestas internas/token, no en body de registro.

## Dependencias

- **Features:** F-001; actualizar al cerrar F-005–F-008
- **Pendientes arquitectura:** —

## Notas técnicas

- Mantener sincronizado con `arquitecture.md` §9.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| — | — |
