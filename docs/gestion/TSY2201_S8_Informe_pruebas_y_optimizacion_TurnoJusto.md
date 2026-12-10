---
title: "Informe de pruebas, ajustes y optimización · TurnoJusto"
subtitle: "TSY2201 Taller Aplicado de Software · Semana 8 · Sprint 4"
author: "Cynthia Torres y Cristobal Camps (Grupo 2) · Docente: Alonso Esteban Castillo Pizarro"
date: "09-12-2026"
lang: es-CL
---

# Resumen

En la semana 8 se probó TurnoJusto completo en el ambiente QA con pruebas manuales y automatizadas, se registraron y
clasificaron 7 fallas nuevas (D-11 a D-17) por gravedad e impacto, se corrigieron 6 con su prueba de regresión y
verificación en QA, y se optimizó el rendimiento con 9 cambios (O-1 a O-9) medidos antes y después. Con 50 usuarios con sesión
durante 10 minutos, el p95 bajó a **497 ms** con **0 % de errores** (antes, 46,9 % de errores), y generar la propuesta
del mes pasó de 8,6–9,4 s a 3,1–3,3 s. Queda abierta D-15 (hosting de la SPA), aceptada para esta entrega.

Sistema: https://turnojusto.xkcx.cl · Repositorio: https://github.com/cricamps/turnojusto (versión v0.5.0).


**Objetivo del sprint:** probar, ajustar y optimizar. Cerrar los casos del plan de pruebas que quedaron en Parcial
o Pendiente, registrar y clasificar cada falla encontrada, corregirla sin regresiones y medir el rendimiento antes y
después de optimizar, con la arquitectura de microservicios desplegada en QA.

**Versión:** `v0.5.0` · **Sistema:** https://turnojusto.xkcx.cl · **Repositorio:** https://github.com/cricamps/turnojusto

## 1. Pruebas ejecutadas y su registro

