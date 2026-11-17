# Comparación de paginación en MongoDB

Prueba local del 17/11/2026. Se comparó el backend del commit `db93d2f` con el árbol de trabajo que incorpora paginación. Ambas imágenes se construyeron con el mismo Dockerfile y agente Java. Los JSON adjuntos conservan los resultados de k6 0.57.0 y `benchmark.js` conserva el script ejecutado.

Se utilizó un proyecto Compose aislado, `plancast-pagination-bench`, con 502 actividades sintéticas buscables, fechas en enero de 2035 y participantes vacíos. Se mantuvieron el mismo usuario, base de datos, índices, configuración de telemetría y frontend. Cada solicitud consultó página 0, tamaño 20, con una pausa posterior de 100 ms. Se verificó en ambas versiones una respuesta de 20 elementos con total 502.

Cada corrida tuvo 20 s de calentamiento y 45 s de medición. Los instrumentos `measured_latency`, `measured_requests` y `measured_failures` incluyen exclusivamente el escenario de medición. El resumen estándar de k6 incluye también el calentamiento. Para calcular solicitudes por segundo se divide `measured_requests.count` por 45, porque el campo `rate` del resumen emplea la duración global de ejecución.

- **10 VU, antes.** 4190 búsquedas medidas, 93,11 solicitudes/s, p95 HTTP de 10,038 ms y 0 % de fallos.
- **10 VU, después.** 4270 búsquedas medidas, 94,89 solicitudes/s, p95 HTTP de 6,367 ms y 0 % de fallos. El p95 bajó 36,6 % y el volumen subió 1,9 %.
- **100 VU, antes.** 42097 búsquedas medidas, 935,49 solicitudes/s, p95 HTTP de 8,887 ms y 0 % de fallos.
- **100 VU, después.** 42700 búsquedas medidas, 948,89 solicitudes/s, p95 HTTP de 8,646 ms y 0 % de fallos. El p95 bajó 2,7 % y el volumen subió 1,4 %.

La latencia HTTP incluye la consulta de conteo que agrega la versión paginada. El histograma específico de Mongo sigue midiendo únicamente `find`.

Esta serie muestra una mejora de p95 con 10 VU y una diferencia pequeña con 100 VU. Cada combinación se ejecutó una vez, primero la versión anterior y luego la nueva. El orden, el calentamiento de Mongo y la contención del host pueden influir en los resultados. Hace falta repetir alternando versiones para estimar la variabilidad. El dataset sintético y las ventanas cortas también limitan su comparación con la serie del 16/11, que usó documentos y condiciones diferentes. No se deduce una reducción general del p95 bajo saturación a partir de esta serie.
