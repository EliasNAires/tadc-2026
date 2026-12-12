# PlanCast — Backend

Backend de **PlanCast**, una aplicación para organizar actividades al aire libre con otras personas y decidir con el pronóstico si se pueden hacer. Si el clima deja de ser aceptable, el sistema avisa a los participantes, propone fechas alternativas y abre una votación para reprogramar, mantener o cancelar.

Es el trabajo práctico de **Técnicas Avanzadas de Construcción de Software (TACS)**, UTN FRBA, segundo cuatrimestre de 2026 (consigna *404 Sol not found*). El frontend (React + Vite) vive en un repositorio aparte, `tadc-2026-frontend`.

## Qué hace

- **Actividades:** alta, edición, búsqueda paginada con filtros, inscripción y baja de participantes, y "mis actividades".
- **Reglas de clima por actividad:** el organizador define qué condiciones son aceptables (lluvia, viento, temperatura) y con cuánta anticipación vigilarlas.
- **Monitor de clima:** un worker `@Scheduled` revisa el pronóstico cada 10 minutos y, si una actividad deja de cumplir sus reglas, genera alternativas y abre una votación.
- **Votaciones:** los participantes votan entre las alternativas; el cierre resuelve reprogramar, mantener o cancelar (con empate, cancela).
- **Notificaciones:** en la aplicación y por un **bot de Telegram** (webhook) que permite buscar actividades, sumarse y consultar el clima.
- **Administración:** métricas de uso de la plataforma y gestión del rol `ADMIN`.

## Puntos técnicos destacados

- **Arquitectura hexagonal:** dominio y casos de uso independientes de Spring; persistencia, clima, Telegram y seguridad entran como adaptadores de puertos (`domain/port`).
- **Proveedores de clima con failover:** Open-Meteo, OpenWeatherMap y Visual Crossing detrás de un mismo puerto, más un **proveedor legacy** inestable (un binario que se cuelga, responde JSON roto o se cae) que se integró con timeouts, reintentos con backoff y jitter, circuit breaker, rate limiting, caché y fallback ([ADR-049](docs/arquitecture/arquitecture_decisions.md)). En el despliegue corre en réplicas detrás de HAProxy con health checks ([ADR-050](docs/arquitecture/arquitecture_decisions.md)).
- **Observabilidad:** OpenTelemetry (trazas del backend y del navegador, métricas), Collector, Jaeger, Prometheus y un dashboard de Grafana versionado. Con pruebas de carga en k6 se encontró el techo de la búsqueda y se midió la mejora de paginar en MongoDB ([análisis](docs/evidencias/e5/analisis-busqueda.md)).
- **Diseño documentado:** más de 50 ADRs, catálogo normativo de errores de la API, modelo de datos y una especificación por feature con contratos y casos de prueba ([`docs/`](docs/)).
- **Calidad:** tests unitarios y de integración (MongoDB real con Testcontainers) y CI en GitHub Actions que corre los tests y publica la imagen en GHCR.

## Stack

| Capa | Tecnología |
|------|------------|
| Lenguaje y framework | Java 21 + Spring Boot 4 |
| Build | Maven (wrapper versionado) |
| Persistencia | MongoDB (documentos desnormalizados, índices y TTL) |
| Seguridad | JWT (`Authorization: Bearer`), roles `USER` y `ADMIN` |
| Workers | Spring `@Scheduled` |
| API docs | springdoc OpenAPI, en `/man/swagger` |
| Infraestructura | Docker Compose, Nginx, HAProxy |
| Observabilidad | OpenTelemetry, Jaeger, Prometheus, Grafana, k6 |
| Tests | JUnit, Spring Boot Test, Testcontainers |

## Arquitectura

```mermaid
graph LR
    SPA["SPA React<br/>(tadc-2026-frontend)"] --> NGINX["Nginx"]
    TG["Telegram"] -->|webhook| NGINX
    NGINX --> API["API Spring Boot<br/>+ workers @Scheduled"]
    API --> MONGO[("MongoDB")]
    API --> WX["Open-Meteo<br/>OpenWeatherMap<br/>Visual Crossing"]
    API --> LB["HAProxy"]
    LB --> LEG["Proveedor legacy<br/>(réplicas)"]
    API -. OTLP .-> OTEL["OTel Collector"]
    OTEL --> JAEGER["Jaeger"]
    OTEL --> PROM["Prometheus"] --> GRAFANA["Grafana"]
```

