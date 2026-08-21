# Feature: Consultar pronóstico bajo demanda

- **ID:** F-008
- **Entrega:** 1
- **Estado:** lista
- **Casos de uso:** `ConsultarPronosticoActividad` (HU-07)
- **ADR relacionados:** ADR-005, ADR-001

## Descripción

Exponer clima actual/pronóstico para una actividad vía puerto de clima. En E1: adaptador stub o Open-Meteo con caché en memoria simple. Evaluar reglas embebidas y devolver veredicto (aceptable / desfavorable / no consultable).

## Alcance

### Incluye
- `GET /api/activities/{external_id}/weather` — JWT
- Puerto `WeatherProvider` + DTO normalizado (lluvia, temp, viento)
- `WeatherEvaluator` en dominio (sin HTTP)
- Caché en memoria por clave provisional *(detalle TTL pendiente §10)*
- Opcional: persistir `WeatherObservation` en consulta bajo demanda

### No incluye
- Monitor periódico (F-013)
- Elección definitiva proveedor/caché *(§10)*
- Geocodificación producción *(stub si falta lat/lon)*

## Criterios de aceptación

- [ ] Endpoint devuelve pronóstico normalizado para `scheduled_at` de la actividad
- [ ] Incluye evaluación contra reglas embebidas (dentro/fuera de umbral)
- [ ] Proveedor caído → 503 o 200 con `status: UNAVAILABLE` sin tumbar otras APIs
- [ ] Dominio testeable con pronóstico fake sin red
- [ ] Segunda consulta idéntica usa caché *(contador/mock en test)*

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | `GET /api/activities/{external_id}/weather` |
| Auth | JWT |
| Capa | domain (WeatherEvaluator), application, infra (OpenMeteoAdapter stub, InMemoryWeatherCache) |
| Puertos | `WeatherProvider`, `WeatherCache`, `WeatherObservationRepository` |
| Scheduler | no |
| Colección(es) | `activities` (lectura reglas), `weather_observations` (opcional append) |

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | `/activities/:externalId` — sección pronóstico |
| Componentes | `WeatherPanel`, badges aceptable/desfavorable, estado no disponible |
| API consumida | `GET .../weather` |

### Pendiente UI (wireframe)
- Badges de veredicto (aceptable / desfavorable)
- Mock / UI de `status: UNAVAILABLE` cuando el proveedor falla

## Modelo de datos (desnormalizado)

Lee reglas de `activities`; escribe bitácora en `weather_observations` si se implementa en E1.

## Dependencias

- **Features:** F-005, F-003
- **Pendientes arquitectura:** proveedor clima, estrategia caché geográfica, TTL (§10)

## Notas técnicas

- Wireframe parcial: bloque pronóstico en `activity-detail.html` (valores + hint; faltan badges/UNAVAILABLE).
- Combo sugerido §10: Open-Meteo + caché celda proveedor — no cerrar en código hasta ADR.
- Degradación graceful requisito arquitectónico §8.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| HU-07 | `activity-detail.html` |
