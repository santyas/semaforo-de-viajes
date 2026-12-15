# Semáforo de viajes — Plan 1: núcleo de punta a punta

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Un semáforo flotante que, con la app de viajes en línea, detecta cada oferta, la lee por OCR y muestra 🟢🟡🔴 con el motivo, según mínimos, reglas de pasajero y zonas por barrio/partido configurables.

**Architecture:** Dos módulos Gradle. `:core` (Kotlin/JVM puro, sin Android) contiene todo lo decidible y testeable rápido: parseo de texto OCR, lugares, reglas, re-ofertas, clasificación de pantalla, máquina de estados de la oferta y textos del overlay. `:app` (Android) es una capa fina: servicio de accesibilidad, captura + ML Kit, overlay y configuración con Compose/DataStore.

**Tech Stack:** Kotlin 2.2.21, AGP 8.13.2, Gradle 8.13, Jetpack Compose (BOM), DataStore Preferences, kotlinx.serialization, ML Kit Text Recognition (latín, modelo incluido), JUnit 5 (`kotlin("test")`) en `:core`, AndroidX Test en `:app`.

**Spec:** `docs/superpowers/specs/2026-12-05-semaforo-viajes-design.md`

**Fuera de este plan (planes siguientes, ver final):** radios/polígonos + geocodificación + KML (Plan 2), historial + sugerencias + pausa automática "En viaje" + resultado aceptada/dejada pasar (Plan 3, depende de la recolección con la sonda), pulido visual completo (Plan 4).

## Global Constraints

- `minSdk = 30`, `compileSdk = 36`, `targetSdk = 36`; `jvmTarget = 17`; compilar con el JDK de Android Studio (`/Applications/Android Studio.app/Contents/jbr/Contents/Home`).
- Paquete `ar.viajes.semaforo` (app) y `ar.viajes.semaforo.core` (core). Nombre visible: **"Semáforo de viajes"**.
- Paquete de la app de viajes: `<paquete>` (de `local.properties`).
- **Nunca tocar la app de viajes**: el servicio no declara `canPerformGestures` ni llama `performAction`/`dispatchGesture`.
- **Nunca escribir imágenes a disco.** La captura vive solo en memoria.
- **Nunca verde** si falta o es dudoso un dato que alguna regla necesita (precio, puntaje/cantidad, tramos).
- Overlay solo como `TYPE_ACCESSIBILITY_OVERLAY`; no pedir `SYSTEM_ALERT_WINDOW`.
- Los textos del overlay **no contienen** `ARS`, `min (` ni `km)` (para que el OCR nunca confunda el overlay con la tarjeta).
- Colores del veredicto solo semánticos: verde `#2ECC71`, amarillo `#F5C518`, rojo `#E74C3C`; fondo del overlay `#121212`. La paleta de marca no usa esos tonos.
- Interfaz en español rioplatense (voseo).
- Commits en **Conventional Commits** (`feat:`, `fix:`, `chore:`, `test:`…), **sin** trailers de atribución a IA.
- `spike-lector/` es un proyecto aparte; no se incluye en el build.

## Review Focus

1. **Ruido en la captura** (banner de notificación, etiquetas del mapa, nuestro propio overlay) → el parser lo ignora y lee la tarjeta igual. *Test: fixture `pixel-1` (Task 4) y Task 8 usa `takeScreenshotOfWindow`.*
2. **Dirección partida en dos líneas OCR** → se une en una sola. *Test: fixtures `pixel-1`, `pixel-4`, `telb-5705` (Task 4).*
3. **Puntaje mal leído o ausente** (estrella como `*`, sin estrella, línea faltante) → `rating` nulo y semáforo amarillo "lectura dudosa", jamás verde. *Test: `pixel-3` (Task 4) y `unreadableRatingNeverGreen` (Task 5).*
4. **Cruce de medianoche** en franjas y en horarios de zonas (23:59 / 00:00 / 05:59 / 06:00, horario 22–06) → franja y vigencia correctas. *Test: `bandSelectionWrapsMidnight`, `zoneScheduleWrapsMidnight` (Task 5).*
5. **La misma tarjeta re-leída cada segundo** → no parpadea, no se registra como re-oferta y no cambia el overlay si nada cambió. *Test: `sameCardReReadDoesNotReRender` (Task 7) y `sameShowingIsNotReoffer` (Task 6).*

---

