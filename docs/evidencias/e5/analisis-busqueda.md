# Análisis de la búsqueda bajo carga — F-039 (TP5, historias 1 y 3)

Qué cambia al aumentar la concurrencia, qué etapa lo explica, qué sostiene el diagnóstico,
qué no puede concluirse y qué mejora se propone.

Insumos: `corridas-carga.md` (métricas de k6), `trazas-referencia.md` (línea de base con un
usuario), las trazas de `carga-1VU/`, `carga-100VU/` y `navegador/`, y el dashboard de Grafana
recortado a las ventanas UTC de cada corrida.

## 1. Qué cambia con la carga

| | 1 VU | 10 VU | 100 VU |
|---|---|---|---|
| Throughput | ~8,6 req/s | ~83 req/s | ~242 req/s |
| Iteraciones por usuario | 1.806 | 1.744 | **508** |
| p95 | 24 ms | 40 ms | **657 ms** |
| Errores | 0 | 0 | 0 |

De 1 a 10 usuarios el sistema escala: diez veces más carga produce 9,7 veces más trabajo y
cada usuario mantiene su ritmo. De 10 a 100 aparece el techo: diez veces más usuarios producen
sólo 2,9 veces más trabajo, el ritmo por usuario cae a menos de un tercio y la latencia típica
se multiplica por 16. El throughput se aplana alrededor de **242 req/s**.

**No hay errores en ningún escenario.** La aplicación no deja de funcionar bajo carga: se
vuelve lenta. Saturación e indisponibilidad son cosas distintas y conviene no confundirlas.

## 2. Qué etapa explica el tiempo

Las cuatro trazas desarmadas por fases. Las tres de 100 VUs son de la misma corrida, con
segundos de diferencia entre sí.

| Fase | 1 VU · 9,7 ms | 100 VU rápida · 49,4 ms | 100 VU p95 · 666 ms | 100 VU lenta · 1.395 ms |
|------|---------------|-------------------------|---------------------|--------------------------|
| Previo a resolver identidad | 0,3 ms | 4,1 ms | 0,6 ms | 0,5 ms |
| Identidad (`findById`) | 0,7 ms | 25,3 ms | 2,0 ms | 40,0 ms |
| `activities.search` | 8,1 ms | 18,8 ms | 555,2 ms | 507,2 ms |
| → en Mongo | 1,9 ms | 4,1 ms | 128,1 ms | 314,5 ms |
| → fuera de Mongo | 6,2 ms | 14,7 ms | 427,1 ms | 192,6 ms |
| **Tras cerrar `activities.search`** | **0,5 ms** | **0,7 ms** | **107,8 ms** | **847,3 ms** |
| Mongo sobre el total | 24 % | 21 % | 19 % | 25 % |

Trazas: `carga-1VU/referencia-1VU-a8fd16f…`, `carga-100VU/rapida-…c0088207…`,
`carga-100VU/representante-p95-…63832d3f…`, `carga-100VU/lenta-…208342a5…`.

### La base de datos no es la culpable

Mongo representa entre el 19 % y el 25 % del tiempo total **en las cuatro trazas**, incluida la
más lenta. Su peso relativo no crece con la carga: crece junto con todo lo demás. Atribuir la
degradación a la base sería el reflejo intuitivo y las trazas lo desmienten.

### El tramo que más crece es el que no está instrumentado

Tomando la traza de 1 VU como base, cuánto se multiplicó cada fase en la traza más lenta:

| Fase | Factor |
|------|--------|
| Total del pedido | ×144 |
| `activities.search` fuera de Mongo | ×31 |
| Mongo | ×152 |
| **Después de `activities.search`** | **×1.872** |

En la traza más lenta, **847 ms —el 61 % del pedido— transcurren después de que el span de
negocio terminó**. Ningún span cubre ese tramo. Ahí ocurren el recorte de la página, el mapeo a
DTOs y la serialización JSON, más el tiempo en que el hilo espera CPU entre 100 peticiones
concurrentes. No se puede separar lo uno de lo otro con la instrumentación actual.

