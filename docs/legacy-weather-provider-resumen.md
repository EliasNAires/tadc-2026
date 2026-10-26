# Proveedor de clima legacy: resumen para diseño

Versión corta de [`legacy-weather-provider.md`](legacy-weather-provider.md), pensada como insumo para F-030/F-031 (adaptador y resiliencia) y F-028 (despliegue). Todo sale de lo reproducido ejecutando el binario; lo no confirmado se marca como tal. Ante cualquier duda, manda el documento completo.

## 1. Qué es y cómo se contacta

- Binario heredado (`tacs-windows-amd64.exe`), se ejecuta sin argumentos. Al iniciar pide login con cuenta Google institucional e imprime un token de API.
- Escucha en el puerto **9977**. Auth: `Authorization: Bearer <token>`.

| Método | Path | Auth | Respuesta normal |
|--------|------|------|------------------|
| `GET` | `/healthz` | no | `200 ok` (`503 unresponsive` en estado unresponsive) |
| `GET` | `/readyz` | no | `200 ok` (`503 not ready` en estado not ready, y 503 en unresponsive) |
| `GET` | `/ping` | sí | `200 pong`; sin token `401` |
| `POST` | `/rpc` | sí | sobre JSON con `id`, `status`, `result` o `error` |

Request y respuesta mínimos de `POST /rpc` (único método: `weather.forecast`):

```json
{ "id": "req-42", "method": "weather.forecast",
  "params": { "location": { "lat": -34.6037, "lon": -58.3816 }, "timestamp": "2026-11-14T18:25:00Z" } }
```

```json
{ "id": "req-42", "status": "OK",
  "result": { "location": { "lat": -34.6, "lon": -58.38 }, "timestamp": "2026-11-14T18:00:00Z",
              "condition": "partly cloudy", "temperature_c": 28, "feels_like_c": 30.7, "humidity_pct": 67,
              "precipitation_probability_pct": 15, "precipitation_mm": 0, "wind_kph": 13.6, "wind_direction": "S" } }
```

- La respuesta redondea `lat`/`lon` a **2 decimales** y trunca `timestamp` **a la hora**. Con iguales coordenadas y hora, todas las respuestas válidas traen los mismos valores.
- Errores lógicos (`METHOD_NOT_FOUND`, `INVALID_PARAMS`, `PARSE_ERROR`) vienen con **HTTP 200** y `status: "ERROR"`. Solo la auth usa 401 (`UNAUTHENTICATED`).
- `timestamp` debe ser RFC 3339 con `Z`. Un request sin `id` responde `OK` con `id: null`.

## 2. Comportamientos problemáticos

Medido con llamadas válidas a `POST /rpc`, timeout de cliente 3 s. Corrida C (5 min, ~4 req/s, 591 llamadas): 66 % OK, tasa de falla estable ~34 % en todas las ventanas de 10 s.

| Problema | Frecuencia observada | Cómo se detecta |
|----------|----------------------|-----------------|
| F1. Timeout (no contesta) | ~17-20 % de las llamadas; con timeout de 20 s hubo esperas completas de 20 s | vence el timeout del cliente |
| F2. JSON inválido con HTTP 200 | ~17 % (incluye F3); `=` en vez de `:`, comillas faltantes, cuerpo cortado | falla el parseo aunque sea 200 y parezca `"status":"OK"` |
| F3. HTML `502 Bad Gateway` con HTTP 200 | 7 de 150 (B), 27 de 591 (C) | cuerpo empieza con `<html`, no parsea |
| F5. Error lógico con HTTP 200 | según la entrada (no al azar) | `status: "ERROR"` y objeto `error` |
| F7. 503 por estado de salud | minutos completos, ver §3 | `503` `text/plain` en milisegundos (`unresponsive` o `not ready`) |
| F4. Crash del proceso | 5 de 5 ejecuciones murieron | `ECONNREFUSED`; el proceso desaparece; log `✗ server crashed` |

