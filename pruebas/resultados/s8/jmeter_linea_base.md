Rendimiento QA #2 (run 48220547355) · linea-base · 121617b (CP-30 sin optimizar) · 2026-12-09 03:24-03:35Z
API · salud de ms-asignacion 571 0.00 313 453 473 487 0.97
API · salud de ms-empleados 541 0.00 307 361 469 505 0.92
API · salud de ms-organizacion 571 0.00 317 359 477 494 0.97
API · salud de ms-reportes 550 0.00 98 206 214 229 0.95
API · salud de ms-turnos 585 0.00 328 394 485 518 1.01
CP-01 · API sin token responde 401 2802 0.00 73 74 75 210 4.76
SPA · index.html 2839 0.00 511 491 495 1079 4.75
SPA · script principal 2829 6.82 1207 1429 1439 1493 4.75
Total 11288 1.71 517 1385 1420 1446 18.87
Errores: 193 x SPA script principal · NoHttpResponseException (turnojusto.xkcx.cl:443 failed to respond)

CloudWatch linea-base 03:23:57Z-03:34:31Z
ms-organizacion CPU 1.3/4.2 Mem 33.8/33.9
ms-empleados CPU 2.2/22.1 Mem 35.1/35.3
ms-turnos CPU 1.6/2.4 Mem 41.9/41.9
ms-asignacion CPU 1.5/2.9 Mem 34.5/34.6
ms-reportes CPU 1.8/12.0 Mem 20.2/20.3
ALB p50 240 p95max 315 ; APIGW Latency p50 29 p95max 324 ; Integration p50 248 p95max 331
APIGW requests 5340, 4xx 2661 (401 esperados), 5xx 0
