Rendimiento QA #3 (run 48223366698) · optimizado · a889fa7 · 2026-12-09 03:46-03:57Z
API · salud de ms-asignacion 621 0.00 230 341 352 362 1.05
API · salud de ms-empleados 635 0.00 238 351 360 376 1.08
API · salud de ms-organizacion 606 0.00 236 347 357 367 1.04
API · salud de ms-reportes 606 0.00 95 206 216 226 1.03
API · salud de ms-turnos 604 0.00 232 343 355 367 1.03
CP-01 · API sin token responde 401 3062 0.00 72 72 73 207 5.20
SPA · index.html 3100 0.00 481 490 493 540 5.19
SPA · script principal 3089 8.19 460 638 642 651 5.20
Total 12323 2.05 306 619 634 644 20.62
Errores: 253 x SPA script principal · NoHttpResponseException

CloudWatch optimizado 03:46:17Z-03:56:53Z
ms-organizacion CPU 2.5/11.3 Mem 36.0/36.6
ms-empleados CPU 2.9/7.4 Mem 33.7/34.3
ms-turnos CPU 3.2/7.8 Mem 39.7/40.3
ms-asignacion CPU 3.5/11.9 Mem 31.2/31.8
ms-reportes CPU 1.9/4.7 Mem 19.4/19.8
ALB p50 141 p95max 539 ; APIGW Latency p50 18 p95max 552 ; Integration p50 141 p95max 551
APIGW requests 5587, 4xx 2782 (401), 5xx 0
