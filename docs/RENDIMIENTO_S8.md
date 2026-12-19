# Pruebas de rendimiento y optimización · Sprint 4 (semana 8)

Mediciones del 09-12-2026 en QA (https://turnojusto.xkcx.cl y el API Gateway de AWS), antes y después de las
optimizaciones O-1 a O-9, con el mismo procedimiento en ambas mediciones. Caso del plan de pruebas: **CP-12**
(50 usuarios concurrentes, p95 < 800 ms, errores < 1 %, generación del mes de 50 personas en menos de 10 s).

## 1. Herramientas y procedimiento

| Medición | Herramienta | Qué mide |
|---|---|---|
| Carga anónima | JMeter 5.6 (`pruebas/jmeter`, workflow *Rendimiento QA*, desde un runner de GitHub en EE. UU.) | 50 usuarios durante 10 min (rampa de 60 s, 1 a 3 s de lectura entre solicitudes): `index.html` y el script inicial de la SPA, la salud de los 5 microservicios a través del API Gateway, el ALB y la VPC, y el rechazo sin token (CP-01) |
| Carga autenticada | `pruebas/carga/carga_autenticada.js` (Web Worker en Chrome, desde Chile, con la sesión del Administrador) | 50 usuarios durante 10 min con la mezcla del plan: 70 % Mis turnos, 20 % calendario del equipo, 10 % propuesta del mes |
| Consumo de recursos y latencia interna | CloudWatch (segundo trabajo del workflow) | CPU y memoria de cada servicio ECS, latencia del API Gateway y del ALB, solicitudes y errores 4xx/5xx |
| Algoritmo de generación | `RendimientoAsignadorTest` (JUnit, CI) | Mes de un equipo de 50 personas con 14 turnos semanales y restricciones al azar |
| Carga de la SPA | Navegador (Resource Timing) | Bytes y tiempo del JavaScript inicial |

**Validez de las mediciones.** Dos primeras ejecuciones se descartaron por fallas de las herramientas, no del sistema:
(1) Chrome pone en fila los GET idénticos a la misma URL (bloqueo de caché), lo que daba 12,9 s de mediana en
Mis turnos aunque una solicitud aislada tarda 300 ms; el script ahora agrega un parámetro único y `cache: no-store`;
(2) JMeter revalidaba las conexiones inactivas recién a los 4,9 s; ahora lo hace desde 0,5 s
(`httpclient4.validate_after_inactivity`). La línea base válida se repitió con ambas correcciones.

## 2. Resultados antes y después

### 2.1 Carga anónima (JMeter, 50 usuarios, 10 min)

| Solicitud | Línea base: media / p95 (ms) | Optimizado: media / p95 (ms) | Errores antes → después |
|---|---|---|---|
| SPA · `index.html` | 511 / 495 | 481 / 493 | 0 % → 0 % |
| SPA · script inicial | 1.207 / 1.439 | **460 / 642** | 6,82 % → 8,19 % (D-15) |
| Salud de los microservicios (promedio de 4) | 316 / 476 | **234 / 356** | 0 % → 0 % |
| CP-01 · API sin token → 401 | 73 / 75 | 72 / 73 | 0 % → 0 % |
| **Total** | **517 / 1.420** | **306 / 634** | 1,71 % → 2,05 % |
| Rendimiento | 18,9 solicitudes/s | 20,6 solicitudes/s | |

**Lectura.** El p95 total bajó **55 %** (1.420 → 634 ms) y ahora cumple el criterio de CP-12 (< 800 ms). Lo explica
sobre todo O-1: el script inicial pasó de un solo archivo de 1 MB a 26,5 KB más bibliotecas en archivos propios.
La salud de los microservicios bajó de 316 a 234 ms de media.

### 2.2 Carga autenticada (50 usuarios, 10 min, mezcla 70/20/10)

| Consulta | Línea base: media / p95 (ms) | Errores | Con O-7 y O-8: media / p95 (ms) | Errores | Con O-9: media / p95 (ms) | Errores |
|---|---|---|---|---|---|---|
| Mis turnos | 389 / 641 | 46,64 % | 467 / 509 | 0 % | 459 / 498 | 0 % |
| Calendario del equipo | 541 / 944 | 47,69 % | 470 / 516 | 0 % | 464 / 515 | 0 % |
| Propuesta del mes | 673 / 1.175 | 46,9 % | 874 / 1.002 | 0 % | 333 / 340 | 0 % |
| **Total** | 447 / 977 | 46,87 % | 508 / 855 | 0 % | 448 / 497 | 0 % |

| Indicador | Línea base (5572c76, 03:05–03:15 UTC) | Con O-7 y O-8 (47477bf, 21:45–21:55 UTC) | Con O-9 (239b897, 22:13–22:23 UTC) |
|---|---|---|---|
| Solicitudes en 10 min | 11.643 | 11.402 | 11.619 |
| Respuestas 200 | 6.186 | 11.402 | 11.619 |
| Respuestas 429 (límite del API Gateway) | 2.219 | 0 | 0 |
| Solicitudes cortadas por el navegador (código 0) | 3.238 | 0 | 0 |

**Lectura.** En la línea base, casi la mitad de las solicitudes falló: el API Gateway limitaba cada ruta a 25
solicitudes por segundo y respondía 429; el navegador además cortaba las que quedaban esperando (D-14). Con O-7 el
100 % respondió 200. El tiempo de las solicitudes exitosas de la línea base no es comparable directamente, porque la
mitad de la carga nunca llegó a los microservicios.


### 2.3 Consumo de recursos (CloudWatch, ventana de JMeter)

| Servicio | CPU media / máx. (%) | Memoria media / máx. (%) |
|---|---|---|
| ms-organizacion | 1,3 / 4,2 → 2,5 / 11,3 | 33,8 / 33,9 → 36,0 / 36,6 |
| ms-empleados | 2,2 / 22,1 → 2,9 / 7,4 | 35,1 / 35,3 → 33,7 / 34,3 |
| ms-turnos | 1,6 / 2,4 → 3,2 / 7,8 | 41,9 / 41,9 → 39,7 / 40,3 |
| ms-asignacion | 1,5 / 2,9 → 3,5 / 11,9 | 34,5 / 34,6 → 31,2 / 31,8 |
| ms-reportes | 1,8 / 12,0 → 1,9 / 4,7 | 20,2 / 20,3 → 19,4 / 19,8 |

(línea base 03:24–03:34 UTC → optimizado 03:46–03:56 UTC; cada tarea tiene 0,5 vCPU y 1 GB)

| Latencia interna | Línea base: p50 / p95 máx. (ms) | Optimizado: p50 / p95 máx. (ms) |
|---|---|---|
| ALB → microservicio (`TargetResponseTime`) | 240 / 315 | **141** / 539 |
| API Gateway → integración (`IntegrationLatency`) | 248 / 331 | **141** / 551 |
| Errores 5xx | 0 | 0 |

**Lectura.** La mediana interna bajó 41 % (240 → 141 ms) con O-3 (pool fijo, keepalive, 200 filas por viaje) y
O-4/O-5 (menos consultas a Oracle). La CPU media sigue bajo 4 % y la memoria bajo 42 % con 50 usuarios, por lo que
0,5 vCPU y 1 GB por servicio alcanzan para QA; el cuello de botella no es el cómputo sino los viajes entre AWS
(Virginia) y Oracle Cloud (Santiago). El p95 máximo por minuto subió (315 → 539 ms) porque el
período optimizado incluye minutos aislados más lentos; la mediana, que resume el período completo, bajó.

### 2.4 Generación del mes (CP-12, parte de generación)

- Algoritmo con 50 personas, 60 turnos y 244 cupos: **26 ms** (mejor de 5 ejecuciones; criterio < 10 s).
- Generación real en QA, equipo 2001 (5 personas, febrero de 2027, 22 filas guardadas), 3 a 6 corridas seguidas:

| Versión | De punta a punta (navegador) | Cálculo en el servidor | Guardado en Oracle (diferencia) |
|---|---|---|---|
| Antes de O-8 (a889fa7) | 9.400 / 8.591 / 8.558 ms | 2.388 / 2.117 / 2.091 ms | ~6,4 s |
| Con O-8 (47477bf) | 3.091 / 3.255 / 3.172 / 3.100 / 3.147 ms | 1.855 a 1.999 ms | ~1,2 s |

  La primera generación tras el despliegue tardó 14,2 s (arranque en frío del contenedor y del pool); se informa
  aparte. En la prueba automática, guardar 1 propuesta + 50 cuotas + 250 turnos pasó de **301 a 12 sentencias**
  (`PersistenciaPorLotesTest`). Con 50 personas el guardado crece en lotes de 50 filas por viaje, no en una por fila.

### 2.5 SPA (O-1)

| Indicador | Antes (v0.4.3) | Después (v0.5.0) |
|---|---|---|
| JavaScript que se descarga al abrir la aplicación | 1 archivo: 1.060.678 bytes (310.875 con gzip) | 7 archivos: 978.795 bytes (290.463 con gzip), descarga en paralelo en 136 ms |
| JavaScript que cambia con cada versión de TurnoJusto | 1.060.678 bytes (todo) | 26.564 bytes (`index`) más las pantallas modificadas; las bibliotecas siguen en la caché del navegador |
| Pantallas | Todas en el script inicial | 12 pantallas que se descargan al abrirlas (18 archivos tras recorrer 7 pantallas) |
| Violaciones de la política de contenido (D-12) | — | 0 en el recorrido de 7 pantallas |

## 3. Optimizaciones aplicadas

| ID | Cambio | Dónde | Efecto medido |
|---|---|---|---|
| O-1 | Código dividido por pantalla (React.lazy) y bibliotecas en archivos propios | `frontend/src/App.tsx`, `vite.config.ts` | Script inicial: media 1.207 → 460 ms y p95 1.439 → 642 ms bajo 50 usuarios; una versión nueva invalida 26,5 KB en vez de 1 MB |
| O-2 | Respuestas JSON con gzip desde 1 KB | `application.yml` de los 5 servicios | Las respuestas de QA pesan 2 a 3 KB, así que el efecto es menor; protege los listados y reportes de equipos grandes |
| O-3 | Pool de conexiones fijo y precalentado (21 de las 30 sesiones de Always Free), keepalive, 200 filas por viaje (antes 10) y sin revalidar conexiones usadas hace menos de 30 s | `application.yml`, `infra/aws/ecs.tf` | Menos viajes entre AWS (Virginia) y Oracle (Santiago) por consulta |
| O-4 | Caché por equipo de la configuración de turnos (5 min, se descarta al editar) | `CatalogoTurnos` (ms-turnos) | Mis turnos y el calendario hacen una consulta menos a Oracle |
| O-5 | Calendario publicado y sus asignaciones en una sola consulta | `CalendarioRepository` | El calendario pasa de 3 a 1 consulta (con O-4) |
| O-6 | JVM del contenedor: termina ante falta de memoria (`ExitOnOutOfMemoryError`) para que ECS la reemplace, en vez de seguir degradada (el heap ya usaba el 75 % de la tarea) | `infra/aws/ecs.tf` | Sin efecto en tiempos; evita contenedores degradados bajo carga (memoria máxima medida: 42 %) |
| O-7 | Límite del API Gateway: 100 solicitudes/s por ruta (antes 25), ráfaga 200 | `infra/aws/api.tf` | Carga con sesión: errores 46,9 % → 0 % (D-14) |
| O-8 | Identificadores desde secuencias de 50 e inserción por lotes de 50 filas | `db/asg/V3`, entidades de propuesta, `application.yml` de ms-asignacion | Generación en QA: 8,6–9,4 s → 3,1–3,3 s; 301 → 12 sentencias (D-16) |
| O-9 | Caché de la propuesta vigente por equipo y mes (5 min, se descarta en cada escritura) | `CacheVigentes` (ms-asignacion) | «Propuesta del mes» con 50 usuarios: p95 1.002 → 340 ms; p95 total 855 → 497 ms (D-17) |

## 4. Hallazgos

| ID | Hallazgo | Gravedad / impacto | Estado |
|---|---|---|---|
| D-14 | El API Gateway respondía 429 al 47 % de las solicitudes autenticadas con 50 usuarios | Alta / Alto | Cerrado con O-7: 11.402 solicitudes, todas 200 |
| D-16 | Generar la propuesta tardaba 8,6–9,4 s con 5 personas (guardado fila por fila entre nubes) | Alta / Medio | Cerrado con O-8: 3,1–3,3 s |
| D-17 | «Propuesta del mes» dejaba el p95 total en 855 ms con 50 usuarios | Media / Medio | Cerrado con O-9: p95 total 497 ms |
| D-15 | El hosting de la SPA (cPanel) cierra conexiones *keep-alive* reutilizadas: 6,8 % a 8,2 % de `NoHttpResponseException` en JMeter, aun con un archivo de 9,5 KB. Un navegador reintenta en ese caso (60 descargas simultáneas desde Chrome: 0 errores) | Baja / Bajo | Riesgo aceptado para la EFT: depende del proveedor del hosting; CloudFront está bloqueado en el Learner Lab. Alternativa para después de la EFT: servir la SPA desde un CDN |
| H-1 | Chrome pone en fila los GET idénticos (bloqueo de caché) y falseaba la carga autenticada | Herramienta | Corregido en el script |
| H-2 | JMeter revalidaba las conexiones inactivas recién a los 4,9 s | Herramienta | Corregido en `pom.xml` |

## 5. Conclusión respecto de CP-12

| Criterio de CP-12 | Meta | Resultado final (v0.5.0, 239b897) | Cumple |
|---|---|---|---|
| p95 con 50 usuarios con sesión (mezcla 70/20/10) | < 800 ms | **497 ms** (Mis turnos 498, calendario 515, propuesta 340) | Sí |
| p95 con 50 usuarios sin sesión (JMeter) | < 800 ms | **634 ms** | Sí |
| Errores con sesión | < 1 % | **0 %** (11.619 de 11.619 respuestas 200) | Sí |
| Errores sin sesión (JMeter) | < 1 % | 2,05 %, todos en la descarga del script de la SPA desde el cPanel (D-15); 0 % en la API | Parcial (D-15) |
| Generar el mes de un equipo de 50 personas | < 10 s | Algoritmo con 50 personas: 26 ms (CI); guardado en lotes de 50 filas (301 filas → 12 sentencias); en QA, el equipo de 5 personas: 3,1–3,3 s | Sí |

**CP-12 queda Aprobado para la API y la generación.** La única desviación es D-15: el hosting compartido de la SPA corta
conexiones reutilizadas que JMeter no reintenta; los navegadores sí lo hacen (0 errores en 60 descargas simultáneas desde
Chrome) y se propone servir la SPA desde una CDN en el EFT. En la última corrida el p99 fue 841 ms y el máximo 7,4 s:
son casos aislados (el 99 % respondió en menos de 841 ms) cuya causa se seguirá con CloudWatch en el EFT.

**Recorrido de la optimización con sesión (50 usuarios, 10 min):**

| Corrida | Versión | Errores | p95 total | p95 Propuesta del mes |
|---|---|---|---|---|
| 1. Línea base | 5572c76 | 46,87 % | 977 ms (solo exitosas) | 1.175 ms |
| 2. O-7 y O-8 | 47477bf | 0 % | 855 ms | 1.002 ms |
| 3. O-9 | 239b897 | 0 % | **497 ms** | **340 ms** |
