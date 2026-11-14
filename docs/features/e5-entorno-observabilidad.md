# Feature: Entorno local de observabilidad reproducible

- **ID:** F-034
- **Entrega:** 5
- **Estado:** Done
- **Casos de uso:** `IniciarEntornoObservable`, `ConsultarTelemetria` (TP5, US-1 y US-2)
- **ADR relacionados:** ADR-010, ADR-011, ADR-018, ADR-025, ADR-045, ADR-051

## Descripción

Extender el entorno local de PlanCast con OpenTelemetry Collector, Prometheus, Grafana y Jaeger. La aplicación envía trazas y métricas al Collector por OTLP; este exporta trazas a Jaeger y expone métricas para el scrape de Prometheus. Grafana consulta Prometheus. Fuente: consigna TP5, pp. 3–4.

## Alcance

### Incluye
- Entorno en `deploy/compose.local.yml`, con configuraciones en `deploy/observability/`.
- Un comando desde la raíz que levante SPA/Nginx, API, Mongo y los cuatro componentes, con prerrequisitos y variables documentados en el README.
- Configuración versionada, imágenes con versiones fijas y provisioning de datasource de Grafana. F-038 incorpora el dashboard.
- Smoke test de una traza y una métrica reales emitidas por la API, consultables en Jaeger y Grafana.
- Ruta de exportación desde el navegador, documentación de puertos, persistencia, retención, apagado y reinicio.

### No incluye
- Desplegar observabilidad en Azure, recolectar logs ni instrumentar todos los casos de uso.
- Usar `/api/admin/statistics` o un scrape directo de Actuator en reemplazo del pipeline OTLP requerido.

## Decisiones de instrumentación

Aplicar ADR-051:

1. Java agent de OpenTelemetry para HTTP/Mongo, API Java para instrumentos manuales y un único SDK provisto por el agente; SDK web para la interacción de búsqueda. Verificar compatibilidad con Java 21/Spring Boot 4.1.1 y el driver real. Si una instrumentación automática no funciona, documentar el reemplazo manual.
2. OTLP HTTP/protobuf; API → `otel-collector:4318`; navegador → proxy Nginx del mismo origen `/otel/v1/traces` → Collector `/v1/traces`. El proxy solo existe en el Compose local, sin pasar por Spring Security. No enviar JWT de la aplicación al exportador.
3. Recursos `service.name=plancast-api` y `plancast-web`, `deployment.environment.name=local`, versión del servicio; propagación W3C `traceparent`/`tracestate`, sin baggage con información personal. Muestreo parent-based con raíces locales al 100 % para la demostración, configurable y registrado en las pruebas.
4. Mostrar en los logs `request_id` (UUID de F-025, clave MDC `traceId`) y `trace_id` (contexto OpenTelemetry que el agente agrega a Logback). El header `X-Trace-Id` sigue devolviendo el UUID. Si falta contexto, el campo correspondiente muestra `-`.

La prueba inicial utiliza una traza HTTP y una métrica automática del agente.

## Criterios de aceptación

- [x] Un checkout con el frontend hermano o `FRONTEND_CONTEXT`, Docker y variables documentadas levanta el entorno completo con un comando.
- [x] Collector recibe ambas señales por OTLP, Jaeger muestra una traza real y Grafana muestra una métrica real de la API vía Prometheus.
- [x] El access log de una búsqueda instrumentada muestra un `request_id` igual al header `X-Trace-Id` y un `trace_id` igual al de la traza exportada a Jaeger. Con el agente deshabilitado, se conserva el UUID y `trace_id` muestra `-`.
- [x] Las versiones de imágenes/agente, configs, datasource y opciones de muestreo/exportación están versionadas.
- [x] El proxy local acepta un envío OTLP de prueba desde el mismo origen, sin credenciales de la aplicación. F-036 verifica el envío desde el SDK web y la ausencia de recursión.
- [x] Los puertos de las herramientas se publican solo en loopback; el endpoint OTLP de API usa la red Docker, no `localhost` del contenedor.
- [x] Una caída del Collector no impide buscar: exportación asíncrona con colas acotadas y descarte documentado.
- [x] El Compose local incluye observabilidad y el de nube mantiene su configuración independiente; se documentan recursos, volúmenes y retención efectiva de cada señal.

