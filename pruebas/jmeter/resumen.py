"""Resume el statistics.json de JMeter contra los criterios de CP-12 (p95 < 800 ms y errores < 1 %)."""
import csv
import glob
import json
import os
import sys
from collections import Counter

P95_MAX_MS = 800
ERRORES_MAX = 1.0


def main(ruta: str, etiqueta: str) -> None:
    datos = json.load(open(ruta, encoding="utf-8"))
    total = datos.pop("Total")
    print(f"## Rendimiento QA · {etiqueta}\n")
    print("| Solicitud | Muestras | Error % | Media (ms) | p90 (ms) | p95 (ms) | p99 (ms) | Rendimiento (req/s) |")
    print("|---|---:|---:|---:|---:|---:|---:|---:|")
    for nombre, s in sorted(datos.items()) + [("**Total**", total)]:
        n = lambda v, d=0: f"{float(v):.{d}f}" if str(v).replace('.', '', 1).isdigit() else str(v)
        print(f"| {nombre} | {s['sampleCount']} | {n(s['errorPct'], 2)} | {n(s['meanResTime'])} | {n(s['pct1ResTime'])} | "
              f"{n(s['pct2ResTime'])} | {n(s['pct3ResTime'])} | {n(s['throughput'], 2)} |")
    ok_p95 = total["pct2ResTime"] < P95_MAX_MS
    ok_err = total["errorPct"] < ERRORES_MAX
    print()
    print(f"- p95 total: **{total['pct2ResTime']:.0f} ms** (criterio < {P95_MAX_MS} ms): {'cumple' if ok_p95 else 'NO cumple'}")
    print(f"- Errores: **{total['errorPct']:.2f} %** (criterio < {ERRORES_MAX} %): {'cumple' if ok_err else 'NO cumple'}")
    errores = errores_por_tipo(os.path.join(os.path.dirname(ruta), "..", "..", "results"))
    if errores:
        print("\n| Errores por solicitud y causa | Cantidad |\n|---|---:|")
        for (etq, codigo, mensaje), n in errores.most_common(10):
            print(f"| {etq} · {codigo} · {mensaje[:90]} | {n} |")


def errores_por_tipo(carpeta: str) -> Counter:
    """Cuenta las muestras fallidas del CSV de resultados por solicitud, código y mensaje."""
    conteo = Counter()
    for archivo in glob.glob(os.path.join(carpeta, "*.csv")):
        with open(archivo, encoding="utf-8", newline="") as f:
            for fila in csv.DictReader(f):
                if fila.get("success") == "false":
                    conteo[(fila.get("label", ""), fila.get("responseCode", ""), fila.get("responseMessage", ""))] += 1
    return conteo


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else "medicion")
