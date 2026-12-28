# Performance

Primero se mide y después se cambia. Este documento tiene solo números medidos, con cómo y dónde se
midieron. Lo que todavía no se midió figura como **pendiente**: no hay estimaciones.

## El camino de una oferta

```
evento de accesibilidad ─(espera 250 ms; máx. 1 s)→ pantalla → captura → OCR → parseo → reglas → globo
```

La espera inicial es a propósito (`Debounce`): junta las ráfagas de eventos de la app de viajes para leer
una sola vez. Mientras la tarjeta sigue en pantalla se vuelve a leer cada 1 s. Cada tramo tiene su
sección de traza (`androidx.tracing`), que se ve en Perfetto:

| Sección | Qué incluye | Hilo |
|---|---|---|
| `Semaforo:pantalla` | recorrer la ventana de la app de viajes y clasificar la pantalla | principal |
| `Semaforo:lectura` | la lectura completa, de la captura al globo (asíncrona) | varios |
| `Semaforo:captura` | captura de la ventana y copia del bitmap (asíncrona) | principal |
| `Semaforo:ocr` | ML Kit sobre la captura (asíncrona) | ML Kit |
| `Semaforo:parseo` | `parseOffer` | `Dispatchers.Default` |
| `Semaforo:reglas` | `OfferSession.onRead` (incluye `evaluate`) | principal |
| `Semaforo:globo` | redibujar el globito | principal |

## Cómo medir en el teléfono (Pixel 7a)

1. Instalá el build `perf`. Es igual a release (R8, sin logs de debug), pero firmado con la clave de debug
   y perfilable desde adb. El debug no sirve para medir: es más lento y además loguea todo el OCR.
   ```bash
   ./gradlew :app:installPerf
   adb shell settings put secure enabled_accessibility_services '""'
   adb shell settings put secure enabled_accessibility_services ar.viajes.semaforo/.service.SemaforoService
   ```
   El build `perf` reemplaza al debug (misma firma). Para volver: `./gradlew :app:installDebug` y
   reactivar el servicio igual.
2. Grabá una traza mientras llegan ofertas (por defecto 120 s):
   ```bash
   tools/trazar.sh 300 ~/trazas
   ```
   La configuración está en [`tools/perfetto-semaforo.pbtx`](../tools/perfetto-semaforo.pbtx). La traza
   queda en la Mac y no contiene imágenes.
