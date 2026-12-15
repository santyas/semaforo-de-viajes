#!/bin/bash
# Sigue al semáforo en un teléfono conectado por USB (versión debug).
# Guarda el registro en <carpeta>/log.txt, imprime un resumen por oferta y saca una captura
# por el cable con cada oferta nueva (la captura queda en la Mac, nunca en el teléfono).
# Uso: tools/vigilar-ofertas.sh <carpeta>
set -u
D="${1:?uso: $0 <carpeta>}"
mkdir -p "$D"
n=0
last=""
adb logcat -c
adb logcat -v time Semaforo:I AndroidRuntime:E '*:S' 2>&1 | while IFS= read -r line; do
  echo "$line" >> "$D/log.txt"
  case "$line" in
    *" OFERTA "*|*"OFERTA "*)
      cur="${line#*: }"; [ "$cur" = "$last" ] && continue; last="$cur"
      n=$((n+1)); f="$D/oferta-$(date +%H%M%S).png"
      adb exec-out screencap -p > "$f" 2>/dev/null
      echo "#$n $cur [captura $(basename "$f")]" ;;
    *NO_OFERTA*)
      cur="${line#*: }"; [ "$cur" = "$last" ] && continue; last="$cur"; echo "$cur" ;;
    *"PANTALLA "*)
      st="${line#*PANTALLA }"; st="${st%% *}"; [ "$st" = "${laststate:-}" ] && continue; laststate="$st"
      echo "$(echo "$line" | cut -c7-18) pantalla: $st" ;;
    *"lectura fallida"*|*FATAL*|*"E/AndroidRuntime"*)
      echo "${line#*: }" ;;
  esac
done
echo "LOGCAT TERMINÓ (¿se desconectó el teléfono?)"
