# Trazas de referencia con un usuario — F-039

Tomadas en el stack local, un solo usuario, sin carga concurrente. Sirven de punto de
partida del análisis: muestran el costo de la búsqueda **antes** de agregar concurrencia.

Entorno: Compose local (`deploy/compose.local.yml`), Jaeger en memoria, muestreo 1.0.
Fecha: 2026-11-16, hora local (UTC−3). API en Java 21.0.13 sobre WSL2.

Jaeger guarda las trazas en memoria y las pierde al reiniciar, así que están exportadas acá:

| Archivo | Traza |
|---------|-------|
| `actividades-get-inicial-bee8eadd535a741b027d26dd1fc0b188.json` | primera búsqueda tras levantar el stack |
| `actividades-segundo-get-ba95c226852b70ddca7b82d880e11f65.json` | búsqueda en régimen, 6 actividades |
| `get-502-actividades-3b0cd2d7275107cc239eae1612e0af16.json` | búsqueda en régimen, 506 actividades |

Se vuelven a abrir en Jaeger con **Upload** desde la pantalla de búsqueda.

## Calentamiento de la JVM

| Traza | Total | Backend | Mongo |
|-------|-------|---------|-------|
| Primera búsqueda tras levantar (`bee8ead`) | 442,7 ms | ~410 ms | 18,5 ms |
| Búsqueda siguiente (`ba95c22`) | 45,9 ms | 30,5 ms | 5,9 ms |

El primer pedido es ~10× más lento. No es un problema de la búsqueda: es compilación JIT,
inicialización de filtros y apertura del pool de conexiones. Justifica descartar los primeros
30 s de cada corrida de carga.

## Efecto del tamaño de la colección

Mismo recorrido, misma máquina, en régimen. Sólo cambia cuántas actividades hay en la base.

| Span | 6 actividades (`ba95c22`) | 506 actividades (`3b0cd2d`) | Factor |
|------|---------------------------|------------------------------|--------|
| `activities.search.ui` (navegador) | 45,9 ms | 87,2 ms | ×1,9 |
| `GET /api/activities` (backend) | 30,5 ms | 73,7 ms | ×2,4 |
| `activities.search` (span manual) | 14,2 ms | 63,1 ms | **×4,4** |
| `find plancast.activities` | 3,5 ms | 16,4 ms | ×4,7 |
| `getMore plancast.activities` | no aparece | 4,0 ms | — |
| `find plancast.users` | 2,4 ms | 1,25 ms | sin cambio |

## Lectura

1. **La consulta trae toda la colección, no la página.** Con 506 documentos aparece un span
   `getMore`, que el driver sólo emite cuando el resultado no entra en el primer lote de 101
   documentos. Con una consulta limitada a 20 ese span no existiría. Se corresponde con
   `MongoActivityRepository.findByCriteria`, que no aplica `limit` ni `skip`: el recorte de la
   página ocurre después, en memoria.

2. **La propia instrumentación lo declara.** El span `activities.search` lleva el atributo
   `plancast.search.result_count = 502`: la búsqueda procesó 502 resultados para devolver una
   página de 20.

3. **El costo dominante no es la base.** De los 63,1 ms del span de negocio, Mongo explica
   20,4 ms (`find` + `getMore`). Los ~42 ms restantes son el mapeo de 502 documentos a objetos
   de dominio, de los cuales 482 se descartan al paginar.

4. **No escala con la página sino con la colección.** La consulta por clave primaria
   (`find plancast.users`) no se movió al multiplicar por 80 el tamaño de `activities`.

5. **Ningún índice cubre la búsqueda.** Índices presentes: `_id_`, `externalId_1`,
   `participants.userId_1`. El filtro usa `status`, `activityType`, `locationName` (regex sin
   anclar, que no puede aprovechar índice) y un rango de `scheduledAt`, y ordena por
   `scheduledAt`: recorrido completo de la colección más ordenamiento en memoria.

## Verificaciones de higiene de la telemetría

- Los atributos de filtro son booleanos (`plancast.filter.*.present`), no el texto buscado:
  cardinalidad acotada, como exige el enunciado.
- En los JSON exportados no aparece ningún `url.query` ni `db.statement`, aunque la
  instrumentación automática los genera: los borra el Collector
  (`processors.attributes/redact`) antes de llegar a Jaeger.
- Todos los spans del backend comparten `thread.name = http-nio-8080-exec-8`: un único hilo de
  Tomcat atendió el pedido. Bajo carga, ese atributo permite ver cuántos hilos trabajan en
  paralelo y si se agota el pool.
- El span del frontend (`activities.search.ui`) no lleva atributos propios. No incumple nada
  porque el detalle está en el span del backend de la misma traza, pero un análisis hecho sólo
  desde el navegador no tendría ni el conteo de resultados ni los filtros.

## Qué no se puede concluir todavía

Estas mediciones son de **un** usuario. No dicen nada sobre contención: pool de conexiones a
Mongo, hilos del servidor o presión de memoria por mapear miles de objetos en paralelo. Eso es
lo que buscan responder las dos corridas de carga.
