#!/usr/bin/env python3
"""Pasa las lecturas de un log de vigilar-ofertas.sh al corpus de tests.

Uso: tools/log-a-corpus.py <log.txt> <precio> [<precio> ...]
Escribe core/src/test/resources/ocr-corpus/<precio>-<hora>.txt por cada lectura cuyo texto
contiene ese precio. Después hay que agregar el valor verdadero de cada oferta (mirando la
captura) a la tabla de LiveCorpusTest.
"""
import pathlib
import re
import sys

log, prices = sys.argv[1], sys.argv[2:]
out = pathlib.Path(__file__).resolve().parent.parent / "core/src/test/resources/ocr-corpus"
blocks, cur = [], None
for line in open(log, encoding="utf-8"):
    m = re.match(r"\S+ (\S+) I/Semaforo\(\s*\d+\): (.*)", line.rstrip("\n"))
    if not m:
        continue
    time, msg = m.groups()
    if msg == "OCR":
        cur = [time]
        blocks.append(cur)
    elif cur is not None:
        cur.append(msg)
n = 0
for b in blocks:
    lines = [x for x in b[1:] if re.match(r"\d+ \d+ ", x)]
    text = "\n".join(lines)
    if "ya no está disponible" in text:
        continue
    for p in prices:
        pattern = (p[:-3] + r"[.,]?" + p[-3:]).replace("1", "[1lI]")
        if re.search(pattern, text):
            name = f"{p}-{b[0].replace(':', '').replace('.', '')}.txt"
            (out / name).write_text(text + "\n", encoding="utf-8")
            n += 1
            break
print(f"{n} lecturas guardadas en {out}")
