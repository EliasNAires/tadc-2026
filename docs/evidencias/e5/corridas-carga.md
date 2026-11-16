# Corridas de carga — F-039

Tres escenarios sobre `GET /api/activities?page=0&size=20`, ejecutados de corrido en la misma
sesión para que sean comparables. Lo único que cambia entre ellos es la concurrencia.

## Condiciones

| | |
|---|---|
| Herramienta | k6 v2.3.0, ejecutado en el host (Windows), contra Nginx en `http://localhost` |
| Script | `deploy/k6/activity-search.js` |
| Entorno | `deploy/compose.local.yml`, sin límites de CPU/memoria por contenedor |
| Dataset | 506 actividades (500 sintéticas de `deploy/seed/search-dataset.js` + 6 reales), 502 en estados buscables |
| Consulta | sin filtros, página 0, tamaño 20 |
| Usuario | `carga-e5@frba.utn.edu.ar`, login una sola vez en `setup()` |
| Pausa por iteración | `sleep(0.1)` |
| Calentamiento | 30 s por corrida, excluidos de la ventana medida |
| Ventana medida | 3 min por corrida |
| Clima | no interviene: la búsqueda no consulta proveedores. Variables del legacy vacías. |
| Fecha | 2026-11-16 |

## Resultados

| Escenario | VUs | Ventana UTC | Iteraciones | Throughput | p95 | Máximo | Checks |
|-----------|-----|-------------|-------------|-----------|-----|--------|--------|
| referencia | 1 | 21:07:20 → 21:10:20 | 1.806 | ~8,6 req/s | 24 ms | 216 ms | 100 % |
| concurrencia | 10 | 21:13:14 → 21:16:14 | 17.442 | ~83 req/s | 40 ms | 151 ms | 100 % |
| alta | 100 | 21:20:08 → 21:23:08 | 50.788 | ~242 req/s | **657 ms** | 1.603 ms | 100 % |

Throughput calculado sobre los 210 s de cada corrida (calentamiento incluido en el conteo de
iteraciones que informa k6).

## Lectura

**Hasta 10 VUs el sistema escala.** Diez veces más usuarios producen 9,7 veces más trabajo y
cada usuario mantiene su ritmo: 8,6 y 8,3 iteraciones por segundo respectivamente. La latencia
sube de 24 a 40 ms, un costo menor.

**Entre 10 y 100 VUs aparece el techo.** Diez veces más usuarios producen sólo 2,9 veces más
trabajo, el ritmo por usuario se desploma a 2,4 iteraciones por segundo y el p95 se multiplica
por 16. El throughput se aplana en torno a **242 req/s**: ése es el techo de la aplicación en
esta máquina con este dataset.

**Nada falla.** Los checks dan 100 % en los tres escenarios. La aplicación no devuelve errores
bajo carga: se degrada en tiempo de respuesta. Saturación no es lo mismo que indisponibilidad.

**Tiempo de servicio estimado.** Con 100 VUs y 242 req/s, cada pedido permanece en el sistema
unos 413 ms (100 ÷ 242). Descontando la pausa de 100 ms del cliente, el servicio real ronda los
313 ms, contra 24 ms sin contención: unas 13 veces más.

**Una anomalía menor.** El máximo del escenario de referencia (216 ms) supera al de 10 VUs
(151 ms). Con un solo usuario cualquier pausa de recolección de basura se ve entera en el
máximo, y 1.806 muestras son pocas. El máximo de una corrida corta no es un indicador robusto;
por eso la comparación se apoya en el p95.

## Qué no dicen estos números

Dicen **que** hay un techo y dónde está, pero no **por qué**. El resumen de k6 mide desde el
cliente: no distingue tiempo en cola de tiempo de procesamiento, ni separa base de datos de
aplicación. Eso lo responden el dashboard y las trazas de la ventana de 100 VUs.

Tampoco se midieron los recursos del host durante las corridas (CPU, memoria, contención con
Docker Desktop), así que no puede afirmarse qué recurso concreto se agotó.
