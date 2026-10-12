# Feature: Retención de observaciones de clima

- **ID:** F-021
- **Entrega:** 3
- **Estado:** Done
- **Casos de uso:** `RetenerObservacionesClima` (sostiene HU-14)
- **ADR relacionados:** ADR-020, ADR-028, ADR-046

## Descripción

Cada consulta de pronóstico deja de acumular `weatherObservations` para siempre. Mongo borra el documento a los 90 días de `fetchedAt`. El total que ve el admin no sale de contar la colección: al guardar una observación se incrementa `weatherUsageCounters`, y ese número no baja cuando el documento vence.

La caché de pronóstico de 1 h (ADR-020) no cambia.

## Alcance

### Incluye
- Índice TTL de Mongo sobre `weatherObservations.fetchedAt`, a partir de `plancast.weather.observation-retention` (default `90d`)
- Documento único `weatherUsageCounters` (`total` y `bySource`), incrementado en el mismo camino que persiste la observación (consulta bajo demanda y monitor)
- `GET /api/admin/statistics` lee el contador. Los campos de la respuesta de F-017 no cambian de nombre ni de forma
- `weatherObservationsCached` = `total` − suma de `OPEN_METEO`, `OPENWEATHERMAP` y `VISUALCROSSING`

### No incluye
- Borrar a mano con un `@Scheduled`
- Cambiar la caché geohash / TTL 1 h del pronóstico (ADR-020)
- Reconstruir el contador a partir de observaciones viejas ya guardadas antes de esta feature
- UI nueva

## Criterios de aceptación

- [x] Al persistir una observación, `weatherUsageCounters.total` sube 1 y `bySource` del `source` de esa observación sube 1
- [x] Consulta de detalle y ciclo del monitor incrementan el mismo contador
- [x] Existe el índice TTL sobre `fetchedAt` con el plazo configurado (default 90 días)
- [x] Con el documento de observación ya borrado y el contador intacto, `GET /api/admin/statistics` sigue devolviendo el total acumulado
- [x] `weatherObservationsCached` y `weatherByProvider` salen del contador, no de `count()` sobre `weatherObservations`
- [x] `plancast.weather.observation-retention` cambia el `expireAfterSeconds` del índice

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | Sin endpoints HTTP nuevos. Reutiliza `GET /api/admin/statistics` (F-017) |
| Auth | La de F-017 en ese GET |
| Capa | application (incremento al guardar la observación; estadísticas leen el contador), infra (índice TTL, documento `weatherUsageCounters`) |
| Puertos | `WeatherObservationRepository` (el `save` incrementa el contador), lectura del contador para `AdminStatisticsService` |
| Scheduler | no — la expiración la hace el índice TTL de Mongo |
| Colección(es) | `weatherObservations` (`fetchedAt`), `weatherUsageCounters` |

## Contratos API

Sin endpoints HTTP nuevos. Reutiliza el contrato de F-017.

### `GET /api/admin/statistics`

| | |
|--|--|
| **JWT** | sí — `role: ADMIN` en base, igual que F-017 |
| **Request** | sin query ni body |
| **Response 200** | mismo JSON que F-017. `weatherObservationsTotal`, `weatherObservationsCached` y `weatherByProvider` salen de `weatherUsageCounters` |
| **Errores** | los de F-017 |

## Casos de uso (Given / When / Then)

### PersistirObservacion_incrementaContador — happy

**Given** `weatherUsageCounters.total` = N y `bySource.OPEN_METEO` = M
**When** se persiste una observación con `source: OPEN_METEO` (detalle o monitor)
**Then** `total` = N + 1 y `bySource.OPEN_METEO` = M + 1; el documento está en `weatherObservations`

### PodaObservacion_noBajaEstadistica — happy

**Given** una observación persistida que ya incrementó el contador; ese documento después se elimina (TTL o borrado equivalente en el test) y el contador no se toca
**When** `GET /api/admin/statistics` con JWT de un `ADMIN`
**Then** 200; `weatherObservationsTotal` sigue en el valor acumulado, no en la cantidad de documentos que quedan

### Estadisticas_leenContador — happy

**Given** contador con `total` 10, `OPEN_METEO` 6, `OPENWEATHERMAP` 2, `VISUALCROSSING` 1 y el resto en `CACHE`; la colección `weatherObservations` tiene otra cantidad de documentos
**When** `GET /api/admin/statistics` con JWT de un `ADMIN`
**Then** 200; `weatherObservationsTotal` = 10; `weatherByProvider` trae 6, 2 y 1; `weatherObservationsCached` = 1

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — La pantalla `/admin` sigue mostrando los mismos números (F-017, FED-030) |
| API consumida | `GET /api/admin/statistics` — sin cambio de forma |

## Modelo de datos (desnormalizado)

- `weatherObservations`: índice TTL sobre `fetchedAt` (ADR-046).
- `weatherUsageCounters`: un documento, `total` y `bySource`. No se expone en la API. No baja cuando vence una observación.

## Dependencias

- **Features:** F-008, F-011, F-012, F-017
- **Pendientes arquitectura:** — (cerrado en ADR-046)

## Notas técnicas

- El incremento vive en el `save` del repositorio para que detalle y monitor no lo olviden cada uno por su lado.
- Implementación: observación y contador se guardan en una misma transacción de Mongo (reintento ante `WriteConflict`). Requiere replica set: Atlas en prod; los compose locales y Testcontainers levantan un nodo único con `--replSet`.
- El test de poda no espera 90 días: borra el documento (o usa un retention de test corto) y afirma que el GET no acompañó esa baja.
- Los documentos ya guardados antes de desplegar esta feature no se suman al contador. El total pasa a ser “desde este cambio”.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-14 | `/admin` — los números de clima no bajan al vencer observaciones |
