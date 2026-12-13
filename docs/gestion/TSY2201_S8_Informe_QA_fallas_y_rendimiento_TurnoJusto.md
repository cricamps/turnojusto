---
title: "Informe de pruebas QA, fallas y rendimiento · TurnoJusto"
subtitle: "TSY2201 Taller Aplicado de Software · Semana 8 · Sumativa «Probando, ajustando y optimizando»"
author: "Cynthia Torres y Cristobal Camps (Grupo 2) · Docente: Alonso Esteban Castillo Pizarro"
date: "11-12-2026"
lang: es-CL
---

# 1. Resumen

Este informe complementa el informe de pruebas y optimización del 09-12-2026 con la campaña de pruebas QA sobre el
sistema desplegado en la nube (https://turnojusto.xkcx.cl), ejecutada el 10 y el 11-12-2026 con las tres cuentas de
la aplicación (Administrador, Coordinador y Empleado). Reúne lo que pide la pauta en un solo lugar:

- **Pruebas QA:** 43 casos (34 del plan y 9 nuevos). 36 se ejecutaron en el navegador o contra la API con el token de
  cada rol y tienen pantallazo con el caso, el resultado esperado y el obtenido; 6 se cubren con pruebas automatizadas
  y el video funcional; CP-12 con la prueba de carga. El detalle caso por caso está en el **Plan de pruebas v7**.
- **Fallas:** 23 registradas en todo el proyecto, **ordenadas de la más grave a la menos grave** en la sección 2, con
  su impacto y prioridad. La campaña QA encontró 6 nuevas (D-18 a D-23).
- **Correcciones:** cómo se corrigió cada falla y los pantallazos del error (antes) y de la corrección (después) en la
  sección 3. Ninguna corrección rompió pruebas existentes: los 6 componentes siguen en verde en el CI.
- **Rendimiento:** tiempo de carga de cada pantalla medido con las herramientas del navegador, con su explicación, y
  los resultados de carga y consumo de recursos (sección 4).
- **Documentos actualizados:** qué documento de la semana 3 cambió y por qué (sección 5).

Versión probada: v0.5.0 (10-12) y v0.5.1 (11-12, correcciones D-18 a D-21). Repositorio: https://github.com/cricamps/turnojusto.

# 2. Tabla de fallas ordenada por gravedad

Escalas (detalle en docs/REGISTRO_DEFECTOS.md): **gravedad** Crítica, Alta, Media o Baja según cuánto afecta a la
función; **impacto** Alto, Medio o Bajo según a cuántas personas o procesos alcanza; **prioridad** P1 (antes del
siguiente despliegue), P2 (dentro del sprint) o P3 (planificada). Dentro de cada gravedad, las fallas se ordenan por
impacto. No hubo fallas de gravedad Crítica.

| N.º | ID | Falla | Gravedad | Impacto | Prioridad | Estado |
|---|---|---|---|---|---|---|
| 1 | D-04 | Los turnos liberados por un traslado contaban como cubiertos por su antiguo titular en los reportes de equidad | **Alta** | Alto | P1 | Cerrado |
| 2 | D-14 | Con 50 usuarios autenticados (CP-12), el API Gateway respondió 429 Too Many Requests al 47 % de las solicitudes (2.219 respuestas 429 y 3.238… | **Alta** | Alto | P1 | Cerrado |
| 3 | D-20 | La pantalla Feriados de 2027 terminaba el 21-05-2027: la migración V5 cargó solo el primer semestre de 2027, por lo que una propuesta de junio a… | **Alta** | Alto | P1 | Cerrado |
| 4 | D-10 | Solo el Administrador registraba y editaba fichas; el plan (CP-20 a CP-24) asigna esa tarea al Coordinador | **Alta** | Medio | P2 | Cerrado |
| 5 | D-11 | Se aceptaba como reemplazante a una persona que registró «no puede», vacaciones, licencia o permiso ese día; el turno podía quedar sin cubrir | **Alta** | Medio | P2 | Cerrado |
| 6 | D-13 | En QA, ms-reportes respondía 503 y la pantalla Reportes mostraba «El servicio no está disponible en este momento» (los otros 4 microservicios… | **Alta** | Medio | P2 | Cerrado |
| 7 | D-16 | Generar la propuesta de un mes tardaba 8,6 a 9,4 s para un equipo de 5 personas; con 50 personas (CP-12) superaría el máximo de 10 s | **Alta** | Medio | P2 | Cerrado |
| 8 | D-07 | La SPA no enviaba la cabecera contra clickjacking (ZAP 10020, riesgo medio) | **Media** | Alto | P2 | Cerrado |
| 9 | D-12 | La SPA no tenía una política de seguridad de contenido completa (ZAP 10038 y 10055: solo frame-ancestors) | **Media** | Alto | P2 | Cerrado |
| 10 | D-03 | En 360 px, Mis turnos tenía desplazamiento horizontal | **Media** | Medio | P2 | Cerrado |
| 11 | D-06 | La Function App rechazaba Java «21»: debía indicarse «21.0» | **Media** | Medio | P2 | Cerrado |
| 12 | D-17 | Con 50 usuarios sin errores, «Propuesta del mes» quedó como la consulta más lenta (mediana 853 ms, p95 1.002 ms) y llevó el p95 total a 855 ms, sobre… | **Media** | Medio | P3 | Cerrado |
| 13 | D-19 | Registrar un empleado tardaba 15,8 s (POST /v1/empleados): la invitación a Microsoft Entra (token, búsqueda e invitación en Graph) se hacía dentro de… | **Media** | Medio | P3 | Cerrado (pendiente medir en QA tras el despliegue) |
| 14 | D-08 | Los identificadores de varias pruebas no coincidían con el plan (CP-28 y CP-29 en pruebas de solicitud y doble aprobación) | **Media** | Bajo | P3 | Cerrado |
| 15 | D-18 | En los formularios (Nuevo empleado, sucursal y turno) los mensajes de error de un campo ya corregido seguían en rojo y el aviso superior decía… | **Baja** | Medio | P3 | Cerrado (verificado en QA) |
| 16 | D-01 | Una prueba de ms-organizacion tenía la etiqueta CP-32, que corresponde a feriados | **Baja** | Bajo | P3 | Cerrado |
| 17 | D-02 | Vitest intentaba ejecutar las pruebas de Playwright y el CI fallaba | **Baja** | Bajo | P3 | Cerrado |
| 18 | D-05 | El empaquetado de fn-notificaciones exigía Azure Functions Core Tools | **Baja** | Bajo | P3 | Cerrado |
| 19 | D-09 | Rechazar un reemplazo sin motivo respondía 422 y el plan (CP-29) espera 400 | **Baja** | Bajo | P3 | Cerrado |
| 20 | D-15 | En la prueba JMeter de 50 hilos, el 8,2 % de las descargas del script principal de la SPA terminó en NoHttpResponseException (253 de 3.089); el resto… | **Baja** | Bajo | P3 | Abierto (aceptado para la semana 8) |
| 21 | D-21 | «Cambiar persona» en la propuesta ofrecía a quien todavía no ingresaba a la rotación ese día (el servidor lo rechazaba con «La persona no está… | **Baja** | Bajo | P3 | Cerrado (pendiente repetir en QA tras el despliegue) |
| 22 | D-22 | En el Inicio del Coordinador («Resumen de tu sucursal») la tarjeta «Empleados en rotación» muestra 18 «en la empresa» (total de la empresa), mientras… | **Baja** | Bajo | P3 | Abierto (planificado para el EFT) |
| 23 | D-23 | En «Pedir reemplazo», la lista «¿Quién te reemplaza?» repite los grupos de otras sucursales (1002, 1003, 1002, 1003…) y los rotula con el número de… | **Baja** | Bajo | P3 | Abierto (planificado para el EFT) |

**Resumen:** 0 críticas, 7 altas, 7 medias y 9 bajas; 20 cerradas, D-15 abierta y aceptada (hosting de la SPA), y D-22 y
D-23 abiertas y planificadas para el EFT (las tres de gravedad Baja).

# 3. Fallas y su corrección

Cada falla se corrigió en una rama que menciona su identificador, con una prueba automatizada que falla sin la
corrección (regresión) y, cuando la falla se vio en QA, repitiendo el paso en QA después del despliegue.

| ID | Cómo se corrigió | Prueba de regresión | Versión |
|---|---|---|---|
| D-04 | Mis turnos y los reportes excluyen los turnos LIBERADO sin reasignar | LiberacionYReasignacionTest, CP-09 y CP-15 | v0.4.0 |
| D-14 | El stage $default limitaba cada ruta a 25 solicitudes/s (ráfaga 50); la ruta de calendarios concentra el 90 % del tráfico de la prueba. Se sube a 100/s (ráfaga 200) en infra/aws/api.tf (O-7) | CP-12 repetido el 09-12-2026 21:45 a 21:55 UTC con 50 usuarios: 11.402 solicitudes, todas 200 (0 respuestas 429, antes 2.219); límite verificado en… | v0.5.0 |
| D-20 | db/org/V7__feriados_chile_2027_segundo_semestre.sql: 12 feriados nacionales del segundo semestre de 2027 (incluye el viernes 17-09 de la Ley 20.983) y el regional de Arica del 07-06 | Aplicada en Oracle el 11-12-2026 23:22 como ADMIN (db/org/V7_aplicar_como_ADMIN.sql, idempotente): 13 filas, 12 nacionales y 1 regional… | v0.5.1 |
| D-10 | El Coordinador registra y edita fichas de su sucursal con rol Empleado | EmpleadoServiceTest y EmpleadoControllerTest «CP-20…», «CP-24…», «CP-34…» | v0.4.3 |
| D-11 | ms-empleados entrega quiénes no pueden en la fecha; ms-turnos responde 422 «Reemplazante no disponible» al solicitar y al aprobar; el diálogo no ofrece a esas personas | ReemplazoServiceTest «CP-30…» (3), ClientesRestTest, DisponibilidadServiceTest y DisponibilidadControllerTest «CP-30…», reemplazos.test.ts «CP-30…»… | v0.5.0 |
| D-13 | Causa (eventos del servicio ECS): desde las 16:25 la tarea de ms-reportes se reinició y no pudo arrancar: ResourceInitializationError … ecr:GetAuthorizationToken … explicit deny in a service control policy. AWS Academy niega ese permiso a LabRole cuando la sesión del Learner Lab está detenida, así… | 23:52: los 5 microservicios responden 200; Rendimiento QA verifica la salud de los 5 antes de medir | v0.5.0 |
| D-16 | Causa: el cálculo tomaba ~2,1 s y el resto era guardar fila por fila: con IDENTITY, Hibernate inserta de a una para conocer cada identificador y cada fila es un viaje AWS (Virginia) → Oracle Cloud (Santiago). Corrección (O-8): secuencias ASG.SEQ_PROPUESTA de 50 en 50 (db/asg/V3, aplicada el… | PersistenciaPorLotesTest: 301 filas con 12 sentencias (antes 301). En QA (09-12-2026, mismo equipo y mes): 3,1 a 3,3 s de punta a punta en 5 corridas… | v0.5.0 |
| D-07 | .htaccess con X-Frame-Options: SAMEORIGIN, frame-ancestors 'self' y Permissions-Policy | ZAP en cada Regresión QA | v0.4.0 |
| D-12 | Content-Security-Policy con default-src 'self', scripts solo propios y destinos de conexión limitados a la API y Entra ID | Regresión QA #15 (09-12-2026, v0.5.0): ZAP ya no informa 10038 (CSP ausente); 0 fallas, y 10055 queda solo por style-src 'unsafe-inline', que… | v0.5.0 |
| D-03 | Rediseño en tarjetas con chips que bajan de línea | Playwright CP-11 (Pixel 5) | v0.4.0 |
| D-06 | Plan Flex Consumption con Java 21.0 en el script | Despliegue de la función | v0.4.0 |
| D-17 | Causa: armar la respuesta cuesta cuatro viajes AWS → Oracle Cloud (propuesta, cuotas, turnos asignados y excepciones). Corrección (O-9): caché en memoria de la propuesta vigente por empresa, equipo y mes (5 min), descartada en cada escritura; solo ms-asignacion escribe propuestas y corre en un… | CacheVigentesTest y PropuestaServiceTest (una lectura a Oracle, invalidación al generar, sin fuga entre sucursales). CP-12 repetido en QA el… | v0.5.0 |
| D-19 | La ficha se guarda y responde de inmediato; InvitacionCuentas envía la invitación después del commit en un hilo virtual y vincula el Object ID en una transacción corta (si Graph no responde, la cuenta se vincula en el primer ingreso). EntraGraphClient con límites de 3 s de conexión y 10 s de lectura | InvitacionCuentasTest (4) y EmpleadoServiceTest «CP-20…» | v0.5.1 |
| D-08 | 44 pruebas y 14 solicitudes de Newman corregidas; CP-33 y CP-34 | Matriz de trazabilidad | v0.4.2 |
| D-18 | Hook useErroresFormulario: al cambiar un campo se borra su error y el aviso se recalcula con los que quedan (o desaparece, también si era un error del servidor). Se usa en EmpleadoPanel, Empresa (sucursal) y Turnos | erroresFormulario.test.ts (4 pruebas); repetido en QA el 11-12-2026 con v0.5.1 (D-18_despues_errores_se_limpian_QA.jpg) | v0.5.1 |
| D-01 | Se renombró la prueba | Revisión de etiquetas en TRAZABILIDAD_PRUEBAS.md | v0.4.0 |
| D-02 | Vitest se limita a src//.test.ts(x) | CI en cada push | v0.4.0 |
| D-05 | host.json con extension bundle v4 | Workflow Despliegue fn-notificaciones | v0.4.0 |
| D-09 | El motivo se valida al recibir la solicitud (RechazoRequest) | ReemplazoControllerTest «CP-29…» | v0.4.2 |
| D-15 | Causa: el hosting cPanel cierra las conexiones keep-alive inactivas sin avisar y el cliente HTTP reutiliza una ya cerrada. Validar la conexión antes de reutilizarla (httpclient4.validate_after_inactivity=500) no lo eliminó, y los navegadores reintentan solos, por lo que el usuario no lo ve.… | Repetir Rendimiento QA con la SPA en la CDN: 0 errores | — |
| D-21 | El diálogo filtra con puedeEseDia (fecha de ingreso y de desactivación) y avisa si no queda nadie; el servidor sigue validando la disponibilidad | turnos.test.ts «puedeEseDia (D-21)» (3 pruebas) | v0.5.1 |
| D-22 | Propuesta: para el Coordinador, la tarjeta debe contar solo su sucursal (/api/v1/empleados/resumen filtrado por el contexto del token) | CP-03 en QA | — |
| D-23 | Propuesta: ordenar los candidatos por grupo antes de agruparlos (el Autocomplete agrupa solo opciones contiguas) y mostrar el nombre de la sucursal que ya entrega ms-organizacion | CP-30 en QA | — |

## 3.1 D-20 · Faltaban los feriados del segundo semestre de 2027 (Alta)

**Error:** en la prueba CP-32 la pantalla Feriados de 2027 terminaba el 21 de mayo. Una propuesta de junio a
diciembre de 2027 habría puesto turnos en 12 feriados nacionales.

![D-20 antes: Feriados 2027 llega solo hasta el 21-05-2027 (10-12-2026)](../evidencias/s8/qa/defectos/D-20_feriados_2027_solo_hasta_mayo.jpg){width=15.5cm}

**Corrección:** migración db/org/V7 con los 12 feriados nacionales del segundo semestre (incluye el viernes 17-09,
Ley 20.983) y el regional de Arica (07-06). Se aplicó en Oracle como ADMIN con un script que no duplica filas.

![D-20 después: V7 aplicada en Oracle, 13 feriados insertados (11-12-2026 23:22)](../evidencias/s8/qa/defectos/D-20_despues_V7_aplicada_Oracle.jpg){width=15.5cm}

![D-20 después: la pantalla Feriados de 2027 muestra junio a diciembre (11-12-2026 23:48)](../evidencias/s8/qa/defectos/D-20_despues_feriados_2027_pantalla.jpg){width=15.5cm}

## 3.2 D-19 · Registrar un empleado tardaba 15,8 s (Media)

**Error:** en CP-20 el botón «Registrar empleado» quedó en «Guardando…» y la solicitud POST /api/v1/empleados tardó
**15.758 ms** (medido con Resource Timing del navegador). La invitación a Microsoft Entra (token, búsqueda del
usuario e invitación en Microsoft Graph) se hacía dentro de la transacción, reteniendo la conexión a Oracle.

![D-19: el registro terminó bien, pero tardó 15,8 s (CP-20, 10-12-2026)](../evidencias/s8/qa/casos/CP-20.jpg){width=15.5cm}

**Corrección (v0.5.1):** la ficha se guarda y responde de inmediato; la clase InvitacionCuentas envía la invitación
después del commit, en un hilo aparte, y vincula la cuenta en una transacción corta. Si Graph no responde, la cuenta se
vincula en el primer ingreso de la persona. El cliente de Graph ahora tiene límites de espera (3 s de conexión y 10 s
de lectura). Regresión: InvitacionCuentasTest (4 pruebas) y EmpleadoServiceTest «CP-20». **Verificación en QA:** el
11-12-2026 el alta de la ficha de admin.demo respondió en **5.864 ms** (antes 15.758 ms); el tiempo restante es el
viaje entre AWS y Oracle Cloud y la validación de la sucursal, no la invitación.

## 3.3 D-18 · Los mensajes de error no se limpiaban al corregir el campo (Baja)

**Error:** en CP-21 y CP-22, después de completar nombres, apellidos, correo y sucursal, los mensajes seguían en rojo
y el aviso decía «Revisa 5 campo(s)» hasta volver a guardar.

![D-18 antes: campos ya completados siguen marcados (10-12-2026)](../evidencias/s8/qa/defectos/D-18_antes_mensajes_validacion_no_se_limpian.jpg){width=15.5cm}

**Corrección (v0.5.1):** el hook useErroresFormulario borra el error del campo que cambia y recalcula el aviso;
se usa en los formularios de empleados, sucursales y turnos. Verificado en QA con el Coordinador:

![D-18 después: al escribir nombres y apellidos el aviso baja a «Revisa 2 campo(s)» (11-12-2026)](../evidencias/s8/qa/defectos/D-18_despues_errores_se_limpian_QA.jpg){width=15.5cm}

## 3.4 D-21 · «Cambiar persona» ofrecía a quien no podía ese día (Baja)

**Error:** en CP-14, para el viernes 04-12 el diálogo ofrecía a Valentina, que ingresa a la rotación el 10-12. El
servidor lo rechazó, pero la lista no debía mostrarla.

![D-21 antes: la lista ofrece a quien aún no ingresa (10-12-2026)](../evidencias/s8/qa/defectos/D-21_antes_lista_ofrece_persona_no_disponible.jpg){width=15.5cm}

![D-21: el servidor bloquea el cambio con «La persona no está disponible el 2026-12-04…»](../evidencias/s8/qa/casos/CP-14.jpg){width=15.5cm}

**Corrección (v0.5.1):** el diálogo filtra con puedeEseDia (fecha de ingreso y de desactivación) y avisa si no queda
nadie; el servidor sigue validando. Regresión: turnos.test.ts «puedeEseDia (D-21)» (3 pruebas). Verificado en QA:

![D-21 después: para el vie 04-12 solo se ofrece a Tomás Valenzuela (11-12-2026 23:49)](../evidencias/s8/qa/defectos/D-21_despues_lista_sin_persona_no_disponible.jpg){width=15.5cm}


## 3.5 D-22 · El Inicio del Coordinador muestra el total de la empresa (Baja, abierta)

En CP-03, la tarjeta «Empleados en rotación» del Coordinador muestra 18 «en la empresa», aunque su sucursal tiene 9;
la API y el resto de la página sí se limitan a su sucursal (ver la tabla del pantallazo). Se planifica para el EFT.

![D-22 y CP-03: la API no entrega datos de otra sucursal; la tarjeta muestra el total de la empresa](../evidencias/s8/qa/casos/CP-03.jpg){width=15.5cm}


## 3.6 D-23 · Grupos de sucursal repetidos al pedir un reemplazo (Baja, abierta)

En CP-30, con empleado.demo, la lista «¿Quién te reemplaza?» ofrece solo a quienes pueden ese día (sin Camila
Contreras, que registró que no puede el 26-12), pero los grupos de otras sucursales se repiten (1002, 1003, 1002, 1003…)
y muestran el número de la sucursal en vez de su nombre. No impide pedir el reemplazo. Se planifica para el EFT:
ordenar los candidatos por grupo antes de agruparlos y mostrar el nombre de la sucursal.

![D-23: grupos «Sucursal 1002» y «Sucursal 1003» repetidos en la lista de reemplazantes (11-12-2026 23:55)](../evidencias/s8/qa/defectos/D-23_grupos_repetidos.jpg){width=15.5cm}

## 3.7 D-13 · Servicios no disponibles con el Learner Lab detenido (Alta)

**Error:** la pantalla mostraba «No tienes acceso todavía · El servicio no está disponible». Los eventos de ECS
mostraban que la tarea no podía descargar su imagen ni sus secretos (ResourceInitializationError) porque AWS Academy
bloquea esos permisos cuando la sesión del laboratorio está detenida. Se repitió el 10-12 al iniciar la campaña.

![D-13: el perfil no carga porque los servicios no arrancan (10-12-2026)](../evidencias/s8/qa/defectos/D-13_recurrencia_10-12_perfil_no_disponible.jpg){width=15.5cm}

![D-13: eventos de ECS con ResourceInitializationError (10-12-2026)](../evidencias/s8/qa/defectos/D-13_recurrencia_eventos_ECS.jpg){width=15.5cm}

**Corrección:** con la sesión del laboratorio activa, el workflow «Pausar o reanudar QA» (o el mismo comando en AWS
CloudShell) fuerza un despliegue nuevo de los 5 servicios; quedaron sanos a las 21:42 del 10-12 y a las 23:06 del 11-12.

## 3.8 D-14 · El API Gateway respondía 429 con 50 usuarios (Alta)

![D-14 antes: errores 4xx (429) en CloudWatch durante la carga de 50 usuarios (09-12-2026)](../evidencias/s8/qa/defectos/D-14_antes_429_cloudwatch.jpg){width=15.5cm}

![D-14 después de O-7: 0 errores 4xx con la misma carga](../evidencias/s8/qa/defectos/D-14_despues_0_4xx_cloudwatch.jpg){width=15.5cm}

## 3.9 D-16 · Generar la propuesta tardaba 8,6–9,4 s (Alta)

![D-16: registros de la generación antes (2,1–2,4 s de cálculo y ~6,4 s guardando fila por fila) y después de O-8](../evidencias/s8/qa/defectos/D-16_logs_generacion_antes_despues.jpg){width=15.5cm}


# 4. Pruebas de rendimiento

## 4.1 Tiempo de carga por pantalla (herramientas del navegador)

Se midió cada pantalla como Administrador en QA el 10-12-2026, con la API de rendimiento del navegador (la misma
información de la pestaña Network de las herramientas de desarrollo de Chrome), mostrada en un panel sobre cada
pantalla: cantidad de solicitudes, DOMContentLoaded, Load y **«Pantalla con datos»**, que es el tiempo hasta que
termina la última llamada a la API, es decir, cuando la persona ya ve la información.

| Pantalla | Solicitudes | DOMContentLoaded (ms) | Load (ms) | Pantalla con datos (ms) |
|---|---|---|---|---|
| Inicio, primera carga después de encender QA | 20 | 140 | 405 | **10.109** |
| Inicio (Administrador) | 19 | 129 | 230 | **2.196** |
| Empresa y sucursales | 20 | 86 | 169 | **2.671** |
| Equipos | 19 | 92 | 161 | **1.895** |
| Empleados | 21 | 82 | 144 | **2.693** |
| Configuración de turnos | 19 | 83 | 152 | **2.738** |
| Calendario y propuesta | 21 | 86 | 157 | **2.836** |
| Feriados | 17 | 82 | 161 | **2.214** |
| Reemplazos | 20 | 81 | 155 | **2.222** |
| Reportes, primera consulta (equidad 7.290 ms) | 19 | 89 | 165 | **8.396** |
| Reportes, segunda carga (equidad 2.404 ms) | 19 | 86 | 159 | **3.447** |

**Cómo se leen estos tiempos.**

- **La interfaz carga rápido:** DOMContentLoaded entre 81 y 140 ms y Load entre 144 y 405 ms en todas las pantallas.
  Desde la optimización O-1 los scripts quedan en la caché del navegador y cada pantalla descarga solo su parte.
- **Los datos tardan 1,9 a 2,8 s** en una carga normal. Cada pantalla hace de 4 a 7 llamadas a la API y cada llamada
  cruza de AWS (Virginia, EE. UU.) a la base Oracle en Santiago y vuelve: entre 300 y 1.300 ms por llamada, como se
  ve en la columna Tiempo de cada panel. Por eso el cuello de botella es la red entre nubes y no el cómputo: con 50
  usuarios la CPU media de los servicios no superó el 4 % (sección 4.3).
- **La primera carga después de encender QA tarda ~10 s** (Inicio 10.109 ms y la primera consulta de Reportes
  8.396 ms): los contenedores de Java recién iniciados cargan clases y abren las conexiones a Oracle. A partir de la
  segunda carga, la misma pantalla baja a 2 a 3,5 s.
- **Contexto educativo:** el ambiente QA usa el Learner Lab de AWS Academy con los recursos mínimos (0,5 vCPU y 1 GB
  por servicio, en instancias Spot que se apagan cada noche para cuidar el presupuesto) y la base de datos en otro
  proveedor de nube. En producción se propone ubicar los servicios y la base en la misma región, lo que elimina la
  mayor parte de estos tiempos.
- **Desde el 12-12, QA corre en un laboratorio nuevo de AWS Academy.** El docente habilitó dos laboratorios (USD 50
  cada uno) y recomendó repartir los componentes. Terraform quedó preparado para eso: una cuenta con el API Gateway de
  entrada y los microservicios de organización, empleados y turnos, y otra con asignación y reportes, que se llaman por
  sus API Gateway con el token del usuario. El reparto se desplegó en 11 minutos, sin cambios en el código, y los 5
  servicios respondieron 200; pero obligaba a iniciar los dos laboratorios para usar QA, así que para la última semana
  los 5 microservicios quedaron en un solo laboratorio, cuyo presupuesto alcanza (riesgo R26).
- Los tamaños de las respuestas de la API aparecen como «—» porque el navegador no los informa para otro dominio
  sin la cabecera Timing-Allow-Origin; los tiempos sí son exactos.

![Rendimiento · Inicio, primera carga después de encender QA](../evidencias/s8/qa/rendimiento/P00_inicio_arranque_en_frio.jpg){width=15.5cm}

![Rendimiento · Inicio (Administrador)](../evidencias/s8/qa/rendimiento/P01_inicio.jpg){width=15.5cm}

![Rendimiento · Empresa y sucursales](../evidencias/s8/qa/rendimiento/P02_empresa.jpg){width=15.5cm}

![Rendimiento · Equipos](../evidencias/s8/qa/rendimiento/P03_equipos.jpg){width=15.5cm}

![Rendimiento · Empleados](../evidencias/s8/qa/rendimiento/P04_empleados.jpg){width=15.5cm}

![Rendimiento · Configuración de turnos](../evidencias/s8/qa/rendimiento/P05_turnos.jpg){width=15.5cm}

![Rendimiento · Calendario y propuesta](../evidencias/s8/qa/rendimiento/P06_calendario.jpg){width=15.5cm}

![Rendimiento · Feriados](../evidencias/s8/qa/rendimiento/P07_feriados.jpg){width=15.5cm}

![Rendimiento · Reemplazos](../evidencias/s8/qa/rendimiento/P08_reemplazos.jpg){width=15.5cm}

![Rendimiento · Reportes, primera consulta (equidad 7.290 ms)](../evidencias/s8/qa/rendimiento/P09_reportes_primera_carga.jpg){width=15.5cm}

![Rendimiento · Reportes, segunda carga (equidad 2.404 ms)](../evidencias/s8/qa/rendimiento/P10_reportes.jpg){width=15.5cm}


## 4.2 Carga de 50 usuarios concurrentes (CP-12)

Con 50 usuarios con sesión durante 10 minutos (70 % Mis turnos, 20 % calendario y 10 % propuesta):

| Indicador | Línea base | Después de optimizar (O-7 a O-9) | Criterio |
|---|---|---|---|
| Solicitudes en 10 min | 11.643 | 11.619 | — |
| Errores | 46,87 % (429 del API Gateway, D-14) | **0 %** | < 1 % |
| Tiempo p95 total | 977 ms | **497 ms** | < 800 ms |
| Generación del mes (equipo de 5) | 8,6–9,4 s | **3,1–3,3 s** | < 10 s |
| Script inicial de la SPA (JMeter p95) | 1.439 ms | 642 ms | — |

## 4.3 Consumo de recursos (CloudWatch, 50 usuarios)

| Servicio | CPU media / máx. (%) | Memoria media / máx. (%) |
|---|---|---|
| ms-organizacion | 2,5 / 11,3 | 36,0 / 36,6 |
| ms-empleados | 2,9 / 7,4 | 33,7 / 34,3 |
| ms-turnos | 3,2 / 7,8 | 39,7 / 40,3 |
| ms-asignacion | 3,5 / 11,9 | 31,2 / 31,8 |
| ms-reportes | 1,9 / 4,7 | 19,4 / 19,8 |

Cada servicio tiene 0,5 vCPU y 1 GB. La mediana del tiempo interno (balanceador → microservicio) bajó de 240 a
141 ms con las optimizaciones O-3 a O-5. El detalle de las 9 optimizaciones está en docs/RENDIMIENTO_S8.md.

# 5. Documentos actualizados (entregables de la semana 3)

| Documento de la semana 3 | Versión | ¿Cambió? | Motivo del cambio |
|---|---|---|---|
| Plan de pruebas | v6 → **v7** | Sí | Nueva sección con la ejecución QA del 10 y 11-12: 9 casos nuevos (CP-35 a CP-43), resumen de los 43 casos y un pantallazo por caso con resultado esperado y obtenido |
| Plan de gestión de calidad | v6 → **v7** | Sí | Indicadores de calidad al cierre: 23 fallas por gravedad, 20 cerradas, 42 de 43 casos aprobados y tiempos por pantalla |
| Plan de gestión de riesgos | v6 → **v7** | Sí | Se materializó el riesgo de créditos del Learner Lab (saldo de USD 0,8) y el apagado automático dejó QA fuera de servicio a las 23:00; se agrega la respuesta aplicada (redespliegue en un laboratorio nuevo el 12-12) y el riesgo R26 |
| Propuesta y plan de trabajo | v6 → **v7** | Sí | Seguimiento de las actividades 30 y 31 al 11-12 (pruebas QA, correcciones v0.5.1 y video funcional) |
| Plan de comunicaciones | v6 | No | No cambiaron los interesados ni los canales; la entrega del video se comunica por el canal ya definido (AVA) |