| Tipo | Herramienta | Qué se ejecutó en la semana 8 | Registro |
|---|---|---|---|
| Caja blanca (automatizadas) | JUnit 5 + JaCoCo en el CI | 296 pruebas en 6 componentes, todas en verde en cada *pull request* (#1 a #4) | Workflow *CI*; tabla de la sección 5 |
| Caja gris | Vitest, Playwright, MockMvc | 26 pruebas de la SPA (2 nuevas de CP-30) y la cadena de seguridad real con JWT simulados | Workflow *CI* |
| Caja negra (automatizadas, en QA) | Newman + OWASP ZAP | Colección contra el API Gateway después de cada despliegue y escaneo pasivo de la SPA | Workflow *Regresión QA* |
| Rendimiento (automatizadas) | JMeter 5.6 + CloudWatch | 50 hilos durante 10 min, antes y después de optimizar | Workflow *Rendimiento QA* (#1 a #3); `docs/RENDIMIENTO_S8.md` |
| Rendimiento con sesión | `pruebas/carga/carga_autenticada.js` | 50 usuarios con la mezcla del plan (70/20/10): línea base y 2 corridas después de optimizar (otras 2 se descartaron: bloqueo de caché del navegador y token vencido a mitad de la prueba) | `docs/RENDIMIENTO_S8.md` |
| Manuales en QA | Recorrido de las pantallas como Administrador | 9 pantallas; encontró D-13 (Reportes no disponible) | `docs/REGISTRO_DEFECTOS.md`, `docs/evidencias/s8` |

La matriz `TRAZABILIDAD_PRUEBAS.md` relaciona cada uno de los 34 casos del plan con su
prueba automatizada, su evidencia en QA y su estado. Resumen al cierre de la semana: 21 Aprobados, 13 Parciales y 0 Pendientes de 34 (en la semana 7: 19, 14 y 1); CP-30 y CP-12 pasaron a Aprobado.

## 2. Fallas encontradas y su clasificación

Todas quedan en `REGISTRO_DEFECTOS.md` con **gravedad** (Crítica, Alta, Media, Baja),
**impacto** (Alto, Medio, Bajo) y **prioridad** (P1 a P3). Las de esta semana:

| ID | Falla | Gravedad / impacto / prioridad | Corrección | Estado |
|---|---|---|---|---|
| D-11 | Se podía elegir como reemplazante a quien registró «no puede» ese día (CP-30) | Alta / Alto / P1 | Endpoint de no disponibles y validación al solicitar y aprobar | Cerrado |
| D-12 | La SPA no tenía una política de seguridad de contenido completa (ZAP) | Media / Alto / P2 | `Content-Security-Policy` completa | Cerrado |
| D-13 | Reportes respondía 503 en QA | Alta / Medio / P2 | Causa: Learner Lab detenido niega ECR; *Pausar o reanudar QA* recupera los servicios | Cerrado |
| D-14 | 47 % de errores 429 con 50 usuarios con sesión | Alta / Alto / P1 | O-7: límite del API Gateway 100/s por ruta | Cerrado |
| D-15 | El hosting de la SPA corta conexiones *keep-alive* (8 % en JMeter) | Baja / Bajo / P3 | Mitigación planificada: CDN para el EFT | Abierto (aceptado) |
| D-16 | Generar la propuesta tardaba 8,6–9,4 s | Alta / Medio / P2 | O-8: inserción por lotes | Cerrado |
| D-17 | «Propuesta del mes» dejaba el p95 en 855 ms | Media / Medio / P3 | O-9: caché de la propuesta vigente | Cerrado |

## 3. Correcciones sin regresiones

Cada corrección se hizo en una rama con su prueba automatizada (que falla sin la corrección), pasó el CI completo
antes de fusionarse y, después del despliegue, se repitió en QA:

| Corrección | Prueba de regresión | Verificación en QA |
|---|---|---|
| CP-30 / D-11 | ReemplazoServiceTest, ClientesRestTest, DisponibilidadServiceTest y DisponibilidadControllerTest, reemplazos.test.ts | `no-disponibles` devuelve a Matías González y Camila Contreras en sus fechas |
| D-12 | ZAP en *Regresión QA* | 0 violaciones de CSP al recorrer 7 pantallas |
| D-14 | Carga con sesión de 50 usuarios | 0 respuestas 429 (antes 2.219) |
| D-16 | PersistenciaPorLotesTest (301 → 12 sentencias) | Generación 3,1–3,3 s |
| D-17 | CacheVigentesTest (4) y PropuestaServiceTest (2) | «Propuesta del mes» p95 1.002 → 340 ms con 50 usuarios |

Las 296 pruebas JUnit y las 26 de la SPA siguieron en verde después de cada cambio; ninguna prueba existente
se modificó para hacerla pasar.

## 4. Pruebas de optimización

Detalle completo en `RENDIMIENTO_S8.md`. Resumen:

| Indicador | Antes | Después |
|---|---|---|
| p95 total, carga anónima JMeter (50 usuarios) | 1.420 ms | **634 ms** |
| Script inicial de la SPA (media / p95) | 1.207 / 1.439 ms | **460 / 642 ms** |
| Errores con sesión (50 usuarios) | 46,9 % | **0 %** |
| p95 total con sesión (50 usuarios) | — (la mitad no llegó) | **497 ms** (0 % de errores, 11.619 solicitudes) |
| Generar la propuesta del mes (QA) | 8,6–9,4 s | **3,1–3,3 s** |
| Latencia interna ALB → microservicio (p50) | 240 ms | **141 ms** |
| CPU / memoria por servicio con 50 usuarios | ≤ 2,2 % / ≤ 42 % | ≤ 3,5 % / ≤ 40 % |

Optimizaciones: O-1 (SPA dividida por pantalla), O-2 (gzip), O-3 (pool de conexiones a Oracle), O-4 y O-5
(caché de turnos y calendario en una consulta), O-6 (reinicio de la JVM ante falta de memoria), O-7 (límite del API Gateway), O-8 (inserción por lotes) y O-9
(caché de la propuesta vigente).

## 5. Funcionalidades desplegadas y estado de la arquitectura

Las **11 funcionalidades** del alcance están desplegadas en QA (F1 a F8 en los Sprints 1 y 2, F9 a F11 en el
Sprint 3). En este sprint se completó la regla de CP-30 en F10 (solo se ofrecen reemplazantes disponibles), con el
endpoint nuevo `GET /api/v1/empleados/disponibilidad/no-disponibles`.

| Componente | Nube | Despliegue | Estado |
|---|---|---|---|
| SPA React (código dividido, CSP completa) | Hosting HTTPS `turnojusto.xkcx.cl` | Rama `web`, publicada por el pipeline | Operativa |
| API Gateway + autorizador JWT de Entra (100 solicitudes/s por ruta) | AWS | Terraform | Operativo |
| ms-organizacion, ms-empleados, ms-turnos, ms-asignacion, ms-reportes | AWS ECS Fargate Spot (ALB interno, puertos 8081 a 8085) | Imagen propia en ECR y servicio ECS por microservicio; apagado de 23:00 a 08:00 | Operativos (5 de 5 sanos) |
| Service Bus, fn-notificaciones, Communication Services Email | Azure | Script y workflow propios | Operativos |
| Identidad | Microsoft Entra ID | App TurnoJusto con 3 roles | Operativa |
| Base de datos | Oracle Autonomous Database (Santiago) | Esquemas ORG, EMP, TUR, ASG y REP; ASG con la migración V3 (secuencias de 50) | Operativa |

| Componente | Pruebas | Cobertura de líneas | Cobertura de ramas |
|---|---|---|---|
| ms-organizacion | 58 | 77,6 % | 63,1 % |
| ms-empleados | 77 (antes 74) | 76,5 % | 65,4 % |
| ms-turnos | 90 (antes 79) | 82,8 % (antes 81,3 %) | 69,5 % |
| ms-asignacion | 38 (antes 30) | 82,4 % (antes 80,0 %) | 71,8 % |
| ms-reportes | 19 | 89,0 % | 74,3 % |
| fn-notificaciones | 14 | 74,9 % | 69,1 % |
| Frontend | 26 (Vitest) + 2 (Playwright) | — | — |

## 6. Documentos actualizados en esta entrega

- `docs/experiencia1`: los 5 documentos de la Experiencia 1 en **versión 6**.
- `RENDIMIENTO_S8.md`, `REGISTRO_DEFECTOS.md` y `TRAZABILIDAD_PRUEBAS.md`.
- `CAMBIOS_MODELO_DATOS.md` y `db/TurnoJusto_script_completo_v3.sql` con `asg/V3`.
- `CHANGELOG.md` y `pruebas/README.md`.

## 7. Pendiente para el EFT

D-15 (servir la SPA desde una CDN), contraste final del algoritmo con los datos anonimizados del piloto (CP-05),
los recorridos en QA con las cuentas demo que dejan en Parcial a los casos por rol, y la usabilidad con el equipo piloto.


# Anexo · Detalle de las pruebas de rendimiento

### 2. Resultados antes y después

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

### 3. Optimizaciones aplicadas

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

### 4. Hallazgos

| ID | Hallazgo | Gravedad / impacto | Estado |
|---|---|---|---|
| D-14 | El API Gateway respondía 429 al 47 % de las solicitudes autenticadas con 50 usuarios | Alta / Alto | Cerrado con O-7: 11.402 solicitudes, todas 200 |
| D-16 | Generar la propuesta tardaba 8,6–9,4 s con 5 personas (guardado fila por fila entre nubes) | Alta / Medio | Cerrado con O-8: 3,1–3,3 s |
| D-17 | «Propuesta del mes» dejaba el p95 total en 855 ms con 50 usuarios | Media / Medio | Cerrado con O-9: p95 total 497 ms |
| D-15 | El hosting de la SPA (cPanel) cierra conexiones *keep-alive* reutilizadas: 6,8 % a 8,2 % de `NoHttpResponseException` en JMeter, aun con un archivo de 9,5 KB. Un navegador reintenta en ese caso (60 descargas simultáneas desde Chrome: 0 errores) | Baja / Bajo | Abierto: depende del proveedor del hosting. Alternativa propuesta para la EFT: servir la SPA desde un CDN (S3 + CloudFront o Azure Static Web Apps) |
| H-1 | Chrome pone en fila los GET idénticos (bloqueo de caché) y falseaba la carga autenticada | Herramienta | Corregido en el script |
| H-2 | JMeter revalidaba las conexiones inactivas recién a los 4,9 s | Herramienta | Corregido en `pom.xml` |

### 5. Conclusión respecto de CP-12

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


# Recomendaciones para la entrega final

- Servir la SPA desde una CDN (S3 + CloudFront o Azure Static Web Apps) para cerrar D-15 y bajar la descarga inicial.
- Repetir *Rendimiento QA* y la carga con sesión antes de la EFT, con el mismo procedimiento, para detectar regresiones.
- Mantener las cachés con un único contenedor por servicio; si se escala a más de uno, pasar la invalidación a un
  evento de Service Bus o a una caché compartida.
- Completar los recorridos por rol con las cuentas demo y el contraste final con los datos del piloto (CP-05).
