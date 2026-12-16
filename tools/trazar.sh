#!/bin/bash
# Graba una traza de Perfetto del semáforo en el teléfono conectado y resume cuánto tarda cada tramo.
# Conviene instalar antes el build "perf" (./gradlew :app:installPerf): el debug es más lento y loguea el OCR.
# Uso: tools/trazar.sh [segundos] [carpeta]   (por defecto 120 s y la carpeta actual)
# Requiere trace_processor para el resumen (https://perfetto.dev/docs/analysis/trace-processor);
# sin él, la traza queda igual para abrir en ui.perfetto.dev.
set -eu
SEG="${1:-120}"
D="${2:-.}"
CFG="$(dirname "$0")/perfetto-semaforo.pbtx"
REMOTO=/data/misc/perfetto-traces/semaforo.perfetto-trace
mkdir -p "$D"
LOCAL="$D/semaforo-$(date +%Y%m%d-%H%M%S).perfetto-trace"

echo "Grabando ${SEG} s: abrí la app de viajes y esperá ofertas…"
sed "s/^duration_ms: .*/duration_ms: $((SEG * 1000))/" "$CFG" |
  adb shell perfetto --txt -c - -o "$REMOTO" >/dev/null
adb pull "$REMOTO" "$LOCAL" >/dev/null
adb shell rm -f "$REMOTO"
echo "Traza: $LOCAL"

if ! command -v trace_processor >/dev/null; then
  echo "Abrila en https://ui.perfetto.dev (sin trace_processor no hay resumen)."
  exit 0
fi
trace_processor "$LOCAL" -q /dev/stdin <<'SQL'
SELECT name AS tramo,
       COUNT(*) AS veces,
       ROUND(MIN(dur) / 1e6, 1) AS min_ms,
       ROUND(AVG(dur) / 1e6, 1) AS prom_ms,
       ROUND(MAX(dur) / 1e6, 1) AS max_ms
FROM slice
WHERE name LIKE 'Semaforo:%'
GROUP BY name
ORDER BY prom_ms DESC;
SQL