## Backend (Java 21 / Spring Boot)

- **Endpoints:** reutiliza F-006; health conserva su contrato.
- **Auth:** JWT existente, sin cambios de claims ni autorización.
- **Capa:** infraestructura/configuración de despliegue; no dependencias OTel en dominio.
- **Puertos:** sin puertos de negocio nuevos. **Scheduler:** no. **Colecciones:** ninguna nueva.

## Contratos API

Sin endpoints HTTP de negocio nuevos; reutiliza contratos de F-006. La ruta propuesta `POST /otel/v1/traces` es un proxy de transporte OTLP, no una API JSON de PlanCast: body protobuf y respuesta/errores OTLP del Collector, sin Bearer y disponible solo en el entorno local. No abrir `/api/**` ni `/actuator/**` para exportar.

## Casos de uso (Given / When / Then)

### Entorno_completo — happy
**Given** Docker, ambos repos y variables preparadas según README
**When** se ejecuta el comando único desde la raíz
**Then** los siete servicios quedan operativos y se puede entrar a la SPA, Grafana y Jaeger usando las URLs documentadas.

### Senales_reales — happy
**Given** entorno E5 y la instrumentación inicial de API habilitada
**When** se realiza una búsqueda autenticada y transcurre el intervalo de exportación y scrape documentado
**Then** Jaeger permite encontrar la traza y Grafana consultar una métrica emitida por la API.

### Collector_caido — error
**Given** la API operativa y el Collector detenido
**When** se busca una actividad
**Then** se mantiene el contrato funcional de F-006 y las colas de telemetría permanecen acotadas.

### Entorno_nube — happy
**Given** el Compose de nube
**When** se inicia la aplicación
**Then** sigue funcionando sin requerir los servicios de observabilidad ni configurar exportación web.

## Frontend (React / Vite / shadcn)

Repo `tadc-2026-frontend`: configuración de build de telemetría y proxy Nginx local. No hay pantalla nueva; instrumentación en F-036. Documentar que las variables Vite se aplican al construir la imagen, no al arrancarla.

## Modelo de datos (desnormalizado)

Sin cambios al DER. Telemetría en Jaeger/Prometheus, separada de las colecciones de negocio y de los contadores históricos de F-021/F-032.

## Dependencias

- **Features:** F-016. Verificar ambas señales automáticas antes de iniciar F-035 y F-037.
- **Pendientes arquitectura:** ninguno para esta feature.

## Notas técnicas

Verificación local: los siete servicios arrancaron con `up --wait`. Una búsqueda autenticada devolvió 200, produjo spans HTTP y MongoDB en Jaeger y una métrica consultable por el datasource de Grafana. El log coincidió con el header y con la traza. Se comprobó también el proxy OTLP, una búsqueda con el Collector detenido y la correlación de logs en una API temporal sin agente. Se validó la configuración del Compose local y de nube; el Dockerfile conserva como destino predeterminado la imagen sin agente.

Guía oficial de referencia: [agente Java](https://opentelemetry.io/docs/zero-code/java/agent/), [bibliotecas soportadas](https://opentelemetry.io/docs/zero-code/java/agent/supported-libraries/), [SDK web](https://opentelemetry.io/docs/languages/js/getting-started/browser/). Fijar las versiones compatibles durante la implementación, sin usar `latest`. No crear un segundo SDK Java ni duplicar exportación con Micrometer.

## Trazabilidad

- TP5 técnico, pp. 3–4 → Compose local y pipeline de señales.
- TP5 entregables, pp. 6–7 → README con comando y accesos.
