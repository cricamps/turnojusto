"""Lee de CloudWatch el consumo de los microservicios y la latencia durante la prueba (CP-12).

Usa la AWS CLI del runner. Variables: INICIO y FIN (ISO 8601, UTC). Escribe el resumen en Markdown por la
salida estándar y el detalle en metricas.json.
"""
import json
import os
import subprocess
import sys

SERVICIOS = ["ms-organizacion", "ms-empleados", "ms-turnos", "ms-asignacion", "ms-reportes"]


def aws(*args):
    r = subprocess.run(["aws", *args, "--output", "json"], capture_output=True, text=True, check=True)
    return json.loads(r.stdout) if r.stdout.strip() else {}


def main(etiqueta: str) -> None:
    inicio, fin = os.environ["INICIO"], os.environ["FIN"]
    cluster = aws("ecs", "list-clusters")["clusterArns"]
    cluster = next(c for c in cluster if "turnojusto" in c).split("/")[-1]
    alb = next(b for b in aws("elbv2", "describe-load-balancers")["LoadBalancers"] if "interno" in b["LoadBalancerName"])
    alb_dim = alb["LoadBalancerArn"].split(":loadbalancer/")[-1]
    api = next(a for a in aws("apigatewayv2", "get-apis")["Items"] if a["Name"].startswith("turnojusto"))

    consultas = []
    for i, s in enumerate(SERVICIOS):
        for metrica, stat in (("CPUUtilization", "Average"), ("CPUUtilization", "Maximum"),
                              ("MemoryUtilization", "Average"), ("MemoryUtilization", "Maximum")):
            consultas.append({"Id": f"s{i}_{metrica[:3].lower()}_{stat[:3].lower()}", "Label": f"{s}|{metrica}|{stat}",
                              "MetricStat": {"Metric": {"Namespace": "AWS/ECS", "MetricName": metrica, "Dimensions": [
                                  {"Name": "ClusterName", "Value": cluster}, {"Name": "ServiceName", "Value": s}]},
                                  "Period": 60, "Stat": stat}})
    for stat in ("p50", "p95"):
        consultas.append({"Id": f"alb_{stat}", "Label": f"ALB interno|TargetResponseTime|{stat}",
                          "MetricStat": {"Metric": {"Namespace": "AWS/ApplicationELB", "MetricName": "TargetResponseTime",
                                                    "Dimensions": [{"Name": "LoadBalancer", "Value": alb_dim}]},
                                         "Period": 60, "Stat": stat}})
        for m in ("Latency", "IntegrationLatency"):
            consultas.append({"Id": f"api_{m[:3].lower()}_{stat}", "Label": f"API Gateway|{m}|{stat}",
                              "MetricStat": {"Metric": {"Namespace": "AWS/ApiGateway", "MetricName": m,
                                                        "Dimensions": [{"Name": "ApiId", "Value": api["ApiId"]}]},
                                             "Period": 60, "Stat": stat}})
    consultas.append({"Id": "api_count", "Label": "API Gateway|Count|Sum", "MetricStat": {"Metric": {
        "Namespace": "AWS/ApiGateway", "MetricName": "Count", "Dimensions": [{"Name": "ApiId", "Value": api["ApiId"]}]},
        "Period": 60, "Stat": "Sum"}})
    for m in ("4xx", "5xx"):
        consultas.append({"Id": f"api_{m}", "Label": f"API Gateway|{m}|Sum", "MetricStat": {"Metric": {
            "Namespace": "AWS/ApiGateway", "MetricName": m, "Dimensions": [{"Name": "ApiId", "Value": api["ApiId"]}]},
            "Period": 60, "Stat": "Sum"}})

    with open("/tmp/consultas.json", "w") as f:
        json.dump(consultas, f)
    r = aws("cloudwatch", "get-metric-data", "--start-time", inicio, "--end-time", fin,
            "--metric-data-queries", "file:///tmp/consultas.json")
    series = {m["Label"]: m["Values"] for m in r["MetricDataResults"]}
    json.dump({"inicio": inicio, "fin": fin, "cluster": cluster, "series": series}, open("metricas.json", "w"), indent=2)

    def resumen(etq, modo):
        v = series.get(etq) or []
        if not v:
            return "—"
        return f"{(max(v) if modo == 'max' else sum(v) / len(v)):.1f}"

    print(f"## CloudWatch · {etiqueta} ({inicio} a {fin})\n")
    print("| Microservicio | CPU promedio % | CPU máx. % | Memoria promedio % | Memoria máx. % |")
    print("|---|---:|---:|---:|---:|")
    for s in SERVICIOS:
        print(f"| {s} | {resumen(f'{s}|CPUUtilization|Average', 'avg')} | {resumen(f'{s}|CPUUtilization|Maximum', 'max')} | "
              f"{resumen(f'{s}|MemoryUtilization|Average', 'avg')} | {resumen(f'{s}|MemoryUtilization|Maximum', 'max')} |")
    print("\n| Latencia | p50 (ms, promedio por minuto) | p95 (ms, peor minuto) |")
    print("|---|---:|---:|")
    alb50 = series.get("ALB interno|TargetResponseTime|p50") or []
    alb95 = series.get("ALB interno|TargetResponseTime|p95") or []
    print(f"| ALB interno → microservicio | {(sum(alb50) / len(alb50) * 1000) if alb50 else 0:.0f} | {(max(alb95) * 1000) if alb95 else 0:.0f} |")
    for m in ("Latency", "IntegrationLatency"):
        a = series.get(f"API Gateway|{m}|p50") or []
        b = series.get(f"API Gateway|{m}|p95") or []
        print(f"| API Gateway · {m} | {(sum(a) / len(a)) if a else 0:.0f} | {max(b) if b else 0:.0f} |")
    total = sum(series.get("API Gateway|Count|Sum") or [])
    e4 = sum(series.get("API Gateway|4xx|Sum") or [])
    e5 = sum(series.get("API Gateway|5xx|Sum") or [])
    print(f"\nSolicitudes al API Gateway: {total:.0f} · 4xx: {e4:.0f} (incluye los 401 esperados de CP-01) · 5xx: {e5:.0f}")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "medicion")