### Dónde está el costo: la métrica y la traza miden fronteras distintas

Durante la corrida de 100 VUs el dashboard muestra **latencia MongoDB p95 ≈ 450 ms** contra
**latencia HTTP p95 ≈ 500 ms**: casi todo el pedido parecería ser base de datos. Pero en las
trazas los spans de Mongo suman sólo 128 ms de 666. La contradicción es aparente y, al
resolverla, el diagnóstico se vuelve mucho más preciso.

La métrica `plancast.search.db.duration` se registra alrededor de la llamada completa:

```java
long start = System.nanoTime();
documents = mongoTemplate.find(query, ActivityDocument.class);
SearchMetrics.mongo(start, success);
```

`mongoTemplate.find` no sólo envía la consulta: recorre el cursor y **deserializa los 502
documentos BSON** a objetos `ActivityDocument`. Los spans, en cambio, los emite la
instrumentación automática del driver y cubren únicamente los comandos de red (`find`,
`getMore`).

| | p95 |
|---|---|
| Métrica `plancast.search.db.duration` | ~450 ms |
| Spans `find` + `getMore` de la traza | 128 ms |
| **Diferencia: deserialización de 502 documentos** | **~322 ms** |

**El cuello de botella es la deserialización, no la base.** Mongo resuelve la consulta y
entrega los datos con razonable rapidez; lo caro es convertir 502 documentos en objetos Java
para quedarse con 20.

Ninguna de las dos señales llegaba sola a esta conclusión: la métrica sugería culpar a la base
de datos, la traza sugería descartarla. La respuesta está en entender qué abarca cada una.

### Por qué hay tanto trabajo por pedido

`MongoActivityRepository.findByCriteria` no aplica `limit` ni `skip`: trae **todas** las
coincidencias y el recorte a 20 ocurre después, en memoria. La instrumentación lo declara en
dos lugares independientes:

- el atributo `plancast.search.result_count = 502` en el span de negocio, en las cuatro trazas;
- la presencia del span `getMore plancast.activities`, que el driver sólo emite cuando el
  resultado no entra en el primer lote de 101 documentos.

Además, ningún índice cubre la consulta. Los índices de `activities` son `_id_`,
`externalId_1` y `participants.userId_1`; el filtro usa `status`, `activityType`,
`locationName` (regex sin anclar, que no puede aprovechar un índice) y un rango de
`scheduledAt`, y ordena por `scheduledAt`. Es recorrido completo de la colección más
ordenamiento en memoria.

## 3. Qué muestran las métricas y qué agregan las trazas

Las **métricas** respondieron *si hay un problema y cuándo*: el aplanamiento del throughput en
242 req/s y el salto del p95 de 40 a 657 ms entre las dos ventanas. Eso basta para detectar la
degradación, pero no para ubicarla: una media agregada no sabe de etapas.

Las **trazas** respondieron *dónde*: que los comandos de red contra Mongo son un quinto del
tiempo, que el mayor crecimiento está en un tramo sin instrumentar, y que cada pedido procesa
502 documentos para devolver 20. Ninguna de esas tres cosas es visible en el dashboard.

Y la respuesta más precisa no salió de ninguna de las dos por separado, sino de **cruzarlas**:
la métrica de base de datos incluye la deserialización y los spans no, así que la diferencia
entre ambas aísla ese costo. Leer cada señal sin saber qué abarca lleva a conclusiones
opuestas y ambas equivocadas.

A la inversa, una traza sola tampoco alcanzaba: la rápida (49 ms) y la lenta (1.395 ms) salen
de la **misma corrida**, con segundos de diferencia. Sin las métricas no habría forma de saber
cuál representa el comportamiento habitual.

## 4. Qué evidencia sostiene el diagnóstico

1. Tres corridas con el mismo dataset, código y configuración, variando sólo la concurrencia,
   con sus ventanas UTC registradas.
