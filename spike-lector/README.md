# Sonda de ofertas (prueba descartable)

Responde una sola pregunta antes de diseñar la app real: **¿se puede leer la tarjeta de oferta
de la app de viajes con accesibilidad, o hay que hacer OCR sobre capturas de pantalla?**

Por cada oferta guarda:
- `offer-*.json`: árbol de accesibilidad de todas las ventanas (texto, ids, posiciones, cantidad de nodos).
- `offer-*.jpg`: captura de pantalla tomada por el servicio de accesibilidad.
- `events.log`: eventos de accesibilidad emitidos por la app de viajes.

Sufijo del archivo: `texto` = detectó texto de oferta · `estructura` = cambió la ventana de la app de viajes
(aunque no haya texto legible) · `manual` = tocaste el globito.

No toca, no acepta, no envía nada. Todo queda en el teléfono hasta que tocás "Compartir".

## Instalar
- Por USB (recomendado, evita "ajustes restringidos"): `adb install -r ../sonda-ofertas.apk`
- O mandarte el APK al teléfono e instalarlo; después: Ajustes → Apps → Sonda ofertas → ⋮ →
  "Permitir ajustes restringidos".

Luego: Accesibilidad → "Sonda ofertas (prueba)" → activar.

## Compilar
`JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew assembleDebug`
(o abrir esta carpeta en Android Studio).
