# Semáforo de viajes — Diseño

Fecha: 2026-12-05 · Estado: borrador para aprobación

## 1. Intención y por qué

App Android personal para un conductor de apps de viajes en Buenos Aires (CABA / zona norte del conurbano).
Corre en segundo plano mientras usa la app de viajes y, cuando entra una oferta de viaje, muestra un
**semáforo flotante** (🟢🟡🔴) que dice si conviene tomarla, según sus propios criterios de
rentabilidad, seguridad de zonas y calidad del pasajero.

El conductor quiere **saber de un vistazo** si puede tomar el viaje con tranquilidad, sin hacer
cuentas en los ~15 s que dura la oferta, y **ir afinando sus criterios** con el tiempo a partir de lo
que realmente hace. La app **no acepta ni toca nada**: solo informa.

Usuario de v1: el conductor (Pixel 7a, Android 17). Un segundo conductor (otro teléfono y
otro formato de tarjeta) queda para después: en v1 el parser tolera su formato, pero no se
verifica en su teléfono ni se contemplan configuraciones por dispositivo.

## 2. Objetivos, no-objetivos, anti-objetivos

**Objetivos**
- Detectar cada oferta de la app de viajes y mostrar el veredicto en ≤ ~1 s desde que aparece la tarjeta.
- Veredicto explicable: color + motivo principal ("🟡 $/h bajo"); al tocar, detalle por criterio.
- Criterios configurables: rentabilidad, tramo hasta el pasajero, pasajero, zonas, horario.
- Historial local de ofertas + **sugerencias** de ajuste que el conductor confirma o descarta.
- Pausa manual y pausa automática durante un viaje.

**No-objetivos (v1)**
- Aceptar, rechazar o tocar nada en la app de viajes. Nada de gestos automáticos.
- Lectura con IA en la nube (queda como posible respaldo futuro, ver §4).
- Editor de mapas dentro de la app (radios y polígonos se dibujan en Google My Maps y se importan).
- Control del volumen de la app de viajes (descartado por el usuario).
- Publicar en Play Store. Se instala por cable (`adb install`).
- Otras apps de viajes.

**Anti-objetivos (sería un fracaso aunque "funcione")**
- Un **verde falso**: marcar verde una oferta que rompe una regla excluyente. Ante la duda (OCR
  dudoso, dato faltante, zona no resuelta) nunca verde: amarillo con el motivo.
- Distraer al manejar: nada de textos largos, sonidos ni animaciones llamativas.
- Capturar o analizar fuera de ofertas, guardar imágenes, o llenar el almacenamiento.
- Gastar batería de forma notoria mientras no hay ofertas.
- Que la app cambie criterios sola (el aprendizaje solo sugiere).

## 3. Restricciones y hechos verificados

Verificado con una sonda en el teléfono del conductor (Pixel 7a, Android 17, app de viajes en su versión de ese momento),
7 ofertas reales. Ejemplos en `fixtures/ofertas-pixel7a/` (captura + volcado de accesibilidad) y
`fixtures/ofertas-telb/` (capturas de otro teléfono, otro formato). Código de la sonda en
`spike-lector/`.

- **La app de viajes oculta la tarjeta de oferta del árbol de accesibilidad.** Mientras la oferta está en
  pantalla, la ventana de la app de viajes queda reducida a ~34 nodos sin ningún texto: solo el mapa
  (`<paquete>:id/rxmap`, marcadores) y un `id/online_view` vacío. La tarjeta no existe en
  el árbol. Coincide con proyectos open source de 2026 (FKUB, autodriver).
- **Fuera de las ofertas, las pantallas de la app de viajes sí son legibles** (inicio, ganancias, textos de
  zonas dinámicas "+2.385 ARS", etc.).
- **La captura de pantalla del servicio de accesibilidad sale nítida** (no hay FLAG_SECURE) → el OCR
  es viable.
- **Una ventana `TYPE_ACCESSIBILITY_OVERLAY` se ve encima de la tarjeta**, y según el código de
  AOSP no es ocultable con `setHideOverlayWindows` (que solo afecta overlays "de sistema" de apps).
- **Formatos distintos según teléfono/idioma/versión**:
  - Pixel 7a: `15.227 ARS`, `662 ARS/km est.`, `★ 5,00 (9)`, `Exclusiva`, sin línea de totales.
  - Teléfono B: `ARS3,949`, `8 min • 1.9 km • ARS2,078/km est.`, `★ 5.00 (26)`, `Exclusivo`.
  - Ambos: línea de recogida `2 min (0.3 km)` + dirección, línea de viaje `34 min (22.7 km)` +
    dirección. Separador decimal de km es punto en ambos.