### Task 1: Repositorio y esqueleto Gradle

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `.gitignore`, `local.properties` (no versionado)
- Create: `core/build.gradle.kts`, `core/src/test/kotlin/ar/viajes/semaforo/core/SmokeTest.kt`
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/ar/viajes/semaforo/MainActivity.kt`
- Copy: `gradlew`, `gradlew.bat`, `gradle/wrapper/*` desde `spike-lector/`

**Interfaces:**
- Produces: módulos `:core` (plugin `org.jetbrains.kotlin.jvm`) y `:app` (`com.android.application`, `org.jetbrains.kotlin.android`, `org.jetbrains.kotlin.plugin.compose`, `org.jetbrains.kotlin.plugin.serialization`); `:app` depende de `project(":core")`. En `:core`, `tasks.test { useJUnitPlatform(); systemProperty("fixtures.dir", rootProject.file("fixtures").absolutePath) }`.

- [ ] **Step 1:** `git init` en `la carpeta del proyecto`; `.gitignore` con `.gradle/`, `build/`, `local.properties`, `.idea/`, `*.iml`, `spike-lector/build/`, `spike-lector/app/build/`, `spike-lector/.gradle/`, `*.apk`.
- [ ] **Step 2:** Crear los archivos Gradle. Versiones fijas: AGP `8.13.2`, Kotlin `2.2.21`; el resto (Compose BOM, activity-compose, datastore-preferences, kotlinx-serialization-json, kotlinx-coroutines-android y -play-services, `com.google.mlkit:text-recognition`, androidx.test) en su última versión estable, fijada en `libs.versions.toml`. `local.properties`: `sdk.dir=/Users/santyas/Library/Android/sdk`.
- [ ] **Step 3:** `SmokeTest` con `assertEquals(2, 1 + 1)`; `MainActivity` con un `Text("Semáforo de viajes")` en Compose.
- [ ] **Step 4:** Run: `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew :core:test :app:assembleDebug`
  Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 5:** Commit: `chore: esqueleto gradle con modulos core y app` (incluye `docs/`, `fixtures/`, `spike-lector/` fuente).

---

### Task 2: Números y tramos del texto de la tarjeta

**Files:**
- Create: `core/src/main/kotlin/ar/viajes/semaforo/core/parse/Numbers.kt`
- Test: `core/src/test/kotlin/ar/viajes/semaforo/core/parse/NumbersTest.kt`

**Interfaces:**
- Produces:
  - `fun parseArs(text: String): Long?` — pesos enteros (decimales truncados).
  - `fun parseRating(text: String): RatingRead?` con `data class RatingRead(val rating: Double, val count: Int)`.
  - `fun parseLegHeader(text: String): LegHeader?` con `data class LegHeader(val minutes: Int, val km: Double)`.

Regla de separadores (`parseArs`): quitar `ARS`, `+`, espacios y `/km est.`; si hay `.` y `,`, el que aparece último es decimal; si hay un solo tipo y todos los grupos tras él tienen 3 dígitos, es de miles.

- [ ] **Step 1: Tests**
```kotlin
@Test fun arsFormats() {
    assertEquals(15227L, parseArs("15.227 ARS"))
    assertEquals(3949L, parseArs("ARS3,949"))
    assertEquals(2115L, parseArs("+ARS2,115.00 incluido"))
    assertEquals(2115L, parseArs("+2.115,00 ARS incluido para inicio de"))
    assertEquals(885L, parseArs("+885,00 ARS incluido para inicio de"))
    assertEquals(1006L, parseArs("1.006 ARS/km est."))
    assertEquals(648L, parseArs("648 ARS/km est."))
    assertNull(parseArs("Aceptar"))
}
@Test fun ratingFormats() {
    assertEquals(RatingRead(5.00, 9), parseRating("★ 5,00 (9)"))
    assertEquals(RatingRead(4.95, 180), parseRating("* 4,95 (180)"))
    assertEquals(RatingRead(5.00, 26), parseRating("5.00 (26)"))
    assertEquals(RatingRead(4.79, 56), parseRating("4,79 (56)"))
    assertNull(parseRating("5,00 (9"))   // paréntesis roto → dudoso
}
@Test fun legHeaders() {
    assertEquals(LegHeader(2, 0.3), parseLegHeader("2 min (0.3 km)"))
    assertEquals(LegHeader(48, 32.0), parseLegHeader("48 min (32.0 km)"))
    assertEquals(LegHeader(65, 60.2), parseLegHeader("1 h 5 min (60.2 km)")) // supuesto: viajes > 60 min
    assertNull(parseLegHeader("8 min • 1.9 km • ARS2,078/km est."))
}
```
- [ ] **Step 2:** Run `./gradlew :core:test --tests '*NumbersTest'` → FAIL (no compila).
- [ ] **Step 3:** Implementar las tres funciones en `Numbers.kt` (regex).
- [ ] **Step 4:** Run → PASS.
- [ ] **Step 5:** Commit `feat(core): parseo de montos, puntaje y tramos`.

---

### Task 3: Lugares (barrio / localidad / partido)

**Files:**
- Create: `core/src/main/kotlin/ar/viajes/semaforo/core/model/Place.kt`, `core/src/main/kotlin/ar/viajes/semaforo/core/parse/PlaceParser.kt`
- Test: `core/src/test/kotlin/ar/viajes/semaforo/core/parse/PlaceParserTest.kt`

**Interfaces:**
- Produces:
  - `enum class Jurisdiction { CABA, GBA, UNKNOWN }`
  - `data class Place(val raw: String, val jurisdiction: Jurisdiction, val barrio: String?, val locality: String?, val partido: String?)` y `fun Place.names(): List<String>` (barrio, locality, partido no nulos).
  - `fun parsePlace(raw: String): Place`
  - `fun normalizeName(s: String): String` — minúsculas, sin tildes ni diéresis, espacios colapsados, `_` → espacio.

Reglas: si contiene `CABA - X` → CABA, barrio X; si contiene `BA_CABA_X` → CABA, barrio X; si no, separar por comas: último = partido, anteúltimo = localidad, jurisdicción GBA (si hay ≥ 2 partes), si no UNKNOWN.

- [ ] **Step 1: Tests** (cada fila: entrada → jurisdiction, barrio, locality, partido)
```kotlin
"Campana, CABA - Villa Pueyrredón"        → CABA, "Villa Pueyrredón", null, null
"Concordia 1530, CABA - Villa Devoto"     → CABA, "Villa Devoto", null, null
"Cdad. de la Paz, CABA - Nuñez"           → CABA, "Nuñez", null, null
"Maure 1270, BA_CABA_Colegiales"          → CABA, "Colegiales", null, null
"Junín 1120, Ciudad Madero, La Matanza"   → GBA, null, "Ciudad Madero", "La Matanza"
"Barrio Obrero, Lima y Salta, Ingeniero Budge, Lomas de Zamora" → GBA, null, "Ingeniero Budge", "Lomas de Zamora"
"Lavalle 41, Tigre, Tigre"                → GBA, null, "Tigre", "Tigre"
"Av. Torcuato de Alvear, Don Torcuato, Tigre" → GBA, null, "Don Torcuato", "Tigre"
"Lavalle 1840, Villa Ballester, San Martin"   → GBA, null, "Villa Ballester", "San Martin"
assertEquals(normalizeName("Núñez"), normalizeName("Nuñez")); assertEquals("nunez", normalizeName(" NÚÑEZ "))
```
- [ ] **Step 2:** Run `./gradlew :core:test --tests '*PlaceParserTest'` → FAIL.
- [ ] **Step 3:** Implementar `parsePlace`, `normalizeName` (`java.text.Normalizer` NFD + quitar marcas), `names()`.
- [ ] **Step 4:** Run → PASS.
- [ ] **Step 5:** Commit `feat(core): parseo de barrio, localidad y partido`.

---

### Task 4: Parser de la tarjeta (texto OCR → Offer)

**Files:**
- Create: `core/src/main/kotlin/ar/viajes/semaforo/core/model/Offer.kt`, `core/src/main/kotlin/ar/viajes/semaforo/core/parse/OfferParser.kt`
- Create: `core/src/test/resources/ocr/*.txt` (9 archivos, abajo)
- Test: `core/src/test/kotlin/ar/viajes/semaforo/core/parse/OfferParserTest.kt`

**Interfaces:**
- Consumes: Task 2 y Task 3.
- Produces:
```kotlin
data class OcrLine(val text: String, val top: Int, val left: Int)
enum class Product { STANDARD, PRIORITY, OTHER }
enum class Dispatch { EXCLUSIVE, SHARED }
data class Leg(val minutes: Int, val km: Double, val place: Place)
enum class Field { PRICE, ARS_PER_KM, RATING, PICKUP, TRIP }
data class Offer(
    val product: Product, val productLabel: String, val dispatch: Dispatch,
    val priceArs: Long, val arsPerKmShown: Long?, val includedBonusArs: Long?,
    val rating: Double?, val ratingCount: Int?, val verified: Boolean, val longTripChip: Boolean,
    val pickup: Leg?, val trip: Leg?,
) {
    val totalKm: Double?        // pickup.km + trip.km
    val totalMinutes: Int?      // pickup.minutes + trip.minutes
    val arsPerKm: Long?         // arsPerKmShown ?: priceArs / totalKm (redondeo)
    val arsPerHour: Long?       // priceArs * 60 / totalMinutes (entero)
    val bonusPercent: Int?      // includedBonusArs * 100 / priceArs (entero)
    val key: String             // normalizeName(pickup.place.raw) + "→" + normalizeName(trip.place.raw)
}
sealed interface ParseResult {
    data class Ok(val offer: Offer, val unreadable: Set<Field>) : ParseResult
    data class NotAnOffer(val reason: String) : ParseResult
}
fun parseOffer(lines: List<OcrLine>): ParseResult
```
Reglas: las líneas se ordenan por `top`. Es oferta solo si hay una línea de precio (`^\d{1,3}(\.\d{3})* ARS$` o `^ARS\d[\d,]*$`) **y** una línea `Aceptar` o `Me interesa`; se ignora todo lo anterior a la línea de producto (`<marca>X`, `<marca> Priority`, otra que empiece con `<marca> `) o, si no hay producto, a la de precio. `Dispatch.SHARED` si el botón es `Me interesa`. Dirección = líneas entre el encabezado de tramo y el siguiente encabezado/chip/botón, unidas con un espacio. Campo que no se pudo leer → nulo y se agrega a `unreadable`.

Fixtures (`core/src/test/resources/ocr/<nombre>.txt`, una línea OCR por renglón; `top` = índice × 10 en el test):

```
=== pixel-0.txt ===
21:04
<marca>X
Exclusiva
14.980 ARS
648 ARS/km est.
5,00 (9)
Verificado
2 min (0.3 km)
Amenábar, CABA - Nuñez
33 min (22.8 km)
Junín 1120, Ciudad Madero, La Matanza
Aceptar
=== pixel-1.txt ===
21:04
Depuración por USB activada • ahora
Presiona para desactivarla
Caseros
Buenos Aires
Castelar
Banfield
<marca> Priority
Exclusiva
23.208 ARS
721 ARS/km est.
★ 5,00 (2)
Verificado
+2.115,00 ARS incluido para inicio de
2 min (0.2 km)
Cdad. de la Paz, CABA - Nuñez
48 min (32.0 km)
Barrio Obrero, Lima y Salta, Ingeniero
Budge, Lomas de Zamora
Viaje largo (40+ min)
Aceptar
=== pixel-2.txt ===
<marca> Priority
Exclusiva
15.404 ARS
2.751 ARS/km est.
4,96 (130)
+885,00 ARS incluido para inicio de
2 min (0.5 km)
Núñez, CABA - Nuñez
20 min (5.1 km)
Maure 1270, BA_CABA_Colegiales
Aceptar
=== pixel-3.txt ===
<marca>X
Exclusiva
13.886 ARS
1.006 ARS/km est.
* 4,95 (180)
5 min (1.1 km)
Quesada, CABA - Nuñez
30 min (12.7 km)
Lavalle 1840, Villa Ballester, San Martin
Aceptar
=== pixel-4.txt ===
<marca>X
Exclusiva
12.537 ARS
589 ARS/km est.
4,79 (56)
Verificado
7 min (1.8 km)
11 de Septiembre de 1888, CABA -
Belgrano
26 min (19.5 km)
Av. Torcuato de Alvear, Don Torcuato,
Tigre
Aceptar
=== pixel-5.txt ===
<marca>X
Exclusiva
15.227 ARS
662 ARS/km est.
5,00 (9)
Verificado
2 min (0.3 km)
Amenábar, CABA - Nuñez
34 min (22.7 km)
Junín 1120, Ciudad Madero, La Matanza
Aceptar
=== pixel-6.txt ===
<marca>X
Exclusiva
23.372 ARS
1.097 ARS/km est.
4,94 (369)
2 min (0.3 km)
Amenábar, CABA - Nuñez
29 min (21.0 km)
Lavalle 41, Tigre, Tigre
Aceptar
=== telb-3949.txt ===
7:08
Ciria Bar
AVENIDA SAN MARTÍN
<marca>X
Exclusivo
ARS3,949
8 min • 1.9 km • ARS2,078/km est.
5.00 (26)
2 min (0.5 km)
Campana, CABA - Villa Pueyrredón
6 min (1.4 km)
Concordia 1530, CABA - Villa Devoto
Aceptar
=== telb-5705.txt ===
Hospital Alemán
Sanatorio de la Providencia
<marca>X
ARS5,705
18 min • 3.0 km • ARS1,902/km est.
4.98 (99)
+ARS2,115.00 incluido
4 min (0.5 km)
Av. Pueyrredón, CABA - Balvanera
14 min (2.5 km)
Marcelo Torcuato de Alvear 1450,
CABA - Recoleta
Me interesa
```

- [ ] **Step 1: Tests.** Un test parametrizado por fixture que compara contra esta tabla (y `unreadable` vacío en todos):

| fixture | product | dispatch | price | /km tarjeta | bono | rating | n | verif. | largo | pickup (min, km, barrio/localidad) | trip (min, km, barrio/localidad, partido) |
|---|---|---|---|---|---|---|---|---|---|---|---|
| pixel-0 | STANDARD | EXCLUSIVE | 14980 | 648 | null | 5.00 | 9 | sí | no | 2, 0.3, Nuñez | 33, 22.8, Ciudad Madero, La Matanza |
| pixel-1 | PRIORITY | EXCLUSIVE | 23208 | 721 | 2115 | 5.00 | 2 | sí | sí | 2, 0.2, Nuñez | 48, 32.0, Ingeniero Budge, Lomas de Zamora |
| pixel-2 | PRIORITY | EXCLUSIVE | 15404 | 2751 | 885 | 4.96 | 130 | no | no | 2, 0.5, Nuñez | 20, 5.1, Colegiales (CABA) |
| pixel-3 | STANDARD | EXCLUSIVE | 13886 | 1006 | null | 4.95 | 180 | no | no | 5, 1.1, Nuñez | 30, 12.7, Villa Ballester, San Martin |
| pixel-4 | STANDARD | EXCLUSIVE | 12537 | 589 | null | 4.79 | 56 | sí | no | 7, 1.8, Belgrano | 26, 19.5, Don Torcuato, Tigre |
| pixel-5 | STANDARD | EXCLUSIVE | 15227 | 662 | null | 5.00 | 9 | sí | no | 2, 0.3, Nuñez | 34, 22.7, Ciudad Madero, La Matanza |
| pixel-6 | STANDARD | EXCLUSIVE | 23372 | 1097 | null | 4.94 | 369 | no | no | 2, 0.3, Nuñez | 29, 21.0, Tigre, Tigre |
| telb-3949 | STANDARD | EXCLUSIVE | 3949 | 2078 | null | 5.00 | 26 | no | no | 2, 0.5, Villa Pueyrredón | 6, 1.4, Villa Devoto (CABA) |
| telb-5705 | STANDARD | SHARED | 5705 | 1902 | 2115 | 4.98 | 99 | no | no | 4, 0.5, Balvanera | 14, 2.5, Recoleta (CABA) |

  Derivados: `pixel-6` → `totalKm 21.3`, `totalMinutes 31`, `arsPerHour 45236`; `pixel-2` → `arsPerHour 42010`; `telb-3949` → `arsPerHour 29617`; `telb-5705` → `bonusPercent 37`; `pixel-0.key == pixel-5.key`.
  Además:
  - `notAnOfferWithoutButton`: `pixel-0` sin la línea `Aceptar` → `NotAnOffer`.
  - `notAnOfferHomeScreen`: líneas `"+2.385 ARS", "+1.775 ARS", "1-2 min", "Buscando viajes"` → `NotAnOffer`.
  - `brokenRatingIsUnreadable`: `pixel-0` con `5,00 (9` → `Ok` con `rating == null` y `Field.RATING in unreadable`.
- [ ] **Step 2:** Run `./gradlew :core:test --tests '*OfferParserTest'` → FAIL.
- [ ] **Step 3:** Implementar `Offer.kt` y `parseOffer` en `OfferParser.kt`.
- [ ] **Step 4:** Run → PASS (los 9 fixtures + 3 casos).
- [ ] **Step 5:** Commit `feat(core): parser de tarjetas de oferta desde texto OCR`.

---

### Task 5: Motor de reglas (veredicto)

**Files:**
- Create: `core/src/main/kotlin/ar/viajes/semaforo/core/rules/RuleConfig.kt`, `core/src/main/kotlin/ar/viajes/semaforo/core/rules/Evaluate.kt`
- Test: `core/src/test/kotlin/ar/viajes/semaforo/core/rules/EvaluateTest.kt`

**Interfaces:**
- Consumes: `Offer`, `Field`, `Place.names()`, `normalizeName`.
- Produces:
```kotlin
enum class Light { GREEN, YELLOW, RED }
@Serializable data class Band(val name: String, val startMinute: Int, val minArsPerKm: Long, val minArsPerHour: Long)
@Serializable data class Schedule(val fromMinute: Int, val toMinute: Int)   // puede cruzar medianoche
@Serializable enum class ZoneCategory { PREFERRED, NEUTRAL, AVOID }
@Serializable data class NamedZone(val name: String, val category: ZoneCategory, val schedule: Schedule? = null)
@Serializable data class RuleConfig(
    val bands: List<Band>,
    val maxPickupKm: Double = 3.0, val maxPickupMinutes: Int = 8,
    val maxTripKm: Double? = null, val minFareArs: Long? = null,
    val minPassengerTrips: Int = 20, val minPassengerRating: Double = 4.8,
    val yellowMarginPct: Int = 10,
    val zones: List<NamedZone> = emptyList(),
    val originMustBePreferred: Boolean = false,
)
fun defaultBands(minArsPerKm: Long, minArsPerHour: Long): List<Band> // "Madrugada" 0, "Día" 360, "Noche" 1200
fun bandAt(bands: List<Band>, minuteOfDay: Int): Band
enum class Criterion { READ, PASSENGER, ORIGIN_ZONE, DEST_ZONE, PICKUP, ARS_PER_KM, ARS_PER_HOUR, MIN_FARE, LONG_TRIP }
data class Reason(val criterion: Criterion, val light: Light, val short: String)
data class Verdict(val light: Light, val main: Reason?, val reasons: List<Reason>, val info: List<String>)
fun evaluate(offer: Offer, unreadable: Set<Field>, config: RuleConfig, minuteOfDay: Int): Verdict
```
Semántica (spec §5.3–5.5): si `unreadable` no está vacío → motivo `READ/YELLOW/"lectura dudosa"`, y los criterios cuyo dato es nulo no generan motivo propio (el amarillo de lectura ya impide el verde). Color = peor de los motivos; `main` = primer motivo rojo, si no el primer amarillo, en el orden del enum `Criterion`; `null` si todo verde. Amarillo por margen: valor ≥ mínimo pero < mínimo × (1 + margen/100). Una zona matchea si `normalizeName(zone.name)` es igual a algún `normalizeName` de `place.names()` y su `schedule` está vigente; si varias matchean, gana la más restrictiva (AVOID > NEUTRAL > PREFERRED). Textos exactos de `short`: `"lectura dudosa"`, `"pasajero nuevo"`, `"puntaje bajo"`, `"zona a evitar (origen)"`, `"zona a evitar (destino)"`, `"fuera de tus zonas"`, `"lejos del pasajero"`, `"$/km bajo"`, `"$/km justo"`, `"$/h bajo"`, `"$/h justo"`, `"monto bajo"`, `"viaje largo"`. `info` (en este orden, solo los que apliquen): `"Priority"`, `"Me interesa"`, `"Verificado"`, `"Dinámica 37%"`, `"Destino preferido"`.

- [ ] **Step 1: Tests** (config base `c = RuleConfig(bands = defaultBands(1800, 22000))`, fixtures parseados con `parseOffer` de Task 4):
  - `pixel6RedForArsPerKm`: `pixel-6` a las 21:09 → `RED`, `main.short == "$/km bajo"`.
  - `priorityGreen`: `pixel-2` → `GREEN`, `main == null`, `info == listOf("Priority", "Dinámica 5%")`.
  - `telBGreen`: `telb-3949` → `GREEN`; con `defaultBands(1900, 22000)` → `YELLOW`, `main.short == "$/km justo"` (2078 < 2090).
  - `fewTripsRed`: `pixel-0` (9 viajes, verificado) → `RED`, `main.short == "pasajero nuevo"`.
  - `lowRatingRed`: `pixel-4` (4,79) → reasons contiene `PASSENGER/RED/"puntaje bajo"`.
  - `unreadableRatingNeverGreen`: `pixel-2` con `rating = null` y `unreadable = setOf(Field.RATING)` → `YELLOW`, `main.short == "lectura dudosa"`.
  - `pickupTooFar`: `pixel-3` con `pickup.minutes = 9` → `RED`, `"lejos del pasajero"`.
  - `avoidDestination`: zona `NamedZone("Tigre", AVOID)` + `pixel-6` → reasons contiene `DEST_ZONE/RED`.
  - `zoneNameAccentInsensitive`: `NamedZone("Núñez", AVOID)` + `pixel-2` → `ORIGIN_ZONE/RED`.
  - `zoneScheduleWrapsMidnight`: `NamedZone("Nuñez", AVOID, Schedule(1320, 360))` + `pixel-2`: a 1410 (23:30) → `ORIGIN_ZONE/RED`; a 1260 (21:00) → sin motivo de zona; a 300 (05:00) → `RED`.
  - `originMustBePreferred`: zonas `[NamedZone("Vicente López", PREFERRED)]`, `originMustBePreferred = true`, `pixel-2` → `RED`, `"fuera de tus zonas"`.
  - `minFare`: `minFareArs = 15000`, `pixel-3` → `MIN_FARE/RED/"monto bajo"`.
  - `longTripYellow`: `maxTripKm = 20.0`, `pixel-0` → contiene `LONG_TRIP/YELLOW/"viaje largo"`.
  - `bandSelectionWrapsMidnight`: bandas `defaultBands` → `bandAt(…, 1439).name == "Noche"`, `0 → "Madrugada"`, `359 → "Madrugada"`, `360 → "Día"`, `1199 → "Día"`, `1200 → "Noche"`.
- [ ] **Step 2:** Run `./gradlew :core:test --tests '*EvaluateTest'` → FAIL.
- [ ] **Step 3:** Implementar `RuleConfig.kt` (agregar plugin de serialización a `:core`) y `evaluate`/`bandAt`/`defaultBands` en `Evaluate.kt`.
- [ ] **Step 4:** Run → PASS.
- [ ] **Step 5:** Commit `feat(core): motor de reglas con veto`.

---

### Task 6: Re-ofertas

**Files:**
- Create: `core/src/main/kotlin/ar/viajes/semaforo/core/session/ReofferTracker.kt`
- Test: `core/src/test/kotlin/ar/viajes/semaforo/core/session/ReofferTrackerTest.kt`

**Interfaces:**
- Produces: `data class Reoffer(val previousPriceArs: Long, val deltaArs: Long, val minutesAgo: Int)`; `class ReofferTracker(private val windowMinutes: Int = 30) { fun register(offer: Offer, atMillis: Long): Reoffer? }`. Mismo `offer.key` y mismo precio dentro de 60 s = misma aparición → `null` y no actualiza.

- [ ] **Step 1: Tests:** `reofferDetected` (`pixel-0` en t, `pixel-5` en t+4 min → `Reoffer(14980, 247, 4)`); `sameShowingIsNotReoffer` (`pixel-0` en t y t+5 s → segundo `null`); `expiredWindow` (t+31 min → `null`); `differentTrip` (`pixel-0` y luego `pixel-6` → `null`).
- [ ] **Step 2:** Run → FAIL. **Step 3:** Implementar. **Step 4:** Run → PASS.
- [ ] **Step 5:** Commit `feat(core): deteccion de re-ofertas`.

---

### Task 7: Clasificación de pantalla y sesión de oferta

**Files:**
- Create: `core/src/main/kotlin/ar/viajes/semaforo/core/session/ScreenClassifier.kt`, `core/src/main/kotlin/ar/viajes/semaforo/core/session/OfferSession.kt`
- Test: `core/src/test/kotlin/ar/viajes/semaforo/core/session/ScreenClassifierTest.kt`, `core/src/test/kotlin/ar/viajes/semaforo/core/session/OfferSessionTest.kt`

**Interfaces:**
- Consumes: `ParseResult`, `Offer`, `Verdict`, `ReofferTracker`.
- Produces:
```kotlin
data class WindowSnapshot(val packageName: String?, val nodeCount: Int, val textCount: Int, val viewIds: Set<String>, val texts: List<String>)
enum class ScreenState { NOT_TARGET, OFFER_HIDDEN, READABLE }
fun classify(windows: List<WindowSnapshot>): ScreenState
// HIDDEN: alguna ventana de <paquete> con textCount == 0 y "<paquete>:id/rxmap" en viewIds.

sealed interface OverlayCommand {
    data object Watching : OverlayCommand
    data class ShowVerdict(val offer: Offer, val verdict: Verdict, val reoffer: Reoffer?) : OverlayCommand
}
enum class Next { NONE, READ_NOW, READ_AGAIN_IN_1S }
class OfferSession(private val evaluate: (Offer, Set<Field>) -> Verdict, private val tracker: ReofferTracker) {
    var paused: Boolean
    fun onScreen(state: ScreenState, atMillis: Long): Next
    fun onRead(result: ParseResult, atMillis: Long): Pair<OverlayCommand?, Next>
}
```
Comportamiento: pausado → todo `NONE`/`null`. `HIDDEN` sin tarjeta activa → `READ_NOW`. `Ok` → si es la misma tarjeta activa (mismo `key` y precio) devuelve `null` + `READ_AGAIN_IN_1S`; si es nueva, registra en el tracker una sola vez y devuelve `ShowVerdict` + `READ_AGAIN_IN_1S`. `NotAnOffer` con tarjeta activa → cuenta fallos; al 2.º seguido devuelve `Watching` + `NONE` y olvida la tarjeta. `NotAnOffer` sin tarjeta → `null` + `NONE`.

- [ ] **Step 1: Tests.** `ScreenClassifierTest` carga los JSON de la sonda desde `System.getProperty("fixtures.dir")` con un helper de test `fun snapshotsFromProbeJson(file: File): List<WindowSnapshot>` (cuenta nodos y nodos con `text`/`desc` por ventana, junta `id`):
  - los 7 de `fixtures/ofertas-pixel7a/*.json` → `OFFER_HIDDEN`;
  - `pantallas-no-oferta/offer-20261205-210304-896-texto.json`, `…210414-447…`, `…210811-648…` → `READABLE`;
  - `…210401-245…` (diálogo de permiso) y `…210541-029…` (Ajustes) → `NOT_TARGET`.
  
  `OfferSessionTest`: `sameCardReReadDoesNotReRender`, `twoMissesClose` (1 fallo → sigue; 2 → `Watching`), `pausedIgnoresEverything`, `newCardAfterCloseShowsVerdict`, `reofferAttachedOnce` (`pixel-0`, cierre, `pixel-5` 4 min después → `ShowVerdict.reoffer.deltaArs == 247`).
- [ ] **Step 2:** Run → FAIL. **Step 3:** Implementar. **Step 4:** Run → PASS.
- [ ] **Step 5:** Commit `feat(core): clasificacion de pantalla y sesion de oferta`.

---

### Task 8: Lector de pantalla (captura + ML Kit)

**Files:**
- Create: `app/src/main/java/ar/viajes/semaforo/read/ScreenReader.kt`
- Create: `app/src/androidTest/assets/` con copias de `fixtures/ofertas-pixel7a/offer-20261205-210406-467-estructura.jpg` (`pixel-0.jpg`), `…210427-142…` (`pixel-1.jpg`), `fixtures/ofertas-telb/oferta-5705.jpg` (`telb-5705.jpg`)
- Test: `app/src/androidTest/java/ar/viajes/semaforo/read/ScreenReaderTest.kt`

**Interfaces:**
- Consumes: `OcrLine`, `parseOffer`.
- Produces: `class ScreenReader { suspend fun recognize(bitmap: Bitmap): List<OcrLine>; suspend fun capture(service: AccessibilityService, targetWindowId: Int?): Bitmap? }`. `recognize` devuelve **líneas** de ML Kit (`TextBlock.lines`) con `boundingBox.top/left`. `capture` usa `takeScreenshotOfWindow(targetWindowId, …)` si API ≥ 34 y hay id (excluye nuestro overlay), si no `takeScreenshot(DEFAULT_DISPLAY, …)`; copia el `HardwareBuffer` a `ARGB_8888` y lo cierra. Nada se escribe a disco.

- [ ] **Step 1: Test instrumentado** `recognizesFixtures`: para cada imagen, `parseOffer(recognize(bitmap))` es `Ok` con: `pixel-0` → price 14980, rating 5.00, count 9, trip.km 22.8; `pixel-1` → price 23208, `PRIORITY`, trip.place.partido "Lomas de Zamora", `longTripChip`; `telb-5705` → price 5705, `SHARED`, bono 2115. Si ML Kit lee distinto que los `.txt` de Task 4, agregar el caso como fixture de texto nuevo en `:core` y ajustar el parser ahí (no en el test).
- [ ] **Step 2:** Arrancar el emulador `Pixel_9_37_-_35_o_mas` y correr `./gradlew :app:connectedDebugAndroidTest` → FAIL (no existe `ScreenReader`).
- [ ] **Step 3:** Implementar `ScreenReader` (ML Kit `TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)`, `await()` de coroutines-play-services).
- [ ] **Step 4:** Run → PASS.
- [ ] **Step 5:** Commit `feat(app): lectura de pantalla con ML Kit`.

---

### Task 9: Overlay del semáforo

**Files:**
- Create: `core/src/main/kotlin/ar/viajes/semaforo/core/overlay/OverlayText.kt`
- Create: `app/src/main/java/ar/viajes/semaforo/overlay/SemaforoOverlay.kt`
- Test: `core/src/test/kotlin/ar/viajes/semaforo/core/overlay/OverlayTextTest.kt`

**Interfaces:**
- Consumes: `OverlayCommand`, `Verdict`, `Light`.
- Produces:
```kotlin
enum class OverlayMode { PAUSED, NOT_CONFIGURED, WATCHING, VERDICT }
data class OverlayContent(val mode: OverlayMode, val light: Light?, val title: String, val lines: List<String>)
fun formatThousands(n: Long): String            // 45236 → "45.236"
fun overlayContent(command: OverlayCommand?, paused: Boolean, configured: Boolean): OverlayContent
class SemaforoOverlay(private val service: AccessibilityService, private val prefs: SharedPreferences) {
    fun show(); fun render(content: OverlayContent); fun remove()
    var onTogglePause: () -> Unit
}
```
Textos exactos: PAUSED → title `"Pausado"`; NOT_CONFIGURED → `"Configurá tus mínimos"`; WATCHING → `"Mirando ofertas"`; VERDICT → title = `"Conviene"` si verde, si no `verdict.main.short`; `lines[0] = "${formatThousands(arsPerKm)}/km · ${formatThousands(arsPerHour)}/h"`; `lines[1] = "★${rating con coma, 2 decimales} (${count})"` + `" · " + info.joinToString(" · ")` si hay info; si hay re-oferta, `lines[2] = "Volvió, +${formatThousands(delta)}"` (o `−` si bajó). Valores nulos se muestran como `"?"`.
Vista: fondo `#121212`, radio 24 dp, borde/indicador del color de `Light`, compacta (title + lines[0]); tocar alterna expandida (todas las líneas + `verdict.reasons` como lista); mantener presionado → `onTogglePause`; arrastrable; posición guardada en `prefs` (`overlay_x`, `overlay_y`); posición inicial arriba a la derecha (no tapa la tarjeta, que ocupa la mitad inferior).

- [ ] **Step 1: Tests** `OverlayTextTest`: `formatThousands(45236) == "45.236"`; `pixel-6` evaluado (Task 5, config base) → `title == "$/km bajo"`, `lines[0] == "1.097/km · 45.236/h"`, `lines[1] == "★4,94 (369)"`; `pixel-2` → `title == "Conviene"`, `lines[1] == "★4,96 (130) · Priority · Dinámica 5%"`; ningún texto de ningún modo contiene `"ARS"`, `"min ("` ni `"km)"`.
- [ ] **Step 2:** Run `./gradlew :core:test --tests '*OverlayTextTest'` → FAIL. **Step 3:** Implementar `OverlayText.kt`; luego `SemaforoOverlay` (sin test unitario). **Step 4:** Run → PASS.
- [ ] **Step 5:** Commit `feat: textos y vista del semaforo flotante`.

---

### Task 10: Servicio de accesibilidad (cableado)

**Files:**
- Create: `app/src/main/java/ar/viajes/semaforo/service/SemaforoService.kt`, `app/src/main/res/xml/semaforo_service.xml`, `app/src/main/java/ar/viajes/semaforo/service/WindowSnapshots.kt`
- Modify: `app/src/main/AndroidManifest.xml` (servicio con `BIND_ACCESSIBILITY_SERVICE`, `exported="true"`, `<queries>` de `<paquete>` (de `local.properties`)), `app/src/main/res/values/strings.xml`

**Interfaces:**
- Consumes: `classify`, `OfferSession`, `ScreenReader`, `parseOffer`, `evaluate`, `overlayContent`, `SemaforoOverlay`, y de Task 11 `SettingsRepository.config: Flow<RuleConfig?>` y `SettingsRepository.paused: Flow<Boolean>` (en esta task usar un `RuleConfig` fijo de prueba si Task 11 no está; se reemplaza en Task 11).
- Produces: `fun AccessibilityService.snapshotWindows(): List<WindowSnapshot>` en `WindowSnapshots.kt`.

Config XML: `typeWindowStateChanged|typeWindowContentChanged|typeWindowsChanged`, `flagRetrieveInteractiveWindows|flagReportViewIds|flagIncludeNotImportantViews`, `canRetrieveWindowContent="true"`, `canTakeScreenshot="true"`, `notificationTimeout="100"`, **sin** `packageNames` (la oferta puede venir en otra ventana) y filtrando en código. Debounce de eventos 250 ms; `READ_AGAIN_IN_1S` con `Handler.postDelayed(1000)`; la lectura (captura + OCR + parseo) en `Dispatchers.Default`, una a la vez (si hay una en curso, se descarta la nueva).

- [ ] **Step 1:** Implementar `snapshotWindows()` y `SemaforoService` uniendo las piezas; minuto del día con `LocalTime.now()`.
- [ ] **Step 2:** Build e instalar: `./gradlew :app:installDebug` (teléfono por USB); habilitar con `adb shell settings put secure enabled_accessibility_services ar.viajes.semaforo/.service.SemaforoService` (si la sonda sigue activa, desactivarla antes: el valor reemplaza la lista).
- [ ] **Step 3: Verificación manual** en el Pixel con la app de viajes en línea: el overlay muestra "Mirando ofertas"; ante una oferta pasa a color en ≤ ~1 s con motivo correcto; al irse la tarjeta vuelve a "Mirando ofertas"; mantener presionado pausa/reanuda; en otras apps no hace nada. Anotar cualquier lectura incorrecta como fixture nuevo en `:core` (Task 4).
- [ ] **Step 4:** Commit `feat(app): servicio de accesibilidad del semaforo`.

---

### Task 11: Configuración (DataStore + Compose)

**Files:**
- Create: `core/src/main/kotlin/ar/viajes/semaforo/core/rules/ConfigJson.kt`, `core/src/main/kotlin/ar/viajes/semaforo/core/zones/KnownPlaces.kt`
- Create: `app/src/main/java/ar/viajes/semaforo/settings/SettingsRepository.kt`, `app/src/main/java/ar/viajes/semaforo/ui/` (`Theme.kt`, `HomeScreen.kt`, `RulesScreen.kt`, `ZonesScreen.kt`, `Nav.kt`)
- Modify: `MainActivity.kt`, `SemaforoService.kt` (leer config y pausa del repositorio)
- Test: `core/src/test/kotlin/ar/viajes/semaforo/core/rules/ConfigJsonTest.kt`, `core/src/test/kotlin/ar/viajes/semaforo/core/zones/KnownPlacesTest.kt`

**Interfaces:**
- Produces:
  - `fun RuleConfig.toJson(): String`, `fun ruleConfigFromJson(s: String): RuleConfig`
  - `val CABA_BARRIOS: List<String>` (los 48), `val GBA_PARTIDOS: List<String>` (los 24 del conurbano), `fun suggestPlaces(query: String): List<String>` (por `normalizeName` prefijo/contiene, barrios primero).
  - `class SettingsRepository(context: Context) { val config: Flow<RuleConfig?>; val paused: Flow<Boolean>; suspend fun save(config: RuleConfig); suspend fun setPaused(p: Boolean) }` — `config` nulo hasta el primer guardado (→ overlay `NOT_CONFIGURED`).
  - Alias de partido: el matcheo de zonas acepta `"San Martin"` ≡ `"General San Martín"` (agregar alias en `KnownPlaces` y usarlos en `evaluate` vía `normalizeName`).

Listas exactas:
- `CABA_BARRIOS`: Agronomía, Almagro, Balvanera, Barracas, Belgrano, Boedo, Caballito, Chacarita, Coghlan, Colegiales, Constitución, Flores, Floresta, La Boca, La Paternal, Liniers, Mataderos, Monte Castro, Montserrat, Nueva Pompeya, Núñez, Palermo, Parque Avellaneda, Parque Chacabuco, Parque Chas, Parque Patricios, Puerto Madero, Recoleta, Retiro, Saavedra, San Cristóbal, San Nicolás, San Telmo, Vélez Sársfield, Versalles, Villa Crespo, Villa del Parque, Villa Devoto, Villa General Mitre, Villa Lugano, Villa Luro, Villa Ortúzar, Villa Pueyrredón, Villa Real, Villa Riachuelo, Villa Santa Rita, Villa Soldati, Villa Urquiza.
- `GBA_PARTIDOS`: Almirante Brown, Avellaneda, Berazategui, Esteban Echeverría, Ezeiza, Florencio Varela, General San Martín, Hurlingham, Ituzaingó, José C. Paz, La Matanza, Lanús, Lomas de Zamora, Malvinas Argentinas, Merlo, Moreno, Morón, Quilmes, San Fernando, San Isidro, San Miguel, Tigre, Tres de Febrero, Vicente López.

Pantallas (dirección visual spec §5.9, tema oscuro, tarjetas radio 28 dp, cifras grandes, chips en mayúsculas):
- **Inicio**: estado del servicio (activo/inactivo + botón "Abrir Accesibilidad"), interruptor Mirando/Pausado, resumen de mínimos de la franja actual.
- **Reglas**: por franja (nombre, hora de inicio, mín. $/km, mín. $/h); tramo máx. (km, min); viaje largo (km, opcional); monto mínimo (opcional, vacío por defecto); pasajero (mín. viajes 20, mín. puntaje 4,8); margen amarillo (10 %). Primer uso: pide $/km y $/h y crea `defaultBands`.
- **Zonas**: lista de `NamedZone`; agregar con buscador (`suggestPlaces` + texto libre); categoría (Preferida / Neutral / Evitar); horario opcional (desde/hasta); interruptor "Solo trabajo en mis zonas preferidas" (`originMustBePreferred`).

- [ ] **Step 1: Tests:** `roundTrip` (config con 3 bandas, 2 zonas con y sin horario, `minFareArs = null` → `ruleConfigFromJson(c.toJson()) == c`); `knownPlaces` (`CABA_BARRIOS.size == 48`, `GBA_PARTIDOS.size == 24`, `suggestPlaces("nun").first() == "Núñez"`, `suggestPlaces("vicente").first() == "Vicente López"`); en `EvaluateTest` agregar `sanMartinAlias` (`NamedZone("General San Martín", AVOID)` + `pixel-3` → `DEST_ZONE/RED`).
- [ ] **Step 2:** Run `./gradlew :core:test` → FAIL. **Step 3:** Implementar core; luego repositorio y pantallas. **Step 4:** Run `./gradlew :core:test :app:assembleDebug` → PASS / BUILD SUCCESSFUL.
- [ ] **Step 5: Verificación manual** en el emulador: primer uso pide mínimos; guardar, cerrar y reabrir conserva todo; agregar "Tigre" como Evitar y verlo en la lista.
- [ ] **Step 6:** Commit `feat(app): configuracion de reglas y zonas por barrio`.

---

### Task 12: Prueba real y README

**Files:**
- Create: `README.md` (instalación por `adb`, activar servicio, "Permitir ajustes restringidos" si se instala sin cable, no activar Protección avanzada, cómo pausar).

- [ ] **Step 1:** Instalar en el Pixel (`./gradlew :app:installDebug`), desactivar la sonda, activar el semáforo, cargar los mínimos y las 2–3 zonas de ejemplo del usuario.
- [ ] **Step 2: Verificación con el usuario** en un turno real: ≥ 5 ofertas; para cada una, comparar lo que muestra el semáforo con la tarjeta (precio, $/km, $/h, pasajero, zona). Toda discrepancia se convierte en fixture de texto en `:core` + corrección del parser (TDD) antes de cerrar la task.
- [ ] **Step 3:** Commit `docs: instalacion y uso`.

---

## Planes siguientes (a escribir cuando termine este)

- **Plan 2 — Zonas precisas:** radios y polígonos; importar KML (My Maps; radio como punto con metros en el nombre, p. ej. "Evitar 300m") y GeoJSON; geocodificación del destino y de la recogida (calle más cercana al GPS dentro del barrio) con caché; resultado provisional nunca verde + actualización en el lugar (spec §5.5).
- **Plan 3 — Historial y aprendizaje:** depende de la recolección con la sonda durante un viaje completo. Detección de "En viaje" y pausa automática, resultado aceptada/dejada pasar, historial local con purga a 90 días, modo diagnóstico, sugerencias confirmables (spec §5.1, §5.6).
- **Plan 4 — Pulido visual:** aplicar a fondo la dirección de `docs/referencias-visuales/` en app y overlay.
