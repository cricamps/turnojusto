# Registro de defectos de TurnoJusto

Actualizado al 10-12-2026 (Sprint 4, semana 8, campaña de pruebas QA en el ambiente desplegado). Reúne los defectos encontrados en todo el proceso de pruebas
(Sprints 3 y 4), con su clasificación de **gravedad** e **impacto**, la corrección aplicada, la versión que la
incluye y la prueba de regresión que comprueba que el defecto no vuelve a aparecer.

## Escalas de clasificación

**Gravedad:** qué tan grave es la falla para la función afectada.

| Gravedad | Criterio |
|---|---|
| Crítica | Impide usar una funcionalidad principal, pierde o corrompe datos, o expone datos de otra empresa o sucursal. No hay alternativa. |
| Alta | Una funcionalidad principal entrega un resultado incorrecto o una regla de negocio del alcance no se cumple. La alternativa es manual o difícil. |
| Media | Afecta una función secundaria, la usabilidad o la seguridad de forma acotada; existe una alternativa razonable. |
| Baja | Detalle de forma, documentación, trazabilidad o herramientas internas; no cambia el resultado para el usuario. |

**Impacto:** a cuántas personas o procesos alcanza.

| Impacto | Criterio |
|---|---|
| Alto | Todos los usuarios, la equidad de los turnos (objetivo del proyecto) o la seguridad de la plataforma. |
| Medio | Un rol completo (por ejemplo, todos los coordinadores) o una funcionalidad completa. |
| Bajo | Casos puntuales o solo el equipo de desarrollo (pipeline, pruebas, documentación). |

**Prioridad de corrección** = combinación de ambas: *Crítica* o *Alta con impacto Alto* → P1 (antes del siguiente
despliegue); *Alta* o *Media con impacto Alto* → P2 (dentro del sprint); el resto → P3 (planificada).

## Registro

