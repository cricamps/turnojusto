# Registro de defectos de TurnoJusto

Actualizado al 08-12-2026 (Sprint 4, semana 8). Reúne los defectos encontrados en todo el proceso de pruebas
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
| D-12 | La SPA no tenía una política de seguridad de contenido completa (ZAP 10038 y 10055: solo `frame-ancestors`) | OWASP ZAP, Regresión QA (S7, advertencia pendiente) | Media | Alto | P2 | `Content-Security-Policy` con `default-src 'self'`, scripts solo propios y destinos de conexión limitados a la API y Entra ID | v0.5.0 | ZAP en la Regresión QA y recorrido de inicio de sesión en QA | Corregido (falta verificar en QA) |
| D-13 | En QA, `ms-reportes` respondía 503 y la pantalla Reportes mostraba «El servicio no está disponible en este momento» (los otros 4 microservicios respondían 200) | Recorrido manual de las 9 pantallas en QA como Administrador, 08-12-2026 22:45 (`docs/evidencias/s8/D-13_reportes_503_QA.jpg`) | Alta | Medio | P2 | **Causa** (eventos del servicio ECS): desde las 16:25 la tarea de `ms-reportes` se reinició y no pudo arrancar: `ResourceInitializationError … ecr:GetAuthorizationToken … explicit deny in a service control policy`. AWS Academy niega ese permiso a `LabRole` cuando la sesión del Learner Lab está detenida, así que ninguna tarea nueva puede descargar su imagen; ECS reintentó cada 14 minutos. **Corrección:** con la sesión activa, *Pausar o reanudar QA* fuerza un despliegue nuevo de los servicios sin contenedores sanos y muestra cuántos quedaron sanos; procedimiento de revisión: iniciar el Learner Lab antes de encender QA (riesgo R18) | v0.5.0 | 23:52: los 5 microservicios responden 200; *Rendimiento QA* verifica la salud de los 5 antes de medir | Cerrado |
| D-14 | Con 50 usuarios autenticados (CP-12), el API Gateway respondió 429 *Too Many Requests* al 47 % de las solicitudes (2.219 respuestas 429 y 3.238 rechazadas sin cabeceras CORS) | Línea base de CP-12 en QA, 09-12-2026 00:06 a 00:16, carga autenticada desde el navegador | Alta | Alto | P1 | El *stage* `$default` limitaba cada ruta a 25 solicitudes/s (ráfaga 50); la ruta de calendarios concentra el 90 % del tráfico de la prueba. Se sube a 100/s (ráfaga 200) en `infra/aws/api.tf` (O-7) | v0.5.0 | Repetir CP-12 con 50 usuarios: 0 respuestas 429 | Corregido (falta verificar en QA) |

## Resumen

| Gravedad | Cantidad | Cerrados (verificados) |
|---|---|---|
| Crítica | 0 | 0 |
| Alta | 5 (D-04, D-10, D-11, D-13, D-14) | 4 |
| Media | 5 (D-03, D-06, D-07, D-08, D-12) | 4 |
| Baja | 4 (D-01, D-02, D-05, D-09) | 4 |
| **Total** | **14** | **12** |

## Cómo se registra un defecto nuevo

1. Se anota aquí con el siguiente identificador (`D-15`…), dónde se detectó y su clasificación según las escalas.
2. La corrección se hace en una rama o commit que menciona el identificador.
3. Antes de cerrarlo se agrega o ajusta una prueba automatizada que falle sin la corrección (regresión) y se
   ejecuta la suite completa en el CI; si la falla se vio en QA, se repite el paso en QA después del despliegue.
