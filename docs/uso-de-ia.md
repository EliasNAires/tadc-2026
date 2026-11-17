# Uso de IA en PlanCast

## 1. Herramientas

| Herramienta | Uso |
|-------------|-----|
| **Cursor y Codex** (modo agente) | Asistencia en documentación, implementación de features, tests y revisión de código. |
| **Skills propias** (`.claude/skills/`) | Cuatro instrucciones versionadas que fijan cómo trabaja el agente en cada etapa (ver §2). Compatibles con Cursor y Claude Code. |

## 2. Flujo de trabajo

El trabajo con IA se organizó en cuatro etapas, cada una con su skill. La salida de cada etapa queda en un archivo del repo (ADR, FED o feature) y es lo que el grupo revisa antes de pasar a la siguiente:

1. **`/architecture-designer`**: a partir de la consigna, propone arquitectura, DER y ADRs → `docs/arquitecture/`.
2. **`/frontend-designer`**: brandbook, pantallas HTML y FEDs → `docs/frontend/`.
3. **`/features-writer`**: backlog técnico con alcance, contratos API y criterios de aceptación → `docs/features/`.
4. **`/features-implementer`**: implementa **una** feature por vez y actualiza su estado (`lista` → `en progreso` → `hecha`).

La skill de implementación está escrita para frenar al agente ante decisiones que no le corresponden: si una dependencia no está hecha, si hay pendientes de arquitectura o si el alcance de UI no coincide con el wireframe, **tiene que preguntar** ("No rellenar huecos con lo típico. Una pregunta concreta > una suposición"). Tampoco commitea salvo pedido explícito: cada commit pasa por una persona.

## 3. Tareas delegadas a la IA

| Área | Qué hizo la IA | Qué hizo el grupo |
|------|----------------|-------------------|
| Arquitectura | Borradores de arquitectura, DER (alternativas normalizada y desnormalizada), ADRs y catálogo de errores. | Elegir entre alternativas y cerrar las decisiones abiertas (§5). |
| Especificación | Redacción de features con contratos API y Given/When/Then. | Detectar y corregir inconsistencias entre features, frontend y catálogo de errores. |
| Backend | Implementación de endpoints, servicios, adaptadores Mongo, jobs `@Scheduled` y bot de Telegram. | Revisar cada cambio, pedir ajustes de diseño y decidir qué se commitea. |
| Tests | Tests de integración por feature y tests multihilo de concurrencia. | Definir qué escenarios de carrera cubrir y verificar que los tests fallen sin la corrección. |
| Documentación API | Anotaciones OpenAPI (`@Schema`, respuestas de error) en controllers y DTOs. | Revisar contra los contratos de cada feature. |
| Frontend | Pantallas React a partir de los FEDs. | Revisión funcional de F-010 (§4). |
| Despliegue | Compose de producción, Nginx, guías de nube. | Elegir el proveedor y operar la VM real. |

## 4. Dónde estuvimos en el medio

La IA no trabajó de punta a punta sola: el grupo intervino en estos momentos del proceso:

- **Decisiones de negocio**: cuando la documentación generada dejaba reglas abiertas o ambiguas, las resolvió el grupo y quedaron registradas como ADRs.
- **Revisión entre etapas**: antes de pasar de arquitectura a features y de features a código, el grupo revisó la salida de cada skill y corrigió inconsistencias entre documentos (features, pantallas, catálogo de errores).
- **Revisión de código**: cada cambio generado se revisó antes de commitearse; cuando el diseño propuesto no convencía, el grupo pidió rehacerlo con otro enfoque.
- **Revisión funcional**: las features terminadas se probaron y los hallazgos quedaron registrados en el archivo de cada feature, marcando qué se corrigió y qué quedó abierto.
- **Devoluciones de la cátedra**: las observaciones de cada entrega las analizó el grupo, que definió cómo resolverlas antes de delegar la implementación.
- **Verificación de bugs**: los reportes de errores se confirmaron contra el código y el historial antes de actuar; los que no se reproducían se descartaron sin tocar código, y en los arreglos se comprobó que los tests fallaran sin la corrección.

## 5. Decisiones tomadas por el grupo

La IA propuso alternativas y sus pros y contras; la elección final quedó siempre en manos del grupo y se registró como ADR en `docs/arquitecture/arquitecture_decisions.md`. Las decisiones que tomó el grupo abarcan:

- **Criterio ante fuentes contradictorias**: qué documento de la consigna prevalece cuando no coinciden.
- **Stack tecnológico**: lenguaje, framework, versiones y herramientas de build.
- **Persistencia**: motor de base de datos y forma del modelo de datos.
- **Reglas de negocio**: comportamiento del dominio que la consigna no fija (resolución de votaciones, plazos, validaciones).
- **Seguridad**: esquema de autenticación y manejo de secretos.
- **Concurrencia y resiliencia**: cómo se ejecutan los procesos en segundo plano y cómo se protegen los datos ante accesos simultáneos.
- **Infraestructura**: proveedor de nube y forma de despliegue.