| ID | Defecto | Detectado en | Gravedad | Impacto | Prioridad | Corrección | Versión | Regresión | Estado |
|---|---|---|---|---|---|---|---|---|---|
| D-01 | Una prueba de ms-organizacion tenía la etiqueta CP-32, que corresponde a feriados | Revisión de trazabilidad (S7) | Baja | Bajo | P3 | Se renombró la prueba | v0.4.0 | Revisión de etiquetas en `TRAZABILIDAD_PRUEBAS.md` | Cerrado |
| D-02 | Vitest intentaba ejecutar las pruebas de Playwright y el CI fallaba | CI del frontend (S7) | Baja | Bajo | P3 | Vitest se limita a `src/**/*.test.ts(x)` | v0.4.0 | CI en cada push | Cerrado |
| D-03 | En 360 px, Mis turnos tenía desplazamiento horizontal | Prueba de CP-11 (S7) | Media | Medio | P2 | Rediseño en tarjetas con chips que bajan de línea | v0.4.0 | Playwright CP-11 (Pixel 5) | Cerrado |
| D-04 | Los turnos liberados por un traslado contaban como cubiertos por su antiguo titular en los reportes de equidad | Revisión del diseño de la liberación (S7) | Alta | Alto | P1 | Mis turnos y los reportes excluyen los turnos `LIBERADO` sin reasignar | v0.4.0 | LiberacionYReasignacionTest, CP-09 y CP-15 | Cerrado |
| D-05 | El empaquetado de fn-notificaciones exigía Azure Functions Core Tools | Primer build de la función (S7) | Baja | Bajo | P3 | `host.json` con extension bundle v4 | v0.4.0 | Workflow *Despliegue fn-notificaciones* | Cerrado |
| D-06 | La Function App rechazaba Java «21»: debía indicarse «21.0» | Creación de recursos en Azure (S7) | Media | Medio | P2 | Plan Flex Consumption con Java 21.0 en el script | v0.4.0 | Despliegue de la función | Cerrado |
| D-07 | La SPA no enviaba la cabecera contra clickjacking (ZAP 10020, riesgo medio) | OWASP ZAP, Regresión QA #2 (S7) | Media | Alto | P2 | `.htaccess` con `X-Frame-Options: SAMEORIGIN`, `frame-ancestors 'self'` y `Permissions-Policy` | v0.4.0 | ZAP en cada Regresión QA | Cerrado |
| D-08 | Los identificadores de varias pruebas no coincidían con el plan (CP-28 y CP-29 en pruebas de solicitud y doble aprobación) | Retroalimentación docente de la semana 6 | Media | Bajo | P3 | 44 pruebas y 14 solicitudes de Newman corregidas; CP-33 y CP-34 | v0.4.2 | Matriz de trazabilidad | Cerrado |
| D-09 | Rechazar un reemplazo sin motivo respondía 422 y el plan (CP-29) espera 400 | Revisión de trazabilidad (S7) | Baja | Bajo | P3 | El motivo se valida al recibir la solicitud (`RechazoRequest`) | v0.4.2 | ReemplazoControllerTest «CP-29…» | Cerrado |
| D-10 | Solo el Administrador registraba y editaba fichas; el plan (CP-20 a CP-24) asigna esa tarea al Coordinador | Revisión de trazabilidad (S7) | Alta | Medio | P2 | El Coordinador registra y edita fichas de su sucursal con rol Empleado | v0.4.3 | EmpleadoServiceTest y EmpleadoControllerTest «CP-20…», «CP-24…», «CP-34…» | Cerrado |
| D-11 | Se aceptaba como reemplazante a una persona que registró «no puede», vacaciones, licencia o permiso ese día; el turno podía quedar sin cubrir | Ejecución de CP-30 (S8) | Alta | Medio | P2 | ms-empleados entrega quiénes no pueden en la fecha; ms-turnos responde 422 «Reemplazante no disponible» al solicitar y al aprobar; el diálogo no ofrece a esas personas | v0.5.0 | ReemplazoServiceTest «CP-30…» (3), ClientesRestTest, DisponibilidadServiceTest y DisponibilidadControllerTest «CP-30…», reemplazos.test.ts «CP-30…» (2) | Cerrado |
| D-12 | La SPA no tenía una política de seguridad de contenido completa (ZAP 10038 y 10055: solo `frame-ancestors`) | OWASP ZAP, Regresión QA (S7, advertencia pendiente) | Media | Alto | P2 | `Content-Security-Policy` con `default-src 'self'`, scripts solo propios y destinos de conexión limitados a la API y Entra ID | v0.5.0 | *Regresión QA* #15 (09-12-2026, v0.5.0): ZAP ya no informa 10038 (CSP ausente); 0 fallas, y 10055 queda solo por `style-src 'unsafe-inline'`, que necesitan los estilos de MUI (riesgo residual aceptado). Inicio de sesión con Entra y recorrido de 7 pantallas sin violaciones de CSP | Cerrado |
| D-13 | En QA, `ms-reportes` respondía 503 y la pantalla Reportes mostraba «El servicio no está disponible en este momento» (los otros 4 microservicios respondían 200) | Recorrido manual de las 9 pantallas en QA como Administrador, 08-12-2026 22:45 (`docs/evidencias/s8/D-13_reportes_503_QA.jpg`) | Alta | Medio | P2 | **Causa** (eventos del servicio ECS): desde las 16:25 la tarea de `ms-reportes` se reinició y no pudo arrancar: `ResourceInitializationError … ecr:GetAuthorizationToken … explicit deny in a service control policy`. AWS Academy niega ese permiso a `LabRole` cuando la sesión del Learner Lab está detenida, así que ninguna tarea nueva puede descargar su imagen; ECS reintentó cada 14 minutos. **Corrección:** con la sesión activa, *Pausar o reanudar QA* fuerza un despliegue nuevo de los servicios sin contenedores sanos y muestra cuántos quedaron sanos; procedimiento de revisión: iniciar el Learner Lab antes de encender QA (riesgo R18) | v0.5.0 | 23:52: los 5 microservicios responden 200; *Rendimiento QA* verifica la salud de los 5 antes de medir | Cerrado |
| D-14 | Con 50 usuarios autenticados (CP-12), el API Gateway respondió 429 *Too Many Requests* al 47 % de las solicitudes (2.219 respuestas 429 y 3.238 rechazadas sin cabeceras CORS) | Línea base de CP-12 en QA, 09-12-2026 00:06 a 00:16, carga autenticada desde el navegador | Alta | Alto | P1 | El *stage* `$default` limitaba cada ruta a 25 solicitudes/s (ráfaga 50); la ruta de calendarios concentra el 90 % del tráfico de la prueba. Se sube a 100/s (ráfaga 200) en `infra/aws/api.tf` (O-7) | v0.5.0 | CP-12 repetido el 09-12-2026 21:45 a 21:55 UTC con 50 usuarios: 11.402 solicitudes, todas 200 (0 respuestas 429, antes 2.219); límite verificado en la consola (`docs/evidencias/s8/O-7_limite_API_Gateway.jpg`) | Cerrado |
| D-15 | En la prueba JMeter de 50 hilos, el 8,2 % de las descargas del script principal de la SPA terminó en `NoHttpResponseException` (253 de 3.089); el resto de las solicitudes no tuvo errores | *Rendimiento QA* #3, 09-12-2026 03:46 a 03:57 UTC | Baja | Bajo | P3 | **Causa:** el hosting cPanel cierra las conexiones *keep-alive* inactivas sin avisar y el cliente HTTP reutiliza una ya cerrada. Validar la conexión antes de reutilizarla (`httpclient4.validate_after_inactivity=500`) no lo eliminó, y los navegadores reintentan solos, por lo que el usuario no lo ve. **Mitigación planificada:** servir la SPA desde una CDN (CloudFront o Azure Front Door) en el EFT | — | Repetir *Rendimiento QA* con la SPA en la CDN: 0 errores | Abierto (aceptado para la semana 8) |
| D-16 | Generar la propuesta de un mes tardaba 8,6 a 9,4 s para un equipo de 5 personas; con 50 personas (CP-12) superaría el máximo de 10 s | Medición de la generación en QA (equipo 2001, febrero 2027, 3 corridas), 09-12-2026 01:20 | Alta | Medio | P2 | **Causa:** el cálculo tomaba ~2,1 s y el resto era guardar fila por fila: con `IDENTITY`, Hibernate inserta de a una para conocer cada identificador y cada fila es un viaje AWS (Virginia) → Oracle Cloud (Santiago). **Corrección (O-8):** secuencias `ASG.SEQ_PROPUESTA*` de 50 en 50 (`db/asg/V3`, aplicada el 09-12-2026, `docs/evidencias/s8/O-8_secuencias_ASG_V3.jpg`) e inserción por lotes de 50 (`hibernate.jdbc.batch_size`) | v0.5.0 | `PersistenciaPorLotesTest`: 301 filas con 12 sentencias (antes 301). En QA (09-12-2026, mismo equipo y mes): 3,1 a 3,3 s de punta a punta en 5 corridas (antes 8,6 a 9,4 s) | Cerrado |
| D-17 | Con 50 usuarios sin errores, «Propuesta del mes» quedó como la consulta más lenta (mediana 853 ms, p95 1.002 ms) y llevó el p95 total a 855 ms, sobre el criterio de CP-12 (800 ms) | CP-12 repetido en QA con O-7 y O-8, 09-12-2026 21:45 a 21:55 UTC | Media | Medio | P3 | **Causa:** armar la respuesta cuesta cuatro viajes AWS → Oracle Cloud (propuesta, cuotas, turnos asignados y excepciones). **Corrección (O-9):** caché en memoria de la propuesta vigente por empresa, equipo y mes (5 min), descartada en cada escritura; solo ms-asignacion escribe propuestas y corre en un contenedor | v0.5.0 | `CacheVigentesTest` y `PropuestaServiceTest` (una lectura a Oracle, invalidación al generar, sin fuga entre sucursales). CP-12 repetido en QA el 09-12-2026 22:13 a 22:23 UTC: «Propuesta del mes» p95 340 ms y p95 total 497 ms, 0 % de errores | Cerrado |
| D-18 | En los formularios (Nuevo empleado, sucursal y turno) los mensajes de error de un campo ya corregido seguían en rojo y el aviso superior decía «Revisa 5 campo(s)» o mostraba el 409 anterior hasta el siguiente intento de guardar | Prueba QA CP-21/CP-22 y CP-26/CP-27 en turnojusto.xkcx.cl, 10-12-2026 22:50 (`docs/evidencias/s8/qa/defectos/D-18_antes_mensajes_validacion_no_se_limpian.jpg`) | Baja | Medio | P3 | Hook `useErroresFormulario`: al cambiar un campo se borra su error y el aviso se recalcula con los que quedan (o desaparece, también si era un error del servidor). Se usa en `EmpleadoPanel`, `Empresa` (sucursal) y `Turnos` | v0.5.1 | `erroresFormulario.test.ts` (4 pruebas); repetido en QA el 11-12-2026 con v0.5.1 (`D-18_despues_errores_se_limpian_QA.jpg`) | Cerrado (verificado en QA) |
| D-19 | Registrar un empleado tardaba 15,8 s (POST `/v1/empleados`): la invitación a Microsoft Entra (token, búsqueda e invitación en Graph) se hacía dentro de la transacción del registro y retenía la conexión a Oracle | Prueba QA CP-20, 10-12-2026 22:52, Resource Timing del navegador (15.758 ms) | Media | Medio | P3 | La ficha se guarda y responde de inmediato; `InvitacionCuentas` envía la invitación después del commit en un hilo virtual y vincula el Object ID en una transacción corta (si Graph no responde, la cuenta se vincula en el primer ingreso). `EntraGraphClient` con límites de 3 s de conexión y 10 s de lectura | v0.5.1 | `InvitacionCuentasTest` (4) y `EmpleadoServiceTest` «CP-20…»; en QA (v0.5.1, 11-12-2026 23:40) el alta de la ficha de admin.demo respondió 201 en 5.864 ms (antes 15.758 ms; el resto es el viaje entre nubes y la validación de sucursal) | Cerrado (verificado en QA) |
| D-20 | La pantalla Feriados de 2027 terminaba el 21-05-2027: la migración V5 cargó solo el primer semestre de 2027, por lo que una propuesta de junio a diciembre de 2027 habría puesto turnos en 12 feriados nacionales (incumple CP-04 y F6) | Prueba QA CP-32, 10-12-2026 22:57 (`docs/evidencias/s8/qa/defectos/D-20_feriados_2027_solo_hasta_mayo.jpg`) | Alta | Alto | P1 | `db/org/V7__feriados_chile_2027_segundo_semestre.sql`: 12 feriados nacionales del segundo semestre de 2027 (incluye el viernes 17-09 de la Ley 20.983) y el regional de Arica del 07-06 | v0.5.1 | Aplicada en Oracle el 11-12-2026 23:22 como ADMIN (`db/org/V7_aplicar_como_ADMIN.sql`, idempotente): 13 filas, 12 nacionales y 1 regional (`D-20_despues_V7_aplicada_Oracle.jpg`); CP-04 con un mes del segundo semestre de 2027 | Cerrado |
| D-21 | «Cambiar persona» en la propuesta ofrecía a quien todavía no ingresaba a la rotación ese día (el servidor lo rechazaba con «La persona no está disponible…», pero la lista no debía mostrarla) | Prueba QA CP-14, 10-12-2026 23:03 (`docs/evidencias/s8/qa/defectos/D-21_antes_lista_ofrece_persona_no_disponible.jpg`) | Baja | Bajo | P3 | El diálogo filtra con `puedeEseDia` (fecha de ingreso y de desactivación) y avisa si no queda nadie; el servidor sigue validando la disponibilidad | v0.5.1 | `turnos.test.ts` «puedeEseDia (D-21)» (3 pruebas); repetido en QA el 11-12-2026 con v0.5.1: el diálogo del vie 04-12 ya solo ofrece a Tomás Valenzuela (`D-21_despues_lista_sin_persona_no_disponible.jpg`) | Cerrado (verificado en QA) |
| D-22 | En el Inicio del Coordinador («Resumen de tu sucursal») la tarjeta «Empleados en rotación» muestra 18 «en la empresa» (total de la empresa), mientras su sucursal tiene 9; el resto de la página y la API sí se limitan a su sucursal | Prueba QA CP-03 con coordinador.demo, 11-12-2026 23:14 (`docs/evidencias/s8/qa/casos/CP-03.jpg`) | Baja | Bajo | P3 | Propuesta: para el Coordinador, la tarjeta debe contar solo su sucursal (`/api/v1/empleados/resumen` filtrado por el contexto del token) | — | CP-03 en QA | Abierto (planificado para el EFT) |

