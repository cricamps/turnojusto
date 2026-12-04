# Notas de versión

Cada sprint se integra en `main`, pasa el CI y queda etiquetado. Las etiquetas son los respaldos del código de cada
avance: `git checkout <etiqueta>` reconstruye exactamente lo que se revisó esa semana.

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