- **Elementos variables observados**: `<marca>X` / `<marca> Priority`; `Exclusivo/a` o botón `Me interesa`
  (oferta compartida); chip `Verificado`; chip `+2.115,00 ARS incluido` (dinámica/bono, a veces con
  texto "para inicio de…"); chip `Viaje largo (40+ min)`; destino con barrio de CABA
  (`CABA - Nuñez`), partido del conurbano (`Ciudad Madero, La Matanza`) o formatos raros
  (`BA_CABA_Colegiales`). La recogida a veces es solo una calle sin altura (`Amenábar`).
- **La app de viajes re-ofrece el mismo viaje** si nadie lo toma, a veces con precio mayor (14.980 → 15.227 en
  4 min).
- **Android**: `takeScreenshot` requiere API 30 → minSdk 30. Instalando por `adb` se evita el
  bloqueo de "ajustes restringidos". Con **Protección avanzada** de Android 17 activada, los
  servicios de accesibilidad que no son herramientas de accesibilidad se desactivan: no usarla.
- **Riesgo con la app de viajes**: sus términos prohíben apps no autorizadas; en otros países hubo avisos
  de desactivación y bloqueos técnicos a herramientas de terceros. No hay casos confirmados en
  Argentina. El usuario lo conoce y lo asume. No se agregan técnicas de ocultamiento.

## 4. Enfoques considerados

1. **Accesibilidad + captura + OCR en el teléfono (ML Kit)** — **elegido**. Rápido (~0,3 s), gratis,
   offline, nada sale del teléfono, un solo permiso ya probado, overlay no ocultable por la app de viajes.
   Contra: si la app cambia el diseño de la tarjeta hay que ajustar el parser (mitigado guardando
   ejemplos y detectando fallos de lectura).
2. **Igual pero leyendo con un modelo de IA en la nube.** Robusto a cambios de formato, pero 2–4 s de
   latencia sobre ofertas de ~15 s, requiere datos, costo por oferta y la captura sale del
   teléfono. **Pospuesto**: el usuario quiere evaluarlo más adelante si aparece un modelo barato y
   rápido. El diseño deja el lector detrás de una interfaz para poder agregarlo como respaldo.
3. **Grabación de pantalla (MediaProjection).** Descartado: pide confirmación en cada sesión, ícono de
   grabación permanente, el overlay sería ocultable por la app de viajes, y aun así hace falta accesibilidad.

Tecnología: Kotlin nativo, proyecto de Android Studio. Flutter/React Native descartados: todo lo
central es exclusivo de Android.

## 5. Lo decidido

### 5.1 Ciclo de detección

Estados del servicio: **Pausado** → **Mirando ofertas** → (**En viaje**, pausa automática) → ...

- **Interruptor** en el propio semáforo (y en la app): Pausado / Mirando. En Pausado no captura ni
  analiza nada; el globito queda mínimo y gris.
- **Detección de oferta** (en Mirando): se analiza solo si se cumplen todas:
  1. Hay una ventana de `<paquete>` (de `local.properties`) visible en primer plano.
  2. Su contenido pasa a "oculto": árbol sin textos (patrón observado: solo mapa + `online_view`
     vacío).
  3. El OCR de la captura encuentra un precio y `Aceptar` o `Me interesa`.
  Si falla (3), se descarta en silencio (no es oferta).
- Mientras la tarjeta sigue en pantalla, re-leer cada ~1 s (la app puede no emitir eventos) para
  detectar cuándo desaparece; cerrar la oferta tras 2 lecturas seguidas sin tarjeta.
- **Pausa automática "En viaje"**: como las pantallas fuera de oferta son legibles, se detecta por
  texto que el conductor está yendo a buscar o llevando a un pasajero, y se deja de analizar hasta
  que vuelve a la pantalla de espera. Si en ese estado igual aparece una tarjeta (viaje encadenado),
  se analiza.
- **Resultado de cada oferta** para el historial: `aceptada` si tras cerrarse la tarjeta la app pasa
  a estado de viaje; si no, `dejada pasar`. (No se distingue "rechazada con X" de "expiró".)

### 5.2 Lectura (OCR + parser)

- ML Kit Text Recognition (latín, modelo incluido en la app, sin descarga).
- Captura de la pantalla completa (o de la ventana de la app de viajes con `takeScreenshotOfWindow` en API 34+)
  y recorte de la zona de la tarjeta antes del OCR.
- Parser tolerante a **ambos formatos** de §3 (prefijo/sufijo `ARS`, `.`/`,` como separadores de
  miles/decimales en precios y puntajes).
- Campos: producto (<marca>X, Priority, …), exclusiva vs. "Me interesa", precio, $/km de la tarjeta, monto de
  dinámica/bono incluido, puntaje y cantidad de viajes, verificado, chip de viaje largo,
  recogida (min, km, dirección, barrio/partido), viaje (min, km, dirección, barrio/partido).
