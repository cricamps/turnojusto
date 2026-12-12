# Avance del Sprint 4 · Semana 8 (07-12 al 13-12-2026)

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

La matriz [`TRAZABILIDAD_PRUEBAS.md`](TRAZABILIDAD_PRUEBAS.md) relaciona cada uno de los 34 casos del plan con su
prueba automatizada, su evidencia en QA y su estado. Resumen al cierre de la semana: 21 Aprobados, 13 Parciales y 0 Pendientes de 34 (en la semana 7: 19, 14 y 1); CP-30 y CP-12 pasaron a Aprobado.

## 2. Fallas encontradas y su clasificación

Todas quedan en [`REGISTRO_DEFECTOS.md`](REGISTRO_DEFECTOS.md) con **gravedad** (Crítica, Alta, Media, Baja),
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

Detalle completo en [`RENDIMIENTO_S8.md`](RENDIMIENTO_S8.md). Resumen:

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

- [`docs/experiencia1`](experiencia1/README.md): los 5 documentos de la Experiencia 1 en **versión 6**.
- [`RENDIMIENTO_S8.md`](RENDIMIENTO_S8.md), [`REGISTRO_DEFECTOS.md`](REGISTRO_DEFECTOS.md) y [`TRAZABILIDAD_PRUEBAS.md`](TRAZABILIDAD_PRUEBAS.md).
- [`CAMBIOS_MODELO_DATOS.md`](CAMBIOS_MODELO_DATOS.md) y `db/TurnoJusto_script_completo_v3.sql` con `asg/V3`.
- [`CHANGELOG.md`](../CHANGELOG.md) y [`pruebas/README.md`](../pruebas/README.md).

## 7. Pendiente para el EFT

D-15 (servir la SPA desde una CDN), contraste final del algoritmo con los datos anonimizados del piloto (CP-05),
los recorridos en QA con las cuentas demo que dejan en Parcial a los casos por rol, y la usabilidad con el equipo piloto.


## Actualización del 11-12-2026: campaña de pruebas QA y versión v0.5.1

- **Pruebas QA en el sistema desplegado** (10 y 11-12): 43 casos con las cuentas de los 3 roles (34 del plan y 9
  nuevos, CP-35 a CP-43); 36 con pantallazo en QA, 42 aprobados y 1 parcial (CP-05). Evidencia en
  `docs/evidencias/s8/qa` y en el Plan de pruebas v7.
- **Fallas nuevas:** D-18 a D-23. D-20 (feriados del segundo semestre de 2027, Alta) se aplicó en Oracle; D-18, D-19
  y D-21 se corrigieron en v0.5.1 (PR #6); las cuatro se verificaron en QA el 11-12 y D-22 y D-23 (Bajas) quedan planificadas.
- **Rendimiento por pantalla:** tiempo de carga de las 9 pantallas medido en el navegador (interfaz en 81–140 ms,
  datos en 1,9–2,8 s, ~10 s en la primera carga después de encender QA).
- **Cuentas demo para el video:** admin.demo, coordinador.demo y empleado.demo; guion en `docs/GUION_VIDEO_S8.md`.
- **Documentos:** Plan de pruebas, Plan de gestión de calidad, Plan de gestión de riesgos y Propuesta y plan de
  trabajo en versión 7; informe `docs/gestion/TSY2201_S8_Informe_QA_fallas_y_rendimiento_TurnoJusto.docx`.
