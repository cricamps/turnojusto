# Trazabilidad entre el plan de pruebas y la evidencia

Actualizada al 09-12-2026 (versión `v0.5.0`, semana 8; la primera versión, del 04-12-2026, respondió a la retroalimentación de la semana 6): cada caso del plan de pruebas (`docs/experiencia1/TSY2201_EXP1_Plan_de_pruebas_TurnoJusto_v6.docx`) indica qué prueba lo cubre, qué se verificó en QA y qué falta.

**Cómo leer esta matriz**

- Cada prueba automatizada empieza su nombre (`@DisplayName` en JUnit, `it(...)` en Vitest, nombre de la solicitud en Newman) con el caso que cubre, por ejemplo `CP-29: rechazar sin motivo responde 400…`. Las que validan una regla sin caso propio en el plan llevan la funcionalidad (`F1`, `F2`, `F10`).
- **Aprobado:** cada resultado esperado del plan tiene evidencia (prueba automatizada o revisión en QA).
- **Parcial:** una parte está verificada; la columna *Qué falta* dice exactamente qué.
- **Pendiente:** el caso no se ha ejecutado.

Resumen al 11-12-2026, después de la campaña de pruebas QA en el sistema desplegado: **42 Aprobados y 1 Parcial de 43 casos** (34 del plan y 9 nuevos, CP-35 a CP-43); ver la sección *Campaña de pruebas QA* al final. Al 09-12 eran 21 Aprobados y 13 Parciales de 34 (en la semana 7: 19, 14 y 1). La tabla principal conserva el estado del 09-12: los 13 casos en *Parcial* de esa tabla quedan *Aprobado* en la campaña, salvo CP-05, que sigue *Parcial* por tener datos sintéticos.

