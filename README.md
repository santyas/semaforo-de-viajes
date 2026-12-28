# Semáforo de viajes

[![CI](https://github.com/santyas/semaforo-de-viajes/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/santyas/semaforo-de-viajes/actions/workflows/ci.yml)

App Android que mira las ofertas de tu app de viajes (la del conductor) mientras manejás y muestra un
globito flotante: 🟢 conviene, 🟡 dudosa, 🔴 no conviene, con el motivo. **Nunca toca ni acepta nada
en la app de viajes** y no guarda capturas: cada pantalla se lee en memoria y se descarta.

> Las apps de viajes suelen prohibir en sus términos las apps no autorizadas. Esta app solo lee la pantalla, pero el riesgo
> de una suspensión existe. Usala sabiéndolo.

## Instalación (con cable)

Requisitos: Android 11 o superior, depuración USB activada y Android Studio (o el SDK) en la compu.

Primero indicá qué app de viajes tiene que observar. No está escrita en el código: se toma de
`local.properties` (que no va al repo) al compilar:

```properties
target.package=<paquete de Android de la app del conductor>
target.brand=<marca con la que empieza el nombre de cada producto en la tarjeta>
```

Sin esas líneas se compila con una app ficticia y el semáforo no evalúa nada.

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :app:installDebug
```

Instalar por cable evita el bloqueo de "ajustes restringidos". Si en algún momento la instalás desde
un APK descargado, Android no deja activar la accesibilidad hasta que vayas a
**Ajustes → Apps → Semáforo de viajes → ⋮ → Permitir ajustes restringidos**.

## Primera vez

1. Si tenés la sonda (`ar.viajes.probe`) activa, desactivala en Accesibilidad.
2. Abrí **Semáforo de viajes** → **Inicio** → **Abrir Accesibilidad** → activá "Semáforo de viajes".
   Aparece el globito arriba a la derecha.
3. En **Reglas**, cargá tu mínimo de $ por km y de $ por hora. Después podés ajustar cada franja
   (Madrugada, Día, Noche), la distancia máxima hasta el pasajero y el mínimo de viajes y puntaje.
4. En **Zonas**, agregá barrios o partidos como Preferida, Neutral o Evitar, con horario opcional
   (por ejemplo, "Evitar de 22:00 a 06:00").

**No actives la Protección avanzada de Android**: apaga los servicios de accesibilidad que no son
herramientas de accesibilidad, y el semáforo deja de funcionar.

## Uso

- El globito muestra el motivo principal, `$/km` y `$/h` (cada número en su color: verde si llega cómodo,
  amarillo si está justo, rojo si no alcanza) y hasta dos motivos más.
- **Tocá** el globito para ver todos los motivos; tocalo de nuevo para achicarlo.
- **Arrastralo** para moverlo; recuerda dónde lo dejaste.
- **Mantenelo presionado** para pausar o reanudar. También podés pausar desde **Inicio**.
- Si la app vuelve a ofrecer el mismo viaje con otro precio, el globito muestra "Volvió, +247".
- Si no se pudo leer algo (puntaje, zona), el semáforo nunca da verde: queda en amarillo.

## Desarrollo

- `:core` (Kotlin puro): lectura de la tarjeta, reglas, sesión y textos del globito.
  `./gradlew :core:test`
- `:app` (Android): captura, OCR con ML Kit, servicio de accesibilidad, globito y pantallas.
  `./gradlew :app:connectedDebugAndroidTest` (con un emulador o teléfono conectado)
- Las lecturas reales de ML Kit sobre las capturas de `fixtures/` están en
  `core/src/test/resources/ocr-real/` (`top left texto` por renglón). El test instrumentado las
  vuelca al log con la etiqueta `OCR`; si una oferta real se lee mal, agregá su lectura ahí como
  fixture nuevo y corregí el parser en `:core`.
- Diseño: `docs/superpowers/specs/2026-12-05-semaforo-viajes-design.md`.

### Pruebas en la calle

1. Teléfono por USB con la versión debug instalada (`./gradlew :app:installDebug`). La versión debug
   escribe en el log lo que leyó el OCR y el veredicto, nunca imágenes.
2. `tools/vigilar-ofertas.sh /ruta/a/carpeta`: un resumen por oferta y una captura por el cable.
3. Dejar entrar ofertas sin aceptarlas y comparar cada resumen con su captura.
4. `tools/log-a-corpus.py /ruta/a/carpeta/log.txt <precio> …` copia las lecturas al corpus
   (`core/src/test/resources/ocr-corpus/`). Sumá el valor verdadero de cada oferta a la tabla de
   `LiveCorpusTest`: cada lectura tiene que dar ese valor o marcarse como dudosa, nunca otro.
5. Si una lectura sale mal, corregí el parser en `:core` con su test antes de seguir.

## CI

Cada pull request y cada push a `main` o `develop` corre en GitHub Actions
([`ci.yml`](.github/workflows/ci.yml)):

- **ktlint** (con las reglas de Compose): estilo de Kotlin. Lo que ya existía quedó en
  `*/ktlint-baseline.xml`; el código nuevo tiene que pasar limpio.
- **Tests de `:core`**: parser, reglas y sesión, con el corpus de OCR real anonimizado.
- **Android Lint** de `:app`.
- **APK debug**: se compila y queda para descargar como artifact, junto con los reportes. En CI no
  hay `local.properties`, así que ese APK usa la app ficticia: sirve para verificar el build, no para usar.
- **APK release con R8**: se compila para detectar a tiempo si algo se rompe al minificar.
- **Benchmark del parser** (job aparte, no bloquea): una corrida corta de `:core:ciBenchmark`, con la
  tabla en el resumen del job.

Las ramas van por PR a `develop` y de `develop` a `main`; `main` solo acepta cambios con el CI en verde.
El flujo completo está en [`CONTRIBUTING.md`](CONTRIBUTING.md).
Dependabot propone una vez por semana las actualizaciones de Gradle y de las actions.

Para correr lo mismo en tu compu:

```bash
./gradlew ktlintCheck :core:test :app:lintDebug :app:assembleDebug :app:assembleRelease
```

`./gradlew ktlintFormat` corrige solo lo que se puede corregir automáticamente.

## Performance

Cómo medir cada tramo de una lectura con Perfetto en el teléfono, el benchmark del parser, el tamaño del
APK con R8, LeakCanary y los reportes de Compose: [`docs/performance.md`](docs/performance.md).