- F1–F3 son ruido de fondo permanente, al azar, sin ráfagas visibles, independientes de la entrada. Cuando contesta, la mediana es ≈ 3 ms.
- Concurrencia: de 1 a 100 en paralelo la tasa de falla se mantuvo en ~30-45 % y no hubo 429, rechazos, 503 ni caídas atribuibles a la carga.

## 3. Sorteo por minuto (estado de salud y crash)

El binario reevalúa su estado **una vez por minuto**, en el mismo segundo en que arrancó el proceso, y el estado dura hasta la próxima evaluación. Es independiente de la carga (observado, no probado).

| Resultado (log) | Efecto | Frecuencia |
|-----------------|--------|------------|
| `Everything is going well` | todo normal (con las fallas F1–F3 igual) | 55/78 (~70 %) |
| `Not ready ...` | `/readyz` 503; `/healthz`, `/ping` y `/rpc` siguen | 14/78 (~18 %) |
| `Unresponsive ...` | **todos** los endpoints `503 unresponsive` | 9/78 (~12 %); hasta 2 minutos seguidos |
| crash (frase variable + `✗ server crashed`) | el proceso termina | 5 en ~85 evaluaciones (~6 %/min, estimación gruesa) |

- Vida de las ejecuciones: 38, 25, 14, 6 y 1-2 minutos (media ~15-17 min). La frase del crash varía: no depender del texto.
- `/healthz` solo detecta `unresponsive`; `/readyz` detecta `not ready` y `unresponsive`. Ninguno detecta F1–F3.

## 4. Conclusiones recomendadas

Son recomendaciones derivadas de los hallazgos; las decisiones finales van en los ADR.

**Resiliencia (F-030/F-031)**

- **Validar toda respuesta:** parseo JSON, `Content-Type`, `status == "OK"`, `id` igual al enviado, presencia y tipo de `temperature_c`, `precipitation_probability_pct` y `wind_kph`. Un 200 no es éxito. Mandar siempre `id`.
- **Timeout corto:** el binario contesta en milisegundos o se cuelga (hasta 20 s observados); esperar más no aporta.
- **Reintentos con backoff y jitter:** útiles porque las fallas son al azar, cuidando que la suma de timeouts no se coma el tiempo del request del usuario. No reintentar errores lógicos (F5): dependen de la entrada.
- **Circuit breaker:** no abrir por un fallo aislado; la tasa base de falla estando sano es **~35 %** (34 % medido, 30-45 % según la corrida). El umbral debe estar claramente por encima. Los 503 rápidos y el `ECONNREFUSED` son señales claras de indisponibilidad, distintas del timeout (colgado); un `unresponsive` puede durar ≥ 2 minutos.
- **Caché:** clave por `lat`/`lon` redondeados a 2 decimales + timestamp truncado a la hora (misma granularidad que usa el proveedor). Cachear solo respuestas que pasaron la validación; nunca errores.
- **Bulkhead:** prudente por fragilidad, pero no hay evidencia de que la concurrencia lo rompa; el número se fija con más pruebas.
- **Estado para admin (historia 4):** distinguir sano (con fallas parciales), `not ready`, `unresponsive` y caído. Los probes sanos no prueban que `/rpc` funcione: hace falta una verificación funcional del `POST /rpc` para el estado "degradado".

**Despliegue (F-028)**

- **Restart obligatorio:** el proceso se cae solo (~6 %/min); el contenedor necesita política `restart` basada en que el proceso termine. Falta confirmar tiempo de recuperación y que un reinicio recupere el servicio sin intervención.
- **No usar `/healthz` ni `/readyz` como liveness con reinicio:** el 503 es un estado normal y transitorio; reiniciaría el contenedor cientos de veces por día con el proceso vivo. Si se usan, tolerar varios minutos consecutivos de 503.
- `legacy-weather` en red interna, sin puerto publicado (diagrama pendiente del ADR de topología).