- Derivados: km totales = recogida + viaje; min totales; **$/km** (preferir el de la tarjeta, que ya
  incluye la recogida); **$/hora** = precio ÷ min totales × 60; % de dinámica sobre el precio.
- Si un campo excluyente no se puede leer con confianza → amarillo "lectura dudosa" (nunca verde).
- **Re-oferta**: identificar el mismo viaje (mismas direcciones de recogida y destino en una
  ventana de tiempo) y mostrar "volvió, +$247".

### 5.3 Reglas del semáforo (modelo "reglas con veto")

Cada criterio da 🟢/🟡/🔴. Gana el peor: rojo > amarillo > verde. Amarillo = pasa, pero dentro de
un margen (~10 %) del mínimo, o dato dudoso. El semáforo muestra el color y el motivo del peor
criterio; al tocarlo, el detalle de todos.

| Criterio | Regla |
|---|---|
| $/km | rojo si < mínimo de la franja horaria |
| $/hora | rojo si < mínimo de la franja horaria |
| Tramo hasta el pasajero | rojo si > máximo (por defecto 3 km u 8 min) |
| Pasajero | ver §5.4 |
| Zona de origen y de destino | rojo si alguna cae en zona "evitar" (vigente en ese horario); ver §5.5 |
| Viaje largo | amarillo si km de viaje > máximo configurable |
| Monto mínimo por viaje | opcional, sin valor por defecto; rojo si < mínimo |
| Franjas horarias | día / noche / madrugada, cada una con sus mínimos de $/km y $/h |

Se muestran sin cambiar el color: % de dinámica, Exclusiva / Me interesa, Priority, Verificado,
destino en zona preferida (⭐), re-oferta.

Valores por defecto de mínimos ($/km, $/h por franja): **a definir por el usuario en la
configuración inicial**; la app arranca pidiéndolos.

### 5.4 Reglas de pasajero (decididas)

- Menos de **20 viajes** → 🔴, esté o no verificado.
- 20 viajes o más y puntaje **< 4,8** → 🔴, esté o no verificado.
- 20 viajes o más y puntaje ≥ 4,8 → 🟢.
- "Verificado" hoy no cambia el color; se muestra. Queda previsto para relajar el mínimo de viajes
  más adelante (p. ej. "verificado con 10 viajes alcanza").
- Umbrales (20 viajes, 4,8) configurables.

### 5.5 Zonas

- Tres tipos, combinables:
  1. **Barrio de CABA o partido/localidad del conurbano**, por nombre, comparado con el texto de la
     tarjeta (normalizado: sin tildes, mayúsculas, variantes como `Nuñez/Núñez`,
     `BA_CABA_Colegiales`).
  2. **Radio**: punto (lat/lng) + metros.
  3. **Polígono**: conjunto de puntos que encierra manzanas.
- Cada zona tiene categoría **preferida / neutral / evitar** y, opcionalmente, horario de vigencia.
- Si se superponen, gana la más restrictiva.
- Debe poder expresarse "solo trabajo en zona norte": p. ej. regla "origen fuera de mis zonas
  preferidas → rojo".
- **Carga**: barrios/partidos se eligen de una lista dentro de la app; radios y polígonos se
  importan como **KML** (export de Google My Maps) o **GeoJSON**. En My Maps, un "radio" se
  representa como un punto con el radio en la descripción o nombre (formato a definir por el
  constructor y documentar al usuario).
- **Ubicar direcciones** para radios/polígonos:
  - Destino (suele tener altura): geocodificar la dirección + barrio/partido.
  - Recogida (a veces solo calle): punto de esa calle, dentro de ese barrio, más cercano a la
    posición GPS actual del conductor (el pasajero está a < ~3 km).
  - Si no se puede ubicar con precisión: se aplica la regla por barrio/partido y el semáforo lo
    marca con "~". *(Decisión del diseñador)* Si dentro de ese barrio/partido hay algún radio o
    polígono que podría aplicar, el resultado queda **como máximo amarillo "~"**, nunca verde
    (coherente con el anti-objetivo de §2).
  - *(Decisión del diseñador)* **Tiempo**: el semáforo se muestra enseguida con lo que ya se sabe
    (barrio/partido y demás criterios) y se actualiza en el lugar cuando llega la geocodificación.
    El resultado provisional nunca es verde si la ubicación precisa podría cambiarlo; puede pasar
    de amarillo a verde o rojo. Geocodificaciones se cachean por dirección.

### 5.6 Historial y sugerencias ("aprendizaje" tipo B)

- Por cada oferta se guarda en una base local: campos leídos, derivados, veredicto y motivo, y
  resultado (aceptada / dejada pasar), con hora y ubicación aproximada.
