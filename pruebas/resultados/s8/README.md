# Resultados de las pruebas de rendimiento · semana 8

Datos crudos de las mediciones resumidas en [`docs/RENDIMIENTO_S8.md`](../../../docs/RENDIMIENTO_S8.md).

| Archivo | Medición | Versión |
|---|---|---|
| `jmeter_linea_base.md` | *Rendimiento QA* #2: JMeter 50 hilos, 10 min, y CloudWatch | 121617b (antes de optimizar) |
| `jmeter_optimizado.md` | *Rendimiento QA* #3: JMeter 50 hilos, 10 min, y CloudWatch | a889fa7 (O-1 a O-6) |
| `auth_linea_base.json` | Carga con sesión, 50 usuarios, 10 min (mezcla 70/20/10) | 5572c76 |
| `auth_o7_o8.json` | Carga con sesión, 50 usuarios, 10 min | 47477bf (O-7 y O-8) |
| `auth_o9.json` | Carga con sesión, 50 usuarios, 10 min | 239b897 (O-9) |
| `generacion_o8.json` | Generación del mes en QA (equipo 2001, febrero 2027) antes y después de O-8 | a889fa7 → 47477bf |
| `frontend_linea_base.json`, `frontend_optimizado.json` | JavaScript inicial de la SPA (Resource Timing) | v0.4.3 → v0.5.0 |
