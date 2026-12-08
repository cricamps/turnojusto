"""Resume el statistics.json de JMeter contra los criterios de CP-12 (p95 < 800 ms y errores < 1 %)."""
import json
import sys

P95_MAX_MS = 800
ERRORES_MAX = 1.0


def main(ruta: str, etiqueta: str) -> None:
    datos = json.load(open(ruta, encoding="utf-8"))
    total = datos.pop("Total")
    print(f"## Rendimiento QA · {etiqueta}\n")
    print("| Solicitud | Muestras | Error % | Media (ms) | p90 (ms) | p95 (ms) | p99 (ms) | Rendimiento (req/s) |")
    print("|---|---:|---:|---:|---:|---:|---:|---:|")
    for nombre, s in sorted(datos.items()) + [("**Total**", total)]:
        print(f"| {nombre} | {s['sampleCount']} | {s['errorPct']:.2f} | {s['meanResTime']:.0f} | {s['pct1ResTime']:.0f} | "
              f"{s['pct2ResTime']:.0f} | {s['pct3ResTime']:.0f} | {s['throughput']:.2f} |")
    ok_p95 = total["pct2ResTime"] < P95_MAX_MS
    ok_err = total["errorPct"] < ERRORES_MAX
    print()
    print(f"- p95 total: **{total['pct2ResTime']:.0f} ms** (criterio < {P95_MAX_MS} ms): {'cumple' if ok_p95 else 'NO cumple'}")
    print(f"- Errores: **{total['errorPct']:.2f} %** (criterio < {ERRORES_MAX} %): {'cumple' if ok_err else 'NO cumple'}")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else "medicion")