Arquitectura completa (actores, casos de uso, componentes y flujos): [`docs/arquitecture/arquitecture.md`](docs/arquitecture/arquitecture.md).

## Cómo correrlo

Requisitos: Java 21 y Docker.

**Solo la API**, con MongoDB levantado automáticamente por Spring Boot:

```bash
cd spring-boot-app
./mvnw spring-boot:run     # Windows: .\mvnw.cmd spring-boot:run
```

La API queda en `http://localhost:8080` y la documentación interactiva en `http://localhost:8080/man/swagger`.

**Tests** (los de integración usan Testcontainers, así que necesitan Docker):

```bash
cd spring-boot-app
./mvnw verify
```

**Stack completo** (SPA, Nginx, API, MongoDB y observabilidad). Necesita el repositorio del frontend clonado al lado de este:

```bash
cp deploy/.env.example deploy/.env
docker compose --env-file deploy/.env -f deploy/compose.local.yml up -d --build --wait
```

- Aplicación: `http://localhost`
- Grafana: `http://localhost:3000` (`admin` / `admin`)
- Jaeger: `http://localhost:16686`
- Prometheus: `http://localhost:9090`

Para cargar datos de ejemplo: [`scripts/README.md`](scripts/README.md). El proveedor legacy, el bot de Telegram y las pruebas de carga se explican en [`docs/entregas.md`](docs/entregas.md).

## Estructura

```
spring-boot-app/   API (api, application, domain, infrastructure) y tests
deploy/            Compose local y de producción, Nginx, HAProxy, observabilidad y pruebas k6
docs/              Arquitectura, ADRs, features, diseño de UI, evidencias y colecciones Postman
scripts/           Carga de datos de ejemplo
```

## Documentación

| Documento | Contenido |
|-----------|-----------|
| [`docs/arquitecture/arquitecture.md`](docs/arquitecture/arquitecture.md) | Arquitectura: actores, casos de uso, componentes y flujos |
| [`docs/arquitecture/arquitecture_decisions.md`](docs/arquitecture/arquitecture_decisions.md) | Decisiones de arquitectura (ADRs) |
| [`docs/arquitecture/data_model.md`](docs/arquitecture/data_model.md) | Modelo de datos |
| [`docs/arquitecture/error_catalog.md`](docs/arquitecture/error_catalog.md) | Catálogo de errores de la API |
| [`docs/features/`](docs/features/) | Especificación de cada feature, con contratos y casos de prueba |
| [`docs/frontend/`](docs/frontend/) | Brandbook, wireframes navegables y decisiones de UI |
| [`docs/entregas.md`](docs/entregas.md) | Proveedor legacy, bot de Telegram y observabilidad, entrega por entrega |
| [`docs/legacy-weather-provider.md`](docs/legacy-weather-provider.md) | Contrato y fallas del proveedor legacy |
| [`docs/evidencias/e5/`](docs/evidencias/e5/) | Pruebas de carga, trazas y validación del dashboard |
| [`docs/sources/`](docs/sources/) | Consignas de la cátedra |
| [`docs/uso-de-ia.md`](docs/uso-de-ia.md) | Cómo se usó IA en el desarrollo |

## Despliegue

Durante la cursada la aplicación corrió en una VM de Azure detrás de un túnel de Cloudflare, con MongoDB Atlas y deploy continuo desde GitHub Actions. La infraestructura se dio de baja al terminar el cuatrimestre; cómo estaba armada queda en [`deploy/README.md`](deploy/README.md) y en la [feature de despliegue](docs/features/e3-despliegue-nube.md).

## Equipo

Proyecto grupal de:

- [Elias Aires](https://github.com/EliasNAires)
- [Constanza Serra](https://github.com/ConstanzaSerra)
- [Ezequiel Litvak](https://github.com/ketzeLitvak)
- [Facundo Puig](https://github.com/FacundoPuig)
- [Ignacio Pereda Hernández](https://github.com/ignacioperedah)
- [Luciano Buceta](https://github.com/LucianoB01)
- [Tomás Ferreyra](https://github.com/TomasIFerreyra)