| Caso | Escenario | Evidencia automatizada | Evidencia en QA | Qué falta | Estado |
|---|---|---|---|---|---|
| CP-01 | Acceso sin token, con token vencido o de otro emisor | MockMvc en los 5 servicios: «CP-01: sin token…» (Sucursal, Empresa, Empleado, ConfigTurno, Reemplazo, Propuesta y Reporte ControllerTest) | Newman, carpeta «Sin token»: 9 rutas sin token y 1 token falsificado → 401 (Regresión QA #3) | Repetir con un token vencido real y revisar que la solicitud no llegue al log del microservicio | **Parcial** |
| CP-02 | Empleado intenta aprobar un reemplazo | ReemplazoControllerTest › «CP-02: un Empleado no puede aprobar reemplazos (403)» | — | Comprobar en QA, con empleado.demo, que la pantalla no muestra «Aprobar» y que la solicitud sigue pendiente | **Parcial** |
| CP-03 | Coordinador consulta datos de otra sucursal o empresa | EmpleadoServiceTest, SucursalServiceTest, EquipoServiceTest, ReporteServiceTest, ConfigTurnoServiceTest, DisponibilidadServiceTest y PropuestaServiceTest («CP-03: …»): otra sucursal → lista filtrada o 404; otra empresa → 404 | Newman, carpeta «Coordinador»: se omite mientras no estén los secretos QA_* | — | **Aprobado** |
| CP-04 | No hay turnos en feriados ni días especiales | AsignadorEquitativoTest y PropuestaServiceTest «CP-04…» / «CP-04 y CP-32…» | — | — | **Aprobado** |
| CP-05 | Contraste del algoritmo con 6 meses históricos | ContrasteHistoricoTest «CP-05 (preliminar)» con datos sustitutos: desviación máxima 0,55; CalculadoraEquidadTest (fórmula de la cuota) | — | Contraste final con los datos anonimizados del piloto | **Parcial** |
| CP-06 | Ingreso a la rotación a mitad de período | AsignadorEquitativoTest «CP-06…» | — | — | **Aprobado** |
| CP-07 | Editar la propuesta y publicar el calendario | PropuestaServiceTest (ajuste manual), CalendarioServiceTest (versión 1, historial y TurnoPublicado una sola vez), PublicadorOutboxTest | Calendarios publicados en QA desde S6 | — | **Aprobado** |
| CP-08 | Aprobar un reemplazo y contabilizar a quien cubrió | ReemplazoServiceTest «CP-08: el coordinador de destino aprueba…», ReemplazoTest «CP-08: un reemplazo interno queda APROBADO…», CalculadoraEquidadTest «CP-08: un reemplazo suma el turno a quien lo cubrió…», ProcesadorEventosTest y RedactorTest (correos) | Evento sintético en Service Bus (CP-16): 2 correos enviados a los 27 s | Recorrido completo en QA con las cuentas demo y revisión del buzón de prueba | **Parcial** |
| CP-09 | Trasladar a un empleado de sucursal | EmpleadoServiceTest, LiberacionYReasignacionTest, ProcesadorEventosEmpleadosTest y RedactorTest («CP-09: …») | — | Comprobar en QA que Reportes conserva el acumulado anterior al traslado | **Parcial** |
| CP-10 | Exportar el reporte mensual a Excel | ExportadorExcelTest | Descarga en QA (v0.3.0) | — | **Aprobado** |
| CP-11 | Mis turnos en un celular de 360 px | Playwright (Pixel 5, 360 × 800) «CP-11…»; misTurnos.test.ts | — | Repetir en un celular real (Android e iPhone) | **Parcial** |
| CP-12 | Carga de 50 usuarios concurrentes | RendimientoAsignadorTest «CP-12: el mes de un equipo de 50 personas se genera en menos de 10 s» (26 ms con 60 turnos y 244 cupos); PersistenciaPorLotesTest (301 filas en 12 sentencias) | QA, 09-12-2026, v0.5.0: carga con sesión de 50 usuarios por 10 min (`pruebas/carga`): 11.619 solicitudes, 0 % de errores, p95 497 ms; JMeter (*Rendimiento QA* #3): p95 634 ms, 0 % de errores en la API; generación del mes en QA 3,1–3,3 s. Detalle en `docs/RENDIMIENTO_S8.md` | D-15: 2,05 % de errores de JMeter al descargar la SPA desde el cPanel (no afecta a la API; los navegadores reintentan) | **Aprobado** |
| CP-13 | Empleado intenta crear un equipo | EquipoControllerTest «CP-13: el Empleado no puede crear un equipo (403) y el equipo no se crea» | Newman, carpeta «Empleado»: se omite mientras no estén los secretos QA_* | Comprobar en QA que el menú no muestra «Crear equipo» al Empleado | **Parcial** |
| CP-14 | La generación respeta la indisponibilidad | AsignadorEquitativoTest, PropuestaServiceTest y DisponibilidadServiceTest («CP-14: …») | — | — | **Aprobado** |
| CP-15 | Exclusión de trabajadores desactivados | AsignadorEquitativoTest, EmpleadoServiceTest (desactivar y directorio solo con activos), LiberacionYReasignacionTest, ResolutorContextoTest y RedactorTest («CP-15: …») | — | Comprobar en QA que el reporte de meses anteriores conserva su historial | **Parcial** |
| CP-16 | Un evento repetido no duplica las notificaciones | ProcesadorEventosTest «CP-16…» | Azure: el mismo evento 4 veces → 1 procesamiento, 1 registro de idempotencia, 0 mensajes en dead-letter (02-12-2026) | Evidencia del buzón: que llegó un solo correo | **Parcial** |
| CP-17 | Administrador crea un equipo | EquipoServiceTest «CP-17…» | — | — | **Aprobado** |
| CP-18 | No se duplica un equipo | EquipoServiceTest «CP-18…» (409 con el mensaje que muestra la pantalla) | — | — | **Aprobado** |
| CP-19 | Asignar el coordinador de un equipo | EquipoServiceTest «CP-19…» (3 pruebas) | — | — | **Aprobado** |
| CP-20 | Coordinador registra un empleado con datos válidos | EmpleadoServiceTest «CP-20: el Coordinador registra una persona con rol Empleado en su sucursal» y «…con RUT normalizado…»; EmpleadoControllerTest «CP-20…» (Coordinador y Administrador, 201); empleados.test.ts | — | Prueba automatizada de la invitación de Entra y registro en QA con coordinador.demo | **Parcial** |
| CP-21 | Campos obligatorios al registrar | EmpleadoControllerTest y validaciones.test.ts «CP-21 y CP-22…» | — | — | **Aprobado** |
| CP-22 | RUT con dígito verificador inválido | EmpleadoControllerTest y validaciones.test.ts «CP-21 y CP-22…» | — | — | **Aprobado** |
| CP-23 | RUT repetido en la empresa | EmpleadoServiceTest «CP-23…» | — | — | **Aprobado** |
| CP-24 | Editar los datos de un empleado | EmpleadoServiceTest «CP-24: el Coordinador edita la ficha de una persona de su sucursal» (RUT y sucursal no cambian); empleados.test.ts | Revisión manual en QA con el Administrador (semana 5) | Comprobar ACTUALIZADO_EN y ACTUALIZADO_POR en una prueba automatizada | **Parcial** |
| CP-25 | Crear la configuración de un turno | ConfigTurnoServiceTest «CP-25…» | — | — | **Aprobado** |
| CP-26 | Personas por turno fuera de rango | ConfigTurnoControllerTest «CP-26…» (0 y 21 → 400); turnos.test.ts | — | — | **Aprobado** |
| CP-27 | Turno duplicado del mismo día y hora | ConfigTurnoControllerTest y ConfigTurnoServiceTest «CP-27…» | — | — | **Aprobado** |
| CP-28 | Coordinador rechaza un reemplazo con motivo | ReemplazoServiceTest «CP-28: rechazar deja el turno con la solicitante y publica ReemplazoRechazado con el motivo»; RedactorTest «CP-08 y CP-28…» (correo con el motivo) | — | Revisar en QA el correo que recibe la solicitante | **Parcial** |
| CP-29 | No se puede rechazar sin motivo | ReemplazoControllerTest «CP-29: rechazar sin motivo responde 400…» (nueva en S7); ReemplazoTest «CP-29: el rechazo exige motivo» | — | Prueba automatizada del botón deshabilitado (hoy verificado en el código de Reemplazos.tsx) | **Parcial** |
| CP-30 | Solo se ofrecen reemplazantes disponibles | ReemplazoServiceTest «CP-30: …» (activo y sin choque; no disponible al solicitar, al aprobar y otra persona no disponible: 4 pruebas), ClientesRestTest, DisponibilidadServiceTest y DisponibilidadControllerTest «CP-30: …», reemplazos.test.ts «CP-30: …» (2) | QA, 08-12-2026: `GET /api/v1/empleados/disponibilidad/no-disponibles` devuelve a Matías González (3003) el 04-12 y el 11-12 y a Camila Contreras (3004) el 26-12, según sus restricciones, sin tipo ni motivo | — | **Aprobado** |
| CP-31 | Hora de cierre anterior a la apertura | SucursalServiceTest, SucursalControllerTest y validaciones.test.ts «CP-31…» | — | — | **Aprobado** |
| CP-32 | Día especial solo de su sucursal | FeriadoServiceTest y PropuestaServiceTest «CP-32…» | — | — | **Aprobado** |
| CP-33 | Reemplazo entre sucursales con doble aprobación (nuevo) | ReemplazoTest y ReemplazoServiceTest «CP-33: …» (5 pruebas); reemplazos.test.ts (3) | — | Recorrido en QA con dos coordinadores | **Aprobado** |
| CP-34 | Permisos por rol en cada recurso (nuevo) | MockMvc y pruebas de servicio «CP-34: …» en los 5 microservicios (11 pruebas: incluye que el Coordinador no traslada, no crea coordinadores ni cambia roles); empleados.test.ts | Newman, carpetas por rol: se omiten mientras no estén los secretos QA_* | — | **Aprobado** |

## Identificadores corregidos

| Antes | Qué prueba en realidad | Ahora |
|---|---|---|
| CP-28 | Solicitud de reemplazo, aprobación de un reemplazo interno y directorio para elegir reemplazante | CP-08, CP-15 y F10 |
| CP-29 | Doble aprobación entre sucursales y bandejas de ambos coordinadores | CP-33 (nuevo) |
| CP-30 | Rechazo con motivo, rechazo sin motivo y rechazo final en la doble aprobación | CP-28, CP-29 y CP-33 |
| CP-31 (ms-reportes) | El turno reemplazado suma a quien lo cubrió | CP-08 |
| CP-13 | El Coordinador solo ve su sucursal (6 pruebas) | CP-03 |
| CP-02 | Permisos por rol fuera de los reemplazos (pruebas y 14 solicitudes de Newman) | CP-34 (nuevo) |
| CP-14 y CP-01 | Acceso de un empleado desactivado; contexto resuelto desde el token | CP-15 y F1 |
| CP-17 | Registro de una sucursal | F2 |
| CP-26 (frontend) | Hora de cierre anterior a la apertura | CP-31 |
| Sin caso | 401 sin token en ms-empleados, ms-reportes y reemplazos; 403 del Empleado en propuestas, calendarios y configuración | CP-01 y CP-34 |

## Casos agregados al plan

### CP-33 · Reemplazo entre sucursales con doble aprobación

- **Requisito:** F10 · Reglas (retroalimentación de la semana 4)
- **Precondiciones:** emp.qa1 (Centro) asignado el viernes 4; emp.maipu1 (Maipú) disponible. coord.centro y coord.maipu con sesión iniciada.
- **Pasos:** 1. emp.qa1 pide que emp.maipu1 lo cubra. 2. coord.centro aprueba. 3. Revisar el calendario y la bandeja de coord.maipu. 4. coord.maipu aprueba (o rechaza con motivo).
- **Resultado esperado:** Tras el paso 2 la solicitud queda en Aprobación parcial y el turno sigue con emp.qa1; ambos coordinadores la ven en su bandeja. Con la segunda aprobación queda Aprobado y el turno pasa a emp.maipu1; si uno rechaza, el rechazo es final. Nadie decide su propio reemplazo ni el mismo coordinador decide los dos lados.

### CP-34 · Permisos por rol en cada recurso

- **Requisito:** F1 · Permisos
- **Precondiciones:** Cuentas con rol Coordinador y Empleado de la empresa 1.
- **Pasos:** 1. Con el Coordinador: crear una sucursal, editar la empresa, trasladar a una persona y registrar a alguien con rol Coordinador. 2. Con el Empleado: listar empleados, ver reportes, configurar turnos, generar una propuesta y publicar un calendario.
- **Resultado esperado:** Todas las operaciones responden 403 y no cambian datos. El Empleado sí puede ver sus turnos y el directorio para elegir reemplazante.

## Correcciones encontradas al revisar la trazabilidad

- **CP-29:** un rechazo sin motivo debe responder **400** y la API respondía 422. Desde `v0.4.2` el motivo se valida al recibir la solicitud (`RechazoRequest`) y lo comprueba `ReemplazoControllerTest › CP-29: rechazar sin motivo responde 400 y la solicitud no se toca`.
- **CP-20 a CP-24:** el plan los ejecuta con el Coordinador y el sistema solo permitía registrar y editar fichas al Administrador. Desde `v0.4.3` el Coordinador registra y edita fichas de su sucursal, solo con rol Empleado; los traslados, desactivaciones y cambios de rol siguen en el Administrador (CP-34).

## Cómo comprobarlo

```bash
# Cantidad de pruebas por caso en un microservicio
cd services/ms-turnos
grep -rho 'DisplayName("CP-[0-9]*' src/test | sort | uniq -c
```


## Campaña de pruebas QA en el sistema desplegado (10 y 11-12-2026)

Pruebas funcionales de QA (no unitarias) en https://turnojusto.xkcx.cl con las cuentas de los tres roles: en el
navegador con mouse y teclado o contra la API con el token real de cada rol. Cada pantallazo
(`docs/evidencias/s8/qa/casos`) lleva una franja con el caso, el resultado esperado, el obtenido y la hora. El
detalle con las imágenes está en el Plan de pruebas v7 (`docs/experiencia1`).

| Caso | Escenario | Rol | Tipo | Resultado obtenido | Evidencia | Estado |
|---|---|---|---|---|---|---|
| CP-01 | Acceso a la API sin token, con firma alterada y con token válido | Sin sesión / Administrador | API con token | Sin token 401, firma alterada 401 y token válido 200 en el API Gateway de QA. | `casos/CP-01.jpg` | **Aprobado** |
| CP-02 | Un Empleado intenta aprobar un reemplazo | Empleado | Manual (navegador) | Con empleado.demo, Reemplazos solo tiene la pestaña «Mis solicitudes» y 0 botones Aprobar o Rechazar; la API lo cubre ReemplazoControllerTest «CP-02…» (403). | `casos/CP-02.jpg` | **Aprobado** |
| CP-03 | El Coordinador consulta datos de otra sucursal | Coordinador | API con token | Las consultas a Maipú devuelven solo datos de Casa Matriz (filtro ignorado) o 404 para una ficha ajena. | `casos/CP-03.jpg` | **Aprobado** |
| CP-04 | No hay turnos en feriados ni días especiales | Administrador | Manual (navegador) | Propuesta de enero 2027: solo viernes 08, 15, 22 y 29; «Omitidos por feriado: 1»; 1.964 ms. | `casos/CP-04.jpg` | **Aprobado** |
| CP-05 | Contraste del algoritmo con 6 meses históricos | — | Automatizada (CI) + video | ContrasteHistoricoTest «CP-05» con datos sintéticos; falta contrastar con datos reales de una empresa (fuera del alcance de QA). | Prueba automatizada y video funcional | **Parcial** |
| CP-06 | Ingreso a la rotación a mitad de período | Administrador | Manual (navegador) | Valentina (ingreso 10-12) capacidad 2 y cuota 1,09 frente a 3 y 1,64 del resto; el 25-12 se omite. | `casos/CP-06.jpg` | **Aprobado** |
| CP-07 | Editar la propuesta antes de publicar | Administrador | Manual (navegador) | Felipe → Tomás el 04-12: desviación 1,36, aviso amarillo y estado «ajustada a mano»; luego «Volver a generar». La publicación se muestra en el video. | `casos/CP-07.jpg` | **Aprobado** |
| CP-08 | Aprobar un reemplazo y contabilizar a quien cubrió | Coordinador | Automatizada (CI) + video | ReemplazoServiceTest, ReemplazoTest y CalculadoraEquidadTest «CP-08…»; el reporte de Casa Matriz muestra 1 reemplazo aprobado (CP-39). Flujo completo en el video. | Prueba automatizada y video funcional | **Aprobado** |
| CP-09 | Trasladar a un empleado de sucursal | Administrador | Manual (navegador) | Casa Matriz · Bodega → Maipú · Cajas el 10-12-2026; «Traslados (2)». | `casos/CP-09.jpg` | **Aprobado** |
| CP-10 | Exportar el reporte a Excel | Administrador | API con token | 200, archivo .xlsx de 4 hojas (6,8 kB); primera llamada 7.849 ms. | `casos/CP-10.jpg` | **Aprobado** |
| CP-11 | Mis turnos en un celular de 360 px | Empleado | Manual (navegador) | Con empleado.demo en una vista de 360 × 640 px: contenido de 345 px, sin desplazamiento horizontal, menú colapsado y «Pedir reemplazo» visible; Playwright «CP-11» (Pixel 5) en el CI. | `casos/CP-11.jpg` | **Aprobado** |
| CP-12 | Carga de 50 usuarios concurrentes | 50 usuarios | Rendimiento | 09-12-2026, v0.5.0: 11.619 solicitudes, 0 % de errores, p95 497 ms (detalle en el informe de rendimiento). | Prueba automatizada y video funcional | **Aprobado** |
| CP-13 | Un Empleado intenta crear un equipo | Empleado | Manual (navegador) | El menú de empleado.demo no muestra Equipos y la ruta /equipos escrita a mano vuelve a /mis-turnos; la API lo cubre EquipoControllerTest «CP-13» (403). | `casos/CP-13.jpg` | **Aprobado** |
| CP-14 | La edición y la generación respetan la indisponibilidad | Administrador | Manual (navegador) | «La persona no está disponible el 2026-12-04…» al elegir a quien ingresa el 10-12 (originó D-21). | `casos/CP-14.jpg` | **Aprobado** |
| CP-15 | Desactivar un empleado sin borrar su historial | Administrador | Manual (navegador) | Inactivo desde 10-12-2026 con motivo; historial de traslados visible; opción Reactivar. | `casos/CP-15.jpg` | **Aprobado** |
| CP-16 | Un evento repetido no duplica las notificaciones | — | Automatizada (CI) + video | ProcesadorEventosTest «CP-16»; en Azure (02-12) el mismo evento 4 veces → 1 procesamiento y 0 mensajes en dead-letter. | Prueba automatizada y video funcional | **Aprobado** |
| CP-17 | El Administrador crea un equipo | Administrador | Manual (navegador) | «Reposición QA S8» en Casa Matriz, activo, 0 integrantes. | `casos/CP-17.jpg` | **Aprobado** |
| CP-18 | No se duplica un equipo en la misma sucursal | Administrador | Manual (navegador) | «Ya existe el equipo Cajas en la sucursal Casa Matriz Santiago Centro». | `casos/CP-18.jpg` | **Aprobado** |
| CP-19 | Asignar el coordinador de un equipo | Administrador | Manual (navegador) | Sofía Sepúlveda Vera asignada a «Reposición QA S8» desde 10-12-2026. | `casos/CP-19.jpg` | **Aprobado** |
| CP-20 | Registrar un empleado con datos válidos | Administrador | Manual (navegador) | Valentina Rojas Prueba (23.456.789-6) registrada; el guardado tardó 15,8 s (originó D-19). | `casos/CP-20.jpg` | **Aprobado** |
| CP-21 | Campos obligatorios al registrar | Administrador | Manual (navegador) | «Revisa 5 campo(s)»: RUT, nombres, apellidos, correo y sucursal. | `casos/CP-21.jpg` | **Aprobado** |
| CP-22 | RUT con dígito verificador inválido | Administrador | Manual (navegador) | 23.456.789-1 rechazado «El RUT no es válido (revisa el dígito verificador)». | `casos/CP-22.jpg` | **Aprobado** |
| CP-23 | RUT repetido en la empresa | Administrador | Manual (navegador) | «Ya existe un empleado con el RUT 16697009-1 en la empresa». | `casos/CP-23.jpg` | **Aprobado** |
| CP-24 | Editar los datos de un empleado | Administrador | Manual (navegador) | Teléfono y cargo actualizados; la ficha muestra la cuenta vinculada a Entra. | `casos/CP-24.jpg` | **Aprobado** |
| CP-25 | Crear la configuración de un turno | Administrador | Manual (navegador) | «Viernes tarde QA», viernes 18:00–22:00, 2 personas, Activo. | `casos/CP-25.jpg` | **Aprobado** |
| CP-26 | Personas por turno fuera de rango | Administrador | Manual (navegador) | 0 y 25 rechazados «Debe ser entre 1 y 20 personas» (el aviso anterior no se limpiaba: D-18). | `casos/CP-26.jpg` | **Aprobado** |
| CP-27 | Turno duplicado del mismo día y hora | Administrador | Manual (navegador) | «Ya existe un turno ese día y hora». | `casos/CP-27.jpg` | **Aprobado** |
| CP-28 | El Coordinador rechaza un reemplazo con motivo | Coordinador | Automatizada (CI) + video | ReemplazoServiceTest «CP-28…»; flujo en el video con coordinador.demo. | Prueba automatizada y video funcional | **Aprobado** |
| CP-29 | No se puede rechazar sin motivo | Coordinador | Automatizada (CI) + video | ReemplazoControllerTest «CP-29…» (400). | Prueba automatizada y video funcional | **Aprobado** |
| CP-30 | Solo se ofrecen reemplazantes disponibles | Empleado | Manual (navegador) | Pedir reemplazo del sáb 26-12 con empleado.demo: 18 compañeros agrupados por equipo y sucursal, sin la solicitante ni Camila Contreras (registró que no puede el 26-12); no se envió la solicitud. Originó D-23 (grupos repetidos). | `casos/CP-30.jpg` | **Aprobado** |
| CP-31 | Hora de cierre anterior a la apertura | Administrador | Manual (navegador) | Apertura 22:00 / cierre 21:00 rechazado «Debe ser posterior a la apertura». | `casos/CP-31.jpg` | **Aprobado** |
| CP-32 | Día especial solo de su sucursal | Administrador | Manual (navegador) | «Inventario anual QA» 15-02-2027, Día especial, Casa Matriz (originó D-20). | `casos/CP-32.jpg` | **Aprobado** |
| CP-33 | Reemplazo entre sucursales con doble aprobación | Coordinadores | Automatizada (CI) + video | ReemplazoTest y ReemplazoServiceTest «CP-33…». | Prueba automatizada y video funcional | **Aprobado** |
| CP-34 | Permisos por rol en cada recurso | Coordinador | Manual (navegador) | Rol fijo «Empleado», sucursal fija «Tu sucursal» y lista con sus 9 fichas. | `casos/CP-34.jpg` | **Aprobado** |
| CP-35 | Inicio de sesión con Microsoft Entra ID (nuevo) | Los 3 roles | Manual (navegador) | Pantalla de ingreso; admin.demo (Administradora), coordinador.demo y empleado.demo (Valentina Rojas Díaz, solo menú de Empleado) ingresaron en QA el 11-12 y ven el menú de su rol. | `casos/CP-35_pantalla_login.jpg`, `casos/CP-35_admin_demo.jpg`, `casos/CP-35_empleado_demo.jpg` | **Aprobado** |
| CP-36 | Cerrar sesión (nuevo) | Coordinador | Manual (navegador) | «Cerrar sesión» lleva al cierre de sesión de Microsoft, que pide la cuenta a cerrar. | `casos/CP-36_paso1_menu.jpg`, `casos/CP-36_paso2_entra.jpg` | **Aprobado** |
| CP-37 | Buscar empleados por nombre (nuevo) | Administrador | Manual (navegador) | «Valentina» deja 2 resultados (pantallazo de CP-20). | `casos/CP-20.jpg` | **Aprobado** |
| CP-38 | No se desactiva una sucursal con equipos activos (nuevo) | Administrador | Manual (navegador) | Viña del Mar sigue activa: «Primero desactiva los equipos activos de la sucursal». | `casos/CP-38.jpg` | **Aprobado** |
| CP-39 | Reportes filtrados por período y sucursal (nuevo) | Administrador | Manual (navegador) | Nov-2026 a ene-2027, Casa Matriz: 12 turnos-persona, desviación 0,67, 0 % excepciones, 1 reemplazo. | `casos/CP-39.jpg` | **Aprobado** |
| CP-40 | Ruta no permitida para el rol (nuevo) | Coordinador | Manual (navegador) | /empresa → / (Inicio de Casa Matriz). | `casos/CP-40.jpg` | **Aprobado** |
| CP-41 | Desactivar un turno configurado (nuevo) | Administrador | Manual (navegador) | «Cierre extendido QA» Inactivo con opción Activar. | `casos/CP-41.jpg` | **Aprobado** |
| CP-42 | Turno fuera del horario de la sucursal (nuevo) | Administrador | Manual (navegador) | 20:00–23:30 en Maipú (10:00–22:00) marcado y con el aviso «Ojo: queda fuera del horario de la sucursal». | `casos/CP-42.jpg` | **Aprobado** |
| CP-43 | Reactivar un empleado (nuevo) | Administrador | Manual (navegador) | Valentina Activa en Bodega con «Traslados (1)»; la ficha se actualiza ~3 s después del aviso. | `casos/CP-43.jpg` | **Aprobado** |
