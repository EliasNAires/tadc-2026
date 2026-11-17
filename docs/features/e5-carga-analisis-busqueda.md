# Feature: Pruebas locales y análisis de la búsqueda observable

- **ID:** F-039
- **Entrega:** 5
- **Estado:** Done
- **Casos de uso:** `CompararCargaBusqueda`, `DemostrarRecorridoFallido`, `FundamentarMejora` (TP5 US-1 y US-3)
- **ADR relacionados:** ADR-010, ADR-018, ADR-025, ADR-028, ADR-047, ADR-057, ADR-058

## Descripción

Ejecutar dos escenarios reproducibles sobre `GET /api/activities` en el entorno local, comparar métricas y trazas y fundamentar una mejora. Demostrar por separado el recorrido completo desde el navegador, tanto exitoso como fallido. Documentar resultados reales en README/Wiki, sin informe separado obligatorio. Fuente: TP5, pp. 5–7.

## Alcance

### Incluye
- Script k6 propuesto `deploy/k6/activity-search.js`, reutilizando la infraestructura de carga existente; `health.js` no cubre este recorrido y F-033 apunta al legacy.
- Preparación reproducible de usuario y datos sintéticos con tamaño, distribución, fecha de referencia e índices efectivos registrados.
- Parámetros de URL local, credenciales por entorno, duración, concurrencia, calentamiento y escenario. Login una vez en setup y búsqueda durante la ventana medida; no registrar JWT.
- Dos corridas con igual dataset, filtros, índices, heap, recursos de contenedores, muestreo, versiones y configuración; solo cambia la carga.
- Evidencias del dashboard, resumen k6 y trazas representativas, con inicio/fin UTC e identificación del escenario en el nombre del archivo, no en labels de alta cardinalidad.
- Guía de demo en navegador con query sin caché y fallo de búsqueda localizado, sin usar el UUID de logs como trace ID OTel.
- Actualización de README, `docs/uso-de-ia.md` y enlaces a evidencias versionadas.

### No incluye
- Carga contra Azure o servicios públicos, un RPS objetivo obligatorio, benchmarking del legacy ni implementación obligatoria de la mejora propuesta.
- Afirmar saturación a partir de una demora artificial o presentar diagnósticos sin mediciones.
- Crear el tag de entrega automáticamente durante la definición/implementación de la feature.

## Diseño de experimentos

Propuesta inicial configurable: 30 s de calentamiento excluidos del análisis y 3 min de medición por escenario; referencia con 1 VU y escenario alto con 10 VUs. Si no bastan para observar, ajustar la carga/duración a la máquina y registrar valores efectivos. La aceptación exige dos cargas diferentes sostenidas y comparables, no alcanzar esos números concretos.

Usar `GET /api/activities` con filtros y tamaño de página constantes. Verificar resultados y no solo status 200. No hacer login en cada iteración. Reiniciar/preparar ambos escenarios de la misma manera; registrar estado de cachés y calentamiento. Si k6 corre en Docker, usar el nombre del servicio, no `localhost` del propio contenedor.

La búsqueda actual no invoca clima: comprobar esa condición y aislar jobs de clima/Telegram durante ambas corridas mediante configuración local documentada. No someter proveedores reales a carga; si aparece una dependencia externa en el recorrido, usar stub local. Registrar la ubicación de k6 y la contención que comparte con Docker.

### Error y degradación controlados

Activar mediante configuración local el control de fallo en el adaptador de búsqueda, antes de invocar el driver. Registrar un span de fallo inyectado y devolver el 500 existente. La autenticación conserva su acceso a users. Este escenario no genera un span de comando Mongo ni una duración de find, porque la llamada no se ejecuta.

Si no se observa degradación con la carga disponible, incorporar opcionalmente una demora configurable solo local con valor por defecto cero. Documentar etapa, unidades, activación, desactivación y span propio, preservando la medición real de Mongo de F-037. Repetir la pareja de corridas con igual demora en ambas, cambiando únicamente la carga. Distinguir el experimento original del artificial; una latencia inducida no prueba saturación.

## Criterios de aceptación

- [x] README permite preparar datos y ejecutar referencia y mayor carga contra el stack local sin pasos tácitos.
- [x] Se documentan herramienta/versión, duración, VUs o tasa, solicitudes completadas, errores, filtros, volumen/distribución de datos, índices y recursos/límites efectivos de API, Mongo, Collector y generador.
- [x] Ambas corridas mantienen las mismas condiciones salvo carga y tienen inicio/fin UTC y calentamiento identificables en Grafana.
- [x] Comparación incluye throughput, porcentaje de fallos, p95 HTTP, éxitos de negocio/s y p95 Mongo, con misma ventana de cálculo y unidades; k6 complementa sin confundirse con latencia de servidor.
- [x] Capturas legibles y trazas reales representativas de referencia, carga alta y error permiten localizar etapas lentas/fallidas; registrar trace IDs OTel, nunca credenciales.
- [x] La demo web exhibe una única traza completa y una ejecución fallida; la carga HTTP directa no se presenta como evidencia del tramo navegador.
- [x] Se explica qué evidencia sostiene el diagnóstico, qué no permite concluir y una mejora concreta con un plan para verificar su efecto repitiendo la prueba.
- [x] Si se usa demora artificial, se documenta dónde está, cómo activar/desactivar y se diferencia de saturación observada.
- [x] README enlaza configs, dashboard, script, evidencias y uso real de IA; no se inventan resultados ni se marcan CA cumplidos antes de correr las pruebas.
- [x] Checklist de entrega documenta tag exacto `Entrega_05`, URL de repo/tag y plazo antes de las 19 h del día pactado; no inventa fecha que no figura en la consigna.

