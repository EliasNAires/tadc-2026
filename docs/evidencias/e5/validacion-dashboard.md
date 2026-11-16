# Validación del dashboard — F-038

Comprobación de los cinco paneles con tráfico exitoso y con tráfico fallido, y revisión de qué
muestran cuando no hay datos. Corresponde al punto 3 del plan de cierre de la entrega.

Capturas en `dashboard/`. Zona horaria del dashboard fijada en **UTC** para que coincida con
las ventanas registradas en `corridas-carga.md`.

## Con tráfico exitoso

Ventana `2026-11-16 21:05:00 → 21:25:00 UTC`, que contiene las tres corridas de carga.

| Panel | Resultado |
|-------|-----------|
| Solicitudes por segundo | Tres escalones: ~8, ~83 y pico de ~290 req/s. Coincide con k6. |
| Solicitudes fallidas | 0 % durante las tres corridas. Correcto: no hubo errores. |
| Latencia HTTP p95 | ~10 ms, ~15 ms y ~450-500 ms con pico de 820 ms. Coincide con k6 descontando el salto por Nginx. |
| Búsquedas completadas por segundo | Misma silueta que las solicitudes. Correcto: sin errores, cada solicitud completa una búsqueda. |
| Latencia MongoDB p95 | ~450 ms en la corrida de 100 VUs, con pico de 700 ms. |

## Con tráfico fallido

Ventana `2026-11-16 23:32:41 → 23:33:41 UTC`. Corrida de 5 VUs con
`PLANCAST_OBSERVABILITY_DEMO_SEARCH_FAILURE=true`: 2.959 iteraciones, 0 % de checks correctos.
k6 marca el umbral `checks: rate==1` como incumplido, que es el resultado esperado de este
escenario y no un fallo de la prueba.

| Panel | Esperado | Observado | |
|-------|----------|-----------|---|
| Solicitudes por segundo | alta | ~45 req/s | correcto |
| Solicitudes fallidas | 100 % | 100 %, línea plana | **correcto** |
| Latencia HTTP p95 | baja | ~10 ms | correcto |
| Búsquedas completadas por segundo | **0** | **«No data»** | **corregido, ver abajo** |
| Latencia MongoDB p95 | sin datos | «No data» | correcto |

### El panel de errores funciona

Es el que había que validar. Con tráfico íntegramente fallido marca 100 % de forma estable, y
con tráfico exitoso marca 0 %. La expresión maneja la ausencia de la serie `failure` con
`or vector(0)`, así que no reporta un falso 0 % cuando esa serie no existe.

### «Búsquedas completadas» muestra «No data» en lugar de 0

Durante la corrida con fallas el panel no dibuja nada. No es equivalente a cero: *cero*
significa «se midió y no se completó ninguna búsqueda»; *sin datos* significa «no se sabe». Un
lector no puede distinguir entre la aplicación sin completar búsquedas y la telemetría caída,
que son situaciones opuestas.

**Causa.** Al recrear el contenedor de la API para activar el interruptor arrancó un proceso
nuevo, y en ese proceso el contador `plancast_search_completed_total` no se incrementó nunca.
Un instrumento OTel que nunca registra un valor no se exporta, así que Prometheus no tiene la
serie: no vale cero, no existe.

**Corregido.** La consulta del panel pasó a:

```promql
sum(rate(plancast_search_completed_total[$__rate_interval]))
  or (vector(0) and (sum(rate(plancast_search_http_requests_total[$__rate_interval])) > 0))
```

Sigue el mismo criterio que el panel de errores: `vector(0)` cubre la ausencia de la serie, y
la condición sobre el tráfico evita dibujar un 0 engañoso cuando no hay pedidos. Con tráfico y
sin búsquedas completadas muestra 0; sin tráfico, nada.

Queda como mejora de fondo **inicializar los contadores al arranque** con un incremento de 0,
para que la serie exista desde el primer scrape. Eso resolvería el problema para cualquier
consulta futura sobre esa métrica y no sólo para este panel, pero toca el código de
instrumentación (F-037) y se deja anotado en lugar de hacerlo acá.

### «Latencia MongoDB p95» sin datos es correcto

En este escenario la falla se lanza antes de invocar al driver, así que no hay ninguna
operación de base de datos que medir. La ausencia del dato *es* la información, y coincide con
lo previsto en la ficha de F-039. La traza lo confirma: no aparece ningún span
`find plancast.activities`.

## Otras observaciones

- **Ventana de `rate`.** Las cinco consultas usan `$__rate_interval`, como pide la ficha. Lo que
  se ve en pantalla (`[20s]`, `[25s]` según el rango) es Grafana mostrando el valor ya resuelto,
  no una ventana fija escrita a mano.
- **Eje del panel de errores hasta 200 %.** Corregido: el eje quedó fijado entre 0 y 100, porque
  un porcentaje no supera 100 y una escala elástica distorsiona la lectura. Se fijó también el
  mínimo en 0 en los paneles de tasas.
- **Los p95 se calculan con `histogram_quantile` sobre los buckets**, no promediando
  percentiles ni dividiendo `_sum / _count`. Es lo correcto y lo que la ficha exige.