2. Cuatro trazas desarmadas por fases, tres de ellas de la misma corrida.
3. Dos señales independientes del sobre-fetch: el atributo `result_count` y el span `getMore`.
4. El cruce entre la métrica `plancast.search.db.duration` (que incluye deserialización) y los
   spans del driver (que no), que aísla ~322 ms de deserialización en el p95.
5. La lista de índices efectivos de la colección.
6. Correspondencia con el código: `findByCriteria` sin `limit` ni `skip`.

## 5. Qué no puede concluirse

- **Qué recurso se agota.** No se midieron CPU, memoria ni E/S del host durante las corridas.
  Que todas las fases crezcan juntas es compatible con contención de CPU, pero no la demuestra.
- **Cuánto del tramo final es trabajo y cuánto es espera.** Sin un span que lo cubra, el mapeo
  a DTOs, la serialización y el tiempo sin CPU son indistinguibles.
- **Dónde está exactamente el punto de quiebre.** Está entre 10 y 100 VUs; no se midieron
  valores intermedios.
- **Cómo se comportaría fuera de esta máquina.** Las corridas compiten con Docker Desktop sobre
  WSL2 en una notebook, sin límites de CPU por contenedor.
- **Nada sobre casos puntuales pasados.** Jaeger usa almacenamiento en memoria con tope de
  10.000 trazas: a 242 req/s son unos 41 segundos de retención efectiva. Al terminar la corrida
  de 100 VUs, las trazas de los escenarios previos ya habían sido descartadas. Las trazas deben
  elegirse durante la corrida o inmediatamente después. Las métricas no tienen ese límite
  porque Prometheus persiste en disco.

## 6. Mejoras propuestas y cómo verificarlas

En orden de impacto esperado.

### 6.1 Paginar en la consulta

Aplicar `limit` y `skip` en `findByCriteria` en lugar de recortar en memoria. Es la causa de que
el costo por pedido dependa del tamaño de la colección y no del de la página.

Es la mejora de mayor impacto esperado, porque ataca a la vez las dos fuentes de costo
identificadas: la deserialización de 502 documentos (~322 ms del p95) y el mapeo posterior.

**Verificación:** repetir los tres escenarios sin cambiar nada más. El span `getMore` debe
desaparecer, `plancast.search.result_count` debe pasar de 502 a 20, la métrica
`plancast.search.db.duration` debe acercarse a la duración de los spans del driver (porque ya
no habría 482 documentos de más que deserializar) y el tramo posterior a `activities.search`
debe reducirse. Si el p95 de 100 VUs no baja, la hipótesis del mapeo como
costo dominante queda refutada y hay que buscar en otro lado.

### 6.2 Índice compuesto por `status` y `scheduledAt`

Cubre el filtro siempre presente y el ordenamiento, y evita el recorrido completo más el sort
en memoria. No ayuda al filtro por `locationName`, que usa una regex sin anclar.

**Verificación:** `explain()` de la consulta antes y después, comprobando que el plan deja de
ser `COLLSCAN`, y comparar el span `find plancast.activities` en trazas equivalentes.

### 6.3 Instrumentar el tramo final

Agregar un span que cubra el mapeo a DTOs y la serialización. Hoy es el segmento que más crece
y es invisible.

**Verificación:** una traza nueva debe mostrar ese span, y la suma de los hijos debe acercarse
a la duración del span de servidor. La diferencia que quede es tiempo sin CPU, y recién ahí se
puede afirmar que hay contención de procesador.

### 6.4 Medir recursos del host durante las corridas

Sin eso, ninguna afirmación sobre saturación de un recurso concreto es demostrable.

## 7. Sobre la demora artificial

El enunciado permite introducir una demora configurable si no se observa degradación con la
carga disponible. **No hizo falta**: la degradación se observó con carga real, subiendo de 10 a
100 usuarios concurrentes. Las conclusiones de este documento se apoyan en mediciones sobre el
comportamiento real de la aplicación, no sobre una latencia inducida.