## Backend (Java 21 / Spring Boot)

- **Endpoints:** búsqueda F-006 y login F-002 para setup; sin endpoint de fallo público.
- **Auth:** JWT existente, nunca autenticación deshabilitada para carga.
- **Capa:** scripts/despliegue; hook de falla/demora local si corresponde, aislado de dominio y producción.
- **Puertos:** usa `ActivityRepository` existente. **Scheduler:** sin job nuevo; controlar ruido de jobs actuales igual en ambas corridas. **Colecciones:** datos sintéticos de `users` y `activities`.

## Contratos API

Reutiliza `POST /api/auth/login` de F-002 (email/password; token para setup) y `GET /api/activities` de F-006/F-035 (JWT, filtros opcionales y respuesta paginada). La inyección local mantiene 500 `INTERNAL_ERROR` genérico; no agrega parámetros de falla en URLs públicas. Los errores existentes de búsqueda 400/401 se conservan.

## Casos de uso (Given / When / Then)

### Carga_dosEscenarios — happy
**Given** dataset preparado, usuario válido, stack local y telemetría operativa
**When** se ejecutan referencia y mayor carga con iguales condiciones y calentamiento
**Then** ambas corridas tienen resultados k6, intervalos temporales y muestras suficientes en los cinco paneles para compararlas.

### Carga_configuracionInvalida — error
**Given** URL que no corresponde al entorno local autorizado o credenciales inválidas
**When** se inicia el script
**Then** aborta antes de generar carga sostenida, con diagnóstico sin imprimir credenciales; el host permitido se configura explícitamente para localhost o red Docker local.

### Demo_webYError — happy/error
**Given** navegador autenticado con query sin caché y entorno de demostración
**When** se busca con persistencia operativa y luego con fallo local de búsqueda activado
**Then** Jaeger muestra una traza web/backend/Mongo exitosa y otra con el span de fallo inyectado en el adaptador, la UI conserva su manejo de error y al desactivar la falla vuelve a funcionar.

### Analisis_conEvidencia — happy
**Given** dashboard y trazas representativas de las dos cargas
**When** se redacta el análisis
**Then** cada conclusión remite a mediciones/capturas, identifica etapa dominante, explicita límites y propone mejora con verificación reproducible.

### Analisis_sinDegradacionNatural — edge
**Given** la máquina no permite observar degradación natural
**When** se usa demora local configurable y se repite el par de corridas
**Then** se documentan configuración y etapa, se preservan las mediciones reales de Mongo y las conclusiones distinguen demora artificial de saturación.

## Frontend (React / Vite / shadcn)

Demo de Explorar `/` con F-036; no generar carga con múltiples navegadores. Registrar cómo se evita caché para la demo completa y cómo se interpretan los reintentos existentes.

## Modelo de datos (desnormalizado)

Dataset de prueba local en el DER vigente. No borrar o modificar datos de Atlas ni incorporar migraciones de negocio. Documentar fecha relativa/fija porque filtros y jobs dependen del tiempo.

## Dependencias

- **Features:** F-002, F-006, F-011, F-034, F-035, F-036, F-037, F-038.
- **Pendientes arquitectura:** ninguno para esta feature.

Cierre documental del 17/11/2026: criterios contrastados con README, consultas versionadas y evidencias de la serie del 16/11 en docs/evidencias/e5/. La demora artificial fue opcional y no se utilizó en esa serie. El checklist describe la publicación del tag como paso de entrega pendiente.

## Notas técnicas

Hipótesis inicial, no conclusión: hoy Mongo devuelve todas las coincidencias y la paginación se hace en memoria; medir antes de atribuirle el cuello de botella. Una posible mejora sería paginar en Mongo manteniendo el contrato, y se verificaría repitiendo el mismo dataset/carga y contrastando p95, errores y tramos de trazas. No sumar duraciones de spans anidados como si fueran etapas independientes ni confundir tiempo acumulado de spans con camino crítico.

## Trazabilidad

- TP5 US-1 → evidencia web exitosa y fallida.
- TP5 US-3 / carga y análisis, pp. 5–6 → dos escenarios, diagnóstico y mejora fundamentada.
- TP5 entregables e IA, pp. 2 y 6–7 → README/Wiki, capturas, trazas, uso de IA y tag `Entrega_05`.
