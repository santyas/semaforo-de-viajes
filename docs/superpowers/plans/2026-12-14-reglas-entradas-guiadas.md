# Reglas: entradas guiadas — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Reemplazar los campos de texto libre de Reglas/Zonas por desplegables, reloj y campo de plata con formato.

**Architecture:** La lógica pura (listas de opciones, formato y lectura de pesos y decimales) va a `:core` con tests; los componentes Compose (`ChoiceField`, `MoneyField`, `ClockField`) van a `app/.../ui/Inputs.kt` y se prueban en el Pixel.

**Tech Stack:** Kotlin, Compose Material3 (ExposedDropdownMenuBox, TimePicker), JUnit5/kotlin.test.

**Spec:** `docs/superpowers/specs/2026-12-14-reglas-entradas-guiadas-design.md`

## Global Constraints
- `RuleConfig` y su JSON no cambian.
- Textos en español rioplatense; decimales con coma ("4,80", "0,5").
- Commits Conventional Commits, sin atribución de IA.

## Review Focus
- Valor guardado fuera de la lista (p. ej. 2,3 km, puntaje 4,83): debe aparecer como opción seleccionada, no perderse ni caer al primero.
- Monto vacío en $/km o $/h: Guardar deshabilitado; monto mínimo vacío = sin mínimo.
- Pegar texto con letras o puntos en un campo de plata: se descartan, queda solo el número.
- Montos enormes: tope de 9 dígitos, sin desbordar Long.
- Zona con horario: poder quitarlo (volver a "sin horario").

---

### Task 1: Ayudantes de entrada en el núcleo

**Files:**
- Create: `core/src/main/kotlin/ar/viajes/semaforo/core/rules/Inputs.kt`
- Test: `core/src/test/kotlin/ar/viajes/semaforo/core/rules/InputsTest.kt`

**Interfaces:**
- Produces:
  - `fun formatArs(value: Long): String` — 18000 → "18.000"
  - `fun arsDigits(text: String): String` — solo dígitos, sin ceros a la izquierda, máx. 9
  - `fun formatDecimalEs(value: Double): String` — hasta 2 decimales, sin ceros sobrantes: 0.5→"0,5", 3.0→"3", 4.8→"4,8", 4.85→"4,85"
  - `fun <T : Comparable<T>> withCurrent(options: List<T>, current: T?): List<T>` — agrega y ordena
  - Listas: `PICKUP_KM_OPTIONS` (0.5..6.0 cada 0.5), `PICKUP_MIN_OPTIONS` (1..20), `TRIP_KM_OPTIONS` (10,15,20,25,30,40,50), `RATING_OPTIONS` (4.50..5.00 cada 0.05, redondeado a 2 decimales), `TRIPS_OPTIONS` (0,5,10,20,30,50,100), `MARGIN_OPTIONS` (0,5,10,15,20,25)

- [ ] Step 1: tests: `formatArs(18000)=="18.000"`, `formatArs(950)=="950"`, `formatArs(1234567)=="1.234.567"`; `arsDigits("$ 1.2a00")=="1200"`, `arsDigits("007")=="7"`, `arsDigits("1234567890123")=="123456789"`, `arsDigits("")==""`; `formatDecimalEs(0.5)=="0,5"`, `(3.0)=="3"`, `(4.85)=="4,85"`; `withCurrent(listOf(1.0,2.0),1.5)==listOf(1.0,1.5,2.0)`, `withCurrent(listOf(1.0),1.0)==listOf(1.0)`, `withCurrent(listOf(1.0),null)==listOf(1.0)`; `RATING_OPTIONS.first()==4.5`, `.last()==5.0`, `.size==11`, `4.85 in RATING_OPTIONS`; `PICKUP_KM_OPTIONS.size==12`; `PICKUP_MIN_OPTIONS==(1..20).toList()`.
- [ ] Step 2: `./gradlew :core:test --tests '*InputsTest*'` → FAIL (no compila).
- [ ] Step 3: implementar.
- [ ] Step 4: mismo comando → PASS; `./gradlew :core:test` → todo verde.
- [ ] Step 5: `git commit -m "feat: opciones y formato de entradas de reglas"`

### Task 2: Componentes y pantallas

**Files:**
- Create: `app/src/main/java/ar/viajes/semaforo/ui/Inputs.kt`
- Modify: `app/src/main/java/ar/viajes/semaforo/ui/RulesScreen.kt`, `app/src/main/java/ar/viajes/semaforo/ui/ZonesScreen.kt`

**Interfaces:**
- Consumes: Task 1.
- Produces:
  - `@Composable fun <T> ChoiceField(label: String, value: T, options: List<T>, display: (T) -> String, modifier: Modifier = Modifier, onChange: (T) -> Unit)` — ExposedDropdownMenuBox de solo lectura.
  - `@Composable fun MoneyField(label: String, digits: String, modifier: Modifier = Modifier, onChange: (String) -> Unit)` — guarda dígitos crudos (`arsDigits`), muestra "$ 18.000" con `VisualTransformation` + `OffsetMapping` correcto, teclado `NumberPassword`/`Number`.
  - `@Composable fun ClockField(label: String, minuteOfDay: Int?, modifier: Modifier = Modifier, clearable: Boolean = false, onChange: (Int?) -> Unit)` — campo de solo lectura; al tocar abre diálogo con `TimePicker(is24Hour = true)`; con `clearable` el diálogo ofrece "Quitar".

- [ ] Step 1: crear componentes; reemplazar en `RulesEditor` (franjas: ClockField + 2 MoneyField; recogida km/min, viajes, puntaje "★ 4,8", viaje largo con `null` = "Sin límite", margen "10 %"; monto mínimo MoneyField vacío = null), `FirstSetup` (MoneyField) y `ZonesScreen` (Desde/Hasta con ClockField clearable; horario válido solo si ambos están).
- [ ] Step 2: `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL; `./gradlew :core:test` verde.
- [ ] Step 3: instalar en el Pixel, reactivar el servicio, verificar a ojo cada campo y que la configuración existente se ve igual (captura).
- [ ] Step 4: `git commit -m "feat: reglas con desplegables, reloj y montos con formato"`
