# Uso de IA en PlanCast

## 1. Herramientas

| Herramienta | Uso |
|-------------|-----|
| **Cursor** (modo agente) | Herramienta principal: redacción de documentación, implementación de features, tests y revisiones de código. |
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

> A completar a medida que se implemente. La consigna pide una descripción clara y honesta del uso (herramientas, de qué forma y para qué tareas) y del criterio con que se validaron los resultados, no una lista de prompts.

| Tarea | Herramienta | Cómo se usó | Cómo lo validó el grupo |
|-------|-------------|-------------|-------------------------|
| Documentación de arquitectura y features de la entrega | Claude Code | Lectura de la consigna y del código del recorrido de búsqueda; borradores de ADR-051 a ADR-056 y de F-034 a F-039, con las decisiones abiertas como alternativas | Pendiente: revisión del grupo y cierre de ADR-052, ADR-053 y ADR-056 |
| Configuración del Collector, Prometheus, Grafana y Jaeger | | | |
| Instrumentación del backend y del front | | | |
| Consultas PromQL del dashboard | | | |
| Análisis de los resultados de carga | | | |