3. Mirá los números:
   - Con [`trace_processor`](https://perfetto.dev/docs/analysis/trace-processor) instalado, el script
     imprime veces, mínimo, promedio y máximo de cada sección.
   - Si no, abrí la traza en [ui.perfetto.dev](https://ui.perfetto.dev), buscá `Semaforo:` y en
     "Query (SQL)" corré la misma consulta que está al final de `tools/trazar.sh`.

## Resultados

### Tramos en el teléfono

Pixel 7a con el build `perf`, el 28/12/2026. Traza de 10 minutos grabada en segundo plano
(`perfetto --background`) y con el teléfono desenchufado: 66 lecturas en 6 tandas. Tiempos en ms:

| Sección | Veces | Mín. | Mediana | p95 | Máx. |
|---|---|---|---|---|---|
| `Semaforo:lectura` (de la captura al globo) | 66 | 467,8 | 573,4 | 743,1 | 842,3 |
| `Semaforo:pantalla` | 126 | 38,3 | **545,4** | 708,9 | 771,7 |
| `Semaforo:ocr` | 66 | 392,5 | 478,0 | 644,6 | 753,1 |
| `Semaforo:captura` | 66 | 54,4 | 80,8 | 98,3 | 107,2 |
| `Semaforo:parseo` | 66 | 0,5 | 3,3 | 5,8 | 10,2 |
| `Semaforo:globo` | 25 | 0,2 | 1,2 | 2,7 | 8,3 |
| `Semaforo:reglas` | 66 | 0,0 | 0,4 | 1,2 | 6,2 |

- **Primer globo de cada tanda:** entre 692 y 875 ms desde que empieza `pantalla`. A eso se suma la espera
  inicial de 250 ms, así que el resultado aparece alrededor de 1 s después del evento.
- **El OCR es la mayor parte de cada lectura.** El parseo y las reglas no pesan.
- **`pantalla` es lo que más conviene mejorar.** Bloquea el hilo principal alrededor de medio segundo por
  vez, y sumó 59,5 s en los 10 minutos. En la primera lectura de cada tanda tardó menos (155 a 261 ms).

### Revisión de la pantalla: recorrido corto

La tabla anterior es de antes de este cambio. Para decidirlo se instaló una versión temporal que, en cada
revisión, cronometraba las dos formas sobre la misma pantalla, con la caché de nodos vacía y rotando el orden.
Pixel 7a, 28/12/2026, 101 revisiones, mediana y p95 en ms:

| Pantalla | Revisiones | Recorrido completo | Recorrido corto |
|---|---|---|---|
| Con oferta | 30 | 167,0 (p95 255,1) | 132,2 (p95 173,6) |
| Otra de la app de viajes | 31 | 597,1 (p95 754,1) | 227,7 (p95 305,2) |
| Fuera de la app de viajes | 40 | 97,2 (p95 345,2) | 6,2 (p95 16,4) |

Casi todo el tiempo se va en pedirle cada elemento a la app de viajes. Por eso ahora:
- **Solo se recorre la ventana de la app de viajes**, no las del sistema ni la del launcher.
- **Se corta al quinto texto:** con más de 4 a la vista ya no puede ser una oferta. Con una oferta se recorre
  entera (34 elementos, o unos 50 con el cartel del radar), así que ahí la mejora es chica.
- **No se mira la pantalla con una tarjeta en el globo:** manda la relectura de cada segundo y el resultado de
  la revisión se descartaba siempre.

Se probó además pedir los elementos en bloque (`FLAG_PREFETCH_DESCENDANTS_HYBRID`): con el recorrido corto no
mejoró nada (133,4 ms con oferta, 239,7 en las otras pantallas).

Traza repetida con el build `perf` y este cambio (Pixel 7a, 28/12/2026, 460 s, 197 lecturas en 11 tandas):

| `Semaforo:pantalla` | Antes | Ahora |
|---|---|---|
| Mediana | 545,4 ms | 180,6 ms |
| p95 | 708,9 ms | 280,0 ms |
| Máximo | 771,7 ms | 323,2 ms |
| Hilo principal ocupado | 59,5 s de 600 (9,9 %) | 14,1 s de 460 (3,1 %) |
| Hasta el primer globo, mediana por tanda | 764 ms (6 tandas) | 711 ms (11 tandas) |

Las dos trazas no son el mismo recorrido: en la segunda hubo muchas más ofertas. La comparación sobre las mismas
pantallas es la de la tabla anterior. En las 5 capturas de esa prueba, 4 con un cartel encima de la tarjeta, los
números del globo coincidieron con los de la tarjeta.

### Parser y reglas (JVM)

`./gradlew :core:benchmark`: kotlinx-benchmark 0.5.0 (JMH), 5 calentamientos y 10 iteraciones de 1 s.
Corre sobre las 96 lecturas reales de ML Kit del corpus de tests (`ocr-corpus` y `ocr-real`), que son
96 ofertas. Medido en una Mac con Apple M1 Pro y JBR 21, el 16/12/2026.

| Benchmark | Por operación (corpus completo) | Por lectura u oferta |
|---|---|---|
| `parseCorpus` (96 lecturas) | 6304,5 ± 1130,6 µs | ≈ 66 µs |
| `evaluateCorpus` (96 ofertas) | 753,9 ± 89,5 µs | ≈ 7,9 µs |

Los dos son micro o milisegundos dentro de una lectura que repite cada 1 s. Cuánto valen en el teléfono
(ART en vez de la JVM) lo va a decir `Semaforo:parseo` en la traza. En CI corre una versión corta
(`:core:ciBenchmark`, job "Benchmark del parser"): sirve para detectar saltos grandes, no diferencias
finas, porque los runners compartidos tienen mucho ruido.

### Tamaño del APK (R8)

Release sin firmar, medido el 16/12/2026:

| | Sin R8 | Con R8 + recursos | Diferencia |
|---|---|---|---|
| APK | 71.269.909 B (68,0 MiB) | 46.339.659 B (44,2 MiB) | −34,9 % |
| Código (dex) | 26,44 MiB | 3,09 MiB | −88 % |
| Recursos y otros | 0,96 MiB | 0,54 MiB | −44 % |
| Librerías nativas de ML Kit (4 ABI) | 39,19 MiB | 39,19 MiB | — |
| Modelos de ML Kit (assets) | 1,22 MiB | 1,22 MiB | — |

Después de R8, lo que más pesaba eran las librerías nativas del OCR, una por arquitectura: arm64-v8a
10,57 MiB, x86_64 11,10, x86 11,04 y armeabi-v7a 6,48. Un teléfono solo usa una, así que release (y
perf, que la copia) se arma solo para arm64-v8a, la del Pixel 7a y la de los emuladores en una Mac con
Apple Silicon. Medido el 28/12/2026:

| | Con R8, 4 ABI | Con R8, solo arm64 | Diferencia |
|---|---|---|---|
| APK release | 46.339.659 B (44,2 MiB) | 16.253.321 B (15,5 MiB) | −64,9 % |

Contra el release original sin R8 (68,0 MiB), baja un 77 %. El costo: el APK release ya no se instala
en emuladores x86/x86_64 ni en teléfonos de 32 bits. El debug conserva las cuatro arquitecturas, para
poder correr los tests de la app en un emulador x86_64 (el de un runner de CI, por ejemplo).

No hizo falta ninguna regla propia para que la app funcione con R8: ML Kit, kotlinx.serialization,
coroutines y Compose traen las suyas. Por eso [`proguard-rules.pro`](../app/proguard-rules.pro) solo
conserva los números de línea de los errores. En el emulador, con R8, funcionó todo esto:
- La app abre y las reglas se guardan (serialización).
- El servicio conecta y crea el lector de ML Kit.
- El globo se dibuja.

En el Pixel 7a, con R8, las 66 lecturas de la traza completaron el OCR, el parseo y las reglas. En 3
ofertas reales comparadas a mano, el $/km, el puntaje y los viajes del globo coincidieron con los de la
tarjeta, y el $/h con el cálculo a partir del precio y los minutos.
El CI compila release en cada PR, así que si falta una clase al minificar falla ahí.

### Compose

`./gradlew :app:assembleRelease -PcomposeReports` deja los reportes en `app/build/compose_reports` y
`compose_metrics`. Con strong skipping activado (lo normal en Kotlin 2.2):

- **Composables:** 71 en total y 54 se pueden saltear. Lo son las 13 funciones con nombre; las 17 que no
  se saltean son lambdas.
- **Parámetros inestables:** 19 de 1327, como `RuleConfig` (viene de `:core`, que no usa el compilador
  de Compose) y `SettingsRepository`. Con strong skipping se comparan por instancia, así que no fuerzan
  recomposiciones.

La UI de Compose es la de configuración y no participa del camino de las ofertas: el globito usa Views.
No hay nada que optimizar acá.

## Memoria y ciclo de vida

### LeakCanary

Solo en debug y solo si se pide, porque cuando detecta algo vuelca la memoria y la app se congela unos
segundos (y el debug es el que se usa manejando):

```bash
./gradlew :app:installDebug -Pleakcanary
```

Hay un falso positivo esperado: al cerrar el globito (arrastrarlo a la ✕), su vista queda guardada a
propósito para volver a mostrarla, y LeakCanary la reporta como vista retenida.

### Revisión (16/12/2026)

Corregido:
- **Captura:** se liberaba solo con el GC. Ahora el bitmap de hardware de cada captura (unos 10 MB de
  memoria gráfica a la resolución del Pixel 7a) se libera en cuanto se copia.
- **Lectura cancelada:** si la captura llegaba después de cancelar la lectura, la copia se perdía sin
  liberar. Ahora se libera.
- **Reconocedor de ML Kit:** nunca se cerraba. Ahora se cierra cuando el servicio se destruye.

Revisado y bien:
- Las coroutines se cancelan con el `scope` en `onDestroy`.
- Los callbacks del `Handler` se sacan todos.
- El overlay y la ✕ se quitan del `WindowManager`.
- Las preferencias usan el contexto de la aplicación.
- La copia de cada captura se recicla después del OCR.

Observado, sin cambiar todavía:
- **`Semaforo:pantalla` corre en el hilo principal.** Con el recorrido corto sigue costando más de 100 ms por
  vez con la app de viajes abierta (ver "Revisión de la pantalla").
- **`targetWindowId()` vuelve a pedir las ventanas en cada lectura**, aunque `pantalla` ya las acababa
  de recorrer.
- **Los nodos de accesibilidad no se reciclan.** Desde Android 13 no hace falta; en Android 11 y 12
  (minSdk 30) sí. El Pixel 7a no está afectado.

## Macrobenchmark y Baseline Profile: no por ahora

Lo que importa medir es el servicio de accesibilidad reaccionando a otra app. Macrobenchmark solo podría
medir el arranque de la pantalla de configuración, que se abre pocas veces, y un generador de Baseline
Profile no puede recorrer el camino de las ofertas sin la app de viajes. Si alguna vez el arranque de la
configuración importa, se suma.