## Resumen

| Gravedad | Cantidad | Cerrados (verificados) |
|---|---|---|
| Crítica | 0 | 0 |
| Alta | 7 (D-04, D-10, D-11, D-13, D-14, D-16, D-20) | 7 |
| Media | 7 (D-03, D-06, D-07, D-08, D-12, D-17, D-19) | 7 |
| Baja | 8 (D-01, D-02, D-05, D-09, D-15, D-18, D-21, D-22) | 6 |
| **Total** | **22** | **20** |

Los defectos D-18 a D-22 salieron de la campaña de pruebas QA del 10 y 11-12-2026 (43 casos: 32 ejecutados en
turnojusto.xkcx.cl con pantallazo, 10 con pruebas automatizadas y el video funcional, y CP-12 con la prueba de carga;
ver `docs/TRAZABILIDAD_PRUEBAS.md`).

## Cómo se registra un defecto nuevo

1. Se anota aquí con el siguiente identificador (`D-18`…), dónde se detectó y su clasificación según las escalas.
2. La corrección se hace en una rama o commit que menciona el identificador.
3. Antes de cerrarlo se agrega o ajusta una prueba automatizada que falle sin la corrección (regresión) y se
   ejecuta la suite completa en el CI; si la falla se vio en QA, se repite el paso en QA después del despliegue.
