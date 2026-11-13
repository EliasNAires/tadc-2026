# Feature: Stack de observabilidad en el Compose local

- **ID:** F-034
- **Entrega:** 5
- **Estado:** Draft
- **Casos de uso:** soporte de las historias 1, 2 y 3 de la Entrega 5 (seguir la búsqueda, dashboard, comparar escenarios)
- **ADR relacionados:** ADR-051, **ADR-053** (propuesta: armado del Compose), ADR-054, ADR-052 (variables de la API)

## Descripción

El entorno local suma OpenTelemetry Collector, Prometheus, Grafana y Jaeger, y arranca completo con un solo comando. El Collector recibe OTLP del front (por Nginx) y de la API, manda las trazas a Jaeger y expone las métricas para que Prometheus las scrapee. Grafana arranca con Prometheus como datasource y con el dashboard de F-038 ya cargados. Todas las configuraciones están versionadas, así que el entorno se reproduce en otra computadora sin pasos manuales.

## Alcance

### Incluye
- Servicios `otel-collector`, `prometheus`, `grafana` y `jaeger`, con imágenes de versión fija (sin `latest`).
- Configuraciones versionadas en `deploy/observability/`:
  - `otel-collector.yml`: receiver `otlp` (gRPC `:4317` y HTTP `:4318`), processor `batch`, exporter OTLP a Jaeger y exporter `prometheus` (puerto interno, por ejemplo `:8889`);
  - `prometheus.yml`: scrape del exporter del Collector;
  - `grafana/provisioning/datasources/` (Prometheus) y `grafana/provisioning/dashboards/` (proveedor que carga el JSON de F-038).
- Variables `OTEL_*` de la API (servicio, endpoint, protocolo), según ADR-052.
- Límites de CPU y memoria declarados para `api`, `mongo` y `nginx`, para documentar los recursos de la prueba de carga (F-039).
- El comando único que elija ADR-053, documentado en `README.md` y en `deploy/README.md`.
- Puertos publicados al host solo para las UIs: Grafana `:3000`, Jaeger `:16686` y, opcional, Prometheus `:9090`.

### No incluye
- Desplegar la observabilidad en la nube: no se toca `compose.prod.yml` ni `compose.azure.yml` (ADR-054).
- Recolectar logs (la consigna los deja afuera).
- Instrumentar la aplicación (F-035, F-036, F-037).
- Alertas de Grafana o Prometheus.

## Criterios de aceptación

- [ ] Con un clon limpio y `deploy/.env` creado desde `.env.example`, el comando único deja arriba la app, el Collector, Prometheus, Grafana y Jaeger, sin pasos manuales.
- [ ] El entorno no necesita la sesión de Google del legacy para levantar lo que usa la Entrega 5.
- [ ] Jaeger muestra al menos una traza de `plancast-api` y Prometheus tiene al menos una serie que llegó por el Collector. Es la primera verificación que recomienda la consigna.
- [ ] Grafana abre con el datasource Prometheus ya configurado y el dashboard de F-038 cargado, sin configurarlo a mano.
- [ ] El puerto OTLP del Collector y el exporter de métricas no se publican al host.
- [ ] Cada contenedor del recorrido declara su límite de CPU y memoria, y esos valores figuran en F-039.
- [ ] `docker compose ... down` y otro `up` vuelven al mismo estado. Los datos de Prometheus y Jaeger pueden perderse; las configuraciones no.

## Backend (Java 21 / Spring Boot)

| Elemento | Detalle |
|----------|---------|
| Endpoints | ninguno nuevo |
| Auth | — |
| Capa | infraestructura de despliegue |
| Puertos | — |
| Scheduler | no |
| Colección(es) | — |

## Contratos API

Sin endpoints HTTP nuevos.

## Casos de uso (Given / When / Then)

### Entorno_unComando — happy

**Given** un clon limpio de los dos repos y `deploy/.env` copiado de `.env.example`
**When** se corre el comando único de ADR-053
**Then** `docker compose ps` muestra `api`, `mongo`, `nginx`, `otel-collector`, `prometheus`, `grafana` y `jaeger` en ejecución

### Senales_lleganALasHerramientas — happy

**Given** el entorno arriba
**When** se hace un `GET /api/activities` autenticado
**Then** Jaeger lista el servicio `plancast-api` con esa traza, y en Prometheus la serie del histograma HTTP tiene al menos una observación

### Grafana_provisionado — happy

**Given** el entorno recién levantado
**When** se abre `http://localhost:3000`
**Then** el datasource Prometheus existe y el dashboard de F-038 aparece sin importarlo a mano

### Collector_noPublicado — error

**Given** el entorno arriba
**When** se intenta `curl http://localhost:4318/v1/traces` desde el host
**Then** la conexión se rechaza: el Collector solo se alcanza por la red interna o por `/otlp/` de Nginx

## Frontend (React / Vite / shadcn)

| Elemento | Detalle |
|----------|---------|
| Ruta(s) | — |
| Componentes | — |
| API consumida | — |

El `location /otlp/` de Nginx es parte de F-037.

## Modelo de datos (desnormalizado)

No cambia.

## Dependencias

- **Features:** F-016 (compose local), F-028 (el legacy, que según ADR-053 puede pasar a un profile).
- **Pendientes arquitectura:** **ADR-053** (qué archivo y qué comando) y **ADR-052** (qué variables recibe la API).

## Notas técnicas

- Primero hay que lograr que una métrica y una traza lleguen a Grafana y a Jaeger, y recién después instrumentar el recorrido completo, como recomienda la consigna.
- En Prometheus, los nombres de OTel cambian: puntos por guiones bajos y sufijo de unidad. F-038 los toma de lo que se vea en Prometheus.
- Si la opción de ADR-053 mueve el legacy a un profile, hay que actualizar la sección de la Entrega 4 del README y `deploy/README.md` § Proveedor legacy con `--profile legacy`.
- Los límites de recursos son valores iniciales y se ajustan según la máquina; lo importante es que no cambien entre los dos escenarios de F-039.

## Trazabilidad

| HU | Pantalla / flujo UI |
|----|---------------------|
| Entrega 5, requerimientos técnicos | `deploy/observability/`, comando único en `README.md` |