## 6. Responsabilidad

Todo lo entregado es responsabilidad del grupo: cada integrante debe poder explicar el diseño y el código, se haya generado con IA o no.

## 7. Entrega 5 — Observabilidad

> La consigna pide una descripción clara y honesta del uso (herramientas, de qué forma y para qué tareas) y del criterio con que se validaron los resultados, no una lista de prompts.

El criterio general en esta entrega fue el mismo que en las anteriores: la IA acompañó la preparación de los experimentos y la lectura de los resultados, pero **ninguna conclusión se dio por buena sin una medición que la respaldara**. Cuando una interpretación no cerraba —el caso de la métrica de base de datos contra los spans— se fue al código a verificar qué medía cada instrumento en lugar de elegir la explicación más cómoda. Las limitaciones de lo que se puede afirmar con estos datos están escritas explícitamente en el análisis.

| Tarea | Herramienta | Cómo se usó | Cómo lo validó el grupo |
|-------|-------------|-------------|-------------------------|
| Documentación de arquitectura y features de la entrega | Claude Code | Lectura de la consigna y del código del recorrido de búsqueda. Borradores de ADR-051 a ADR-056 y de F-034 a F-039, con las decisiones abiertas (mecanismo de instrumentación, armado del Compose, nombres) como alternativas con pros y contras. También señaló el problema de la búsqueda (trae todo de Mongo y pagina en memoria) como hipótesis a medir, no a corregir | El grupo eligió entre las alternativas al implementar: el agente Java y el Compose con el legacy en un profile. Las decisiones quedaron consolidadas en ADR-057 y ADR-058, que reemplazan a ADR-052 a ADR-056. La hipótesis de la búsqueda se confirmó con la carga de F-039 |
| Configuración del Collector, Prometheus, Grafana y Jaeger | | | |
| Instrumentación del backend y del front | | | |
| Tests y verificación de la instrumentación (F-035, F-036, F-037) | Claude Code (y la extensión Claude in Chrome para la prueba en el navegador) | Tests de telemetría sin agente ni Collector: SDK de OpenTelemetry en memoria en el backend, con un fallo real de Mongo provocado con el failpoint `failCommand` limitado al `find` de `activities`, y exportador en memoria en el front. Verificación con el stack local consultando las APIs de Jaeger y Prometheus, y prueba manual guiada en Chrome. Revisión de los propios commits, que detectó el costo de crear instrumentos en cada request | Cada test nuevo se hizo fallar a propósito rompiendo el código que prueba (prueba de mutación) antes de darlo por bueno. Los tests encontraron dos bugs del front, que se corrigieron: el span de la búsqueda no se cerraba al cancelar, y cambiar de filtro no abortaba la request anterior. Los criterios que no se pueden automatizar sin el agente, como el parentesco de spans, quedaron como verificación manual en Jaeger y así se documentaron |
| Consultas PromQL del dashboard | | | |
| Validación del dashboard con tráfico exitoso y fallido | Claude (Cowork) | Diseño de la comprobación: qué debía mostrar cada panel en cada escenario, incluido el caso sin datos. La IA leyó las capturas y señaló que «Búsquedas completadas por segundo» mostraba «No data» en lugar de 0 | Se reprodujo el caso a propósito con el interruptor de falla y se verificó la causa en el código: un instrumento OTel que nunca registra un valor no se exporta, así que Prometheus no tiene la serie |
| Dataset sintético y escenarios de carga | Claude (Cowork) | Escritura de `deploy/seed/search-dataset.js` —clonar una actividad existente en vez de construir el documento a mano, para no depender de conocer el mapeo de Spring Data— y agregado de la fase de calentamiento y las ventanas UTC al script de k6 | Se corrió la siembra y se contrastó el conteo y la distribución contra la base; los escenarios se ejecutaron de corrido y sus resultados se contrastaron con el dashboard y con las trazas |
| Análisis de los resultados de carga | Claude (Cowork) | Desarme de las trazas por fases a partir de los JSON exportados, cálculo de los factores de crecimiento y redacción del análisis. El aporte principal fue notar que la métrica de base de datos y los spans del driver miden fronteras distintas, y que la diferencia aísla el costo de deserializar 502 documentos | El grupo verificó la frontera de la métrica leyendo `SearchMetrics` y `MongoActivityRepository`: `plancast.search.db.duration` envuelve `mongoTemplate.find`, que incluye la deserialización, mientras los spans los emite el driver sólo para los comandos de red. El sobre-fetch se confirmó con dos señales independientes (`result_count` y el span `getMore`) y con la ausencia de `limit`/`skip` en el código |
