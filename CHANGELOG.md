# Notas de versión

Cada sprint se integra en `main`, pasa el CI y queda etiquetado. Las etiquetas son los respaldos del código de cada
avance: `git checkout <etiqueta>` reconstruye exactamente lo que se revisó esa semana.

## v0.5.1 · Sprint 4 · semana 8: correcciones de la campaña de pruebas QA (10-12-2026)

Campaña de pruebas funcionales en el ambiente desplegado (turnojusto.xkcx.cl) con pantallazo por caso. Encontró
cuatro defectos nuevos, registrados y corregidos (detalle en `docs/REGISTRO_DEFECTOS.md`):

- D-20 (Alta, P1): faltaban los 12 feriados del segundo semestre de 2027 → `db/org/V7__feriados_chile_2027_segundo_semestre.sql`.
- D-19 (Media): registrar un empleado tardaba 15,8 s → la invitación de Entra se envía después del commit y fuera
  de la solicitud (`InvitacionCuentas`), con límites de espera en el cliente de Graph.
- D-18 (Baja): los mensajes de error de los formularios no se limpiaban al corregir el campo → `useErroresFormulario`.
- D-21 (Baja): «Cambiar persona» ofrecía a quien aún no ingresaba a la rotación → filtro `puedeEseDia`.

Quedan abiertas y planificadas para el EFT dos fallas de gravedad Baja encontradas el 11-12 con las cuentas de
Coordinador y Empleado: D-22 (la tarjeta «Empleados en rotación» del Coordinador cuenta toda la empresa) y D-23
(grupos de sucursal repetidos en la lista de reemplazantes).

## v0.5.0 · Sprint 4 · semana 8: pruebas, ajustes y optimización (09-12-2026)

**Correcciones**
- D-11 / CP-30: no se acepta como reemplazante a quien registró «no puede», vacaciones, licencia o permiso ese
  día (422 «Reemplazante no disponible» al solicitar y al aprobar); el diálogo ya no ofrece a esas personas.
  Nuevo `GET /api/v1/empleados/disponibilidad/no-disponibles?fecha=` (solo identificadores).
- D-12: política de seguridad de contenido completa en la SPA (ZAP 10038 y 10055).
- D-14 y D-16: ver O-7 y O-8. D-15 (el cPanel corta conexiones *keep-alive* en JMeter) queda abierto con
  mitigación propuesta para el EFT.
- D-13: *Pausar o reanudar QA* recupera los servicios que no pudieron descargar su imagen fuera de la sesión
  del Learner Lab y muestra cuántos contenedores quedaron sanos.

**Optimización** (medida antes y después con el workflow *Rendimiento QA*; detalle en `docs/RENDIMIENTO_S8.md`)
- O-1 SPA: código dividido por pantalla y bibliotecas en archivos propios.
- O-2 API: respuestas JSON comprimidas con gzip.
- O-3 Oracle entre nubes: pool fijo y precalentado, keepalive, 200 filas por viaje, sin revalidar conexiones recientes.
- O-4 y O-5 ms-turnos: caché de la configuración de turnos por equipo y calendario en una sola consulta.
- O-7 API Gateway: 100 solicitudes/s por ruta con ráfaga de 200 (antes 25 y 50), corrige D-14 (429 con 50 usuarios).
- O-8 ms-asignacion: la propuesta se guarda en lotes de 50 filas con secuencias de 50 (`db/asg/V3`), corrige D-16
  (generación de 8,6–9,4 s a ~3,1 s en QA).

**Pruebas**
- CP-12: plan JMeter (`pruebas/jmeter`), workflow *Rendimiento QA* con métricas de CloudWatch, carga autenticada
  desde el navegador (`pruebas/carga`) y RendimientoAsignadorTest (50 personas en 26 ms).
- Registro de defectos con gravedad, impacto y prioridad: `docs/REGISTRO_DEFECTOS.md`.

## v0.4.3 · registro de fichas por el Coordinador (04-12-2026)
- El Coordinador registra y edita las fichas de su sucursal, solo con rol Empleado, como establece el plan de pruebas
  (CP-20 a CP-24). Traslados, desactivaciones y cambios de rol siguen en manos del Administrador (CP-34).
- 7 pruebas JUnit y 3 de Vitest nuevas; la solicitud de Newman pasa a «El Coordinador no registra coordinadores».

## v0.4.2 · trazabilidad de las pruebas (04-12-2026)
Retroalimentación de la semana 6.
- Cada prueba automatizada nombra el caso del plan que cubre (44 pruebas y 14 solicitudes de Newman corregidas).
- Casos nuevos del plan de pruebas: CP-33 (doble aprobación entre sucursales) y CP-34 (permisos por rol).
- `docs/TRAZABILIDAD_PRUEBAS.md`: evidencia, qué falta y estado (Aprobado, Parcial o Pendiente) de los 34 casos.
- Corrección: rechazar un reemplazo sin motivo responde 400 (antes 422), como espera CP-29.

## v0.4.1 · ahorro de créditos en QA (03-12-2026)
- Los microservicios corren en Fargate Spot y se apagan de 23:00 a 08:00 (Application Auto Scaling), en `infra/aws/costos.tf`.
- Un despliegue no vuelve a encender QA de noche; la Regresión QA se omite si QA está apagado.
- Variables `TJ_FARGATE_SPOT` y `TJ_APAGADO_NOCTURNO` para desactivar cada medida sin tocar código.

## v0.4.0 · Sprint 3 · semana 7 (02-12-2026)

**Nuevo**
- Avisos por correo (F11): ms-turnos y ms-empleados publican su outbox en Azure Service Bus; `fn-notificaciones`
  (Azure Functions, Java 21) envía los correos con Azure Communication Services. Consumo idempotente (CP-16).
- Mis turnos para celular (F9, CP-11): tarjetas en 360 px, próximo turno destacado, horas del mes.
- Liberación de turnos en traslados y desactivaciones (CP-09, CP-15): ms-turnos escucha `eventos-empleados`.
- Reasignación de turnos liberados desde *Calendario y propuesta* (`POST /api/v1/calendarios/asignaciones/{id}/reasignar`).
- `POST /api/v1/empleados/contactos` para armar los destinatarios de cada evento.
- Pruebas: Playwright (CP-11), colección Newman de permisos contra QA, OWASP ZAP después de cada despliegue,
  ms-organizacion de 66,5 % a 77,6 % de cobertura.
- Infraestructura: `infra/azure/crear_recursos.sh`, workflows *Despliegue fn-notificaciones*, *Regresión QA* y
  *Pausar o reanudar QA*.

**Cambios**
- Mis turnos y los reportes no consideran los turnos liberados que aún no se reasignan.
- El cuerpo del mensaje de Service Bus es un sobre con `eventoId`, `tipoEvento`, `empresaId` y `datos`.

**Correcciones**
- D-07: la SPA envía `X-Frame-Options: SAMEORIGIN`, `Content-Security-Policy: frame-ancestors 'self'` y
  `Permissions-Policy` (hallazgo de OWASP ZAP en la Regresión QA #2).

## v0.3.0 · adelanto del Sprint 3 (28-11-2026)
- Reemplazos con doble aprobación entre sucursales (F10) y ms-reportes con exportación a Excel (F11).

## v0.2.0-sprint2 · semana 6 (29-11-2026)
- Configuración de turnos, feriados, disponibilidad, generación equitativa, publicación con versiones e historial.

## v0.1.0-sprint1 · semana 5 (22-11-2026)
- Acceso con Entra ID y 3 roles, empresa, sucursales, equipos y empleados; CI/CD a AWS.