- **No se guardan imágenes** en producción: la captura se procesa en memoria y se descarta.
  Excepción: modo diagnóstico opcional que guarda capturas con lectura dudosa (tope de espacio y
  purga automática) para mejorar el parser.
- **Purga automática** del historial (por defecto, más de 90 días).
- **Sugerencias**: la app detecta patrones (p. ej. "aceptaste 12 viajes amarillos por $/h de noche →
  ¿bajar el mínimo nocturno?"; "dejaste pasar el 80 % de los verdes hacia X → ¿marcar X como
  evitar?") y los propone; el usuario confirma o descarta. **Nunca cambia nada sola.**
- Vista de historial con estadísticas simples (por zona, franja, producto).

### 5.7 Semáforo (overlay)

- Globito pequeño, en un costado que no tape la tarjeta de la app de viajes (la tarjeta ocupa la mitad
  inferior), arrastrable y con posición recordada.
- Estados: Pausado (gris, mínimo) · Mirando (discreto) · Oferta (color + motivo corto) ·
  Lectura dudosa (amarillo "?").
- Tocar: expandir detalle por criterio. Mantener presionado: pausar/reanudar.

Boceto:

```
 ┌──────────────────────┐
 │ 🟡 $/h bajo          │   ← color + motivo principal
 │ 1.097/km · 45.200/h  │
 │ ★4,94 (369) · ⭐dest │
 └──────────────────────┘
```

### 5.8 App (configuración)

Pantallas: Inicio (estado del servicio, interruptor, accesos a permisos) · Reglas (mínimos por
franja, tramo hasta pasajero, viaje largo, monto mínimo) · Pasajero · Zonas (lista, importar
KML/GeoJSON, elegir barrios/partidos) · Historial · Sugerencias.
Primer uso: guía para activar el servicio de accesibilidad y cargar los mínimos.

### 5.9 Dirección visual (del usuario)

Las referencias valen por **estilo y composición**; los colores son libres (dicho por el usuario).
Referencias en `docs/referencias-visuales/`:
- `ref-1-teal-lima-claro.jpg`: tarjetas tipo "bento" muy redondeadas, verde petróleo oscuro + lima
  claro sobre gris claro, números grandes, tipografía sans geométrica, mucho aire.
- `ref-2-oscuro-lima-lavanda.jpg`: misma idea en modo oscuro: negro, lima, lavanda y durazno,
  pastillas (chips) de categoría, cifras protagonistas.

Rasgos a respetar: tarjetas con radios grandes, cifras grandes como protagonistas, chips en
mayúsculas para etiquetas, paleta reducida, sin sombras pesadas.

*(Decisión del diseñador, a confirmar)* Los colores del veredicto (verde/amarillo/rojo) son
**semánticos** y no se mezclan con la paleta de marca: el lima de marca no puede confundirse con el
verde de "tomar". El semáforo usa fondo oscuro para leerse sobre el mapa claro de la app de viajes y de noche.

### 5.10 Orden de trabajo (decidido con el usuario)

1. **Recolección de datos** con la sonda (`spike-lector/`), por USB, durante al menos un viaje
   completo: pantallas de espera, oferta, "yendo a buscar", "en viaje", fin de viaje; idealmente una
   oferta "Me interesa" y una encadenada. Alimenta la detección de "En viaje" y del resultado
   (aceptada / dejada pasar). Lo que no se llegue a verificar sale apagado hasta verificarlo.
2. App v1 con los tres tipos de zona. El usuario provee **2–3 zonas de ejemplo** reales para
   arrancar y probar (radio/polígono incluidos).

## 6. Pendientes del usuario (no bloquean el inicio)

- Valores de mínimos ($/km, $/h) por franja y límites de franjas horarias.
- Qué casos de "$/km bajo pero $/h alto" o "destino fuera de zona" pasan a rojo (se definirá con
  datos del historial).
- Monto mínimo por viaje (opcional).
- Revisar el mínimo de 20 viajes y el uso de "Verificado".
- Evaluar lectura con IA en la nube como respaldo (§4, opción 2).

## 7. Lo que queda al constructor

- Arquitectura interna, librerías (Compose, Room, etc.), estructura de módulos.
- Algoritmo exacto de recorte de la tarjeta y de detección de "contenido oculto".
- Fuente de geocodificación (p. ej. `android.location.Geocoder`) y de listas/polígonos de barrios y
  partidos (p. ej. datos abiertos de CABA y provincia), y su caché offline.
- Detección precisa del estado "En viaje" a partir del texto de la app de viajes.
- Formato de radios en KML.
- Estrategia de pruebas: el parser se prueba con texto OCR de las capturas en `fixtures/`; el OCR
  real, con pruebas instrumentadas sobre esas imágenes.
- Detalles visuales del semáforo dentro de lo descripto en §5.7.
