# Cambios desde la semana 3 hasta la semana 9 (punto 10 del formato)

Grupo 2 · TurnoJusto · TSY2201. Este documento registra qué cambió en el proyecto durante las semanas 3 a 9, en qué documento o código queda registrado el cambio y cuál fue su causa. Cada cambio se puede comprobar en el repositorio.

## 1. Plan de pruebas: de 34 a 43 casos

- **Qué cambió:** el plan pasó de 34 casos (CP-01 a CP-34) a 43 (se agregan CP-35 a CP-43). Los nuevos cubren inicio de sesión con Microsoft Entra ID, cierre de sesión, búsqueda de empleados, desactivación de turnos, reportes filtrados, rutas no permitidas por rol, turnos fuera del horario de la sucursal y reactivación de empleados.
- **Causa:** la campaña de pruebas QA en el sistema desplegado (10 y 11 de diciembre) reveló escenarios que el plan no cubría.
- **Dónde queda:** `docs/experiencia1/TSY2201_EXP1_Plan_de_pruebas_TurnoJusto_v7.docx`, sección *Ejecución de pruebas QA en el ambiente desplegado*, y `docs/TRAZABILIDAD_PRUEBAS.md`.

## 2. Arquitectura: ALB interno en lugar de AWS Cloud Map

- **Qué cambió:** el descubrimiento y el balanceo entre microservicios usan un ALB interno de AWS, con un listener por microservicio, en lugar de Cloud Map.
- **Causa:** el Learner Lab de AWS Academy bloquea Cloud Map.
- **Dónde queda:** `docs/AVANCE_SPRINT1.md` (decisión de la semana 3) e `infra/aws/ecs.tf` (recurso `aws_lb.interno`).

## 3. Costos: Fargate Spot y apagado nocturno de QA

- **Qué cambió:** los servicios de ECS usan capacidad Fargate Spot, con una variable `TJ_FARGATE_SPOT` que vuelve a Fargate normal si el laboratorio no lo permite. Además, QA se apaga todas las noches (23:00 a 08:00, hora de Chile) y se puede pausar o reanudar con el workflow *Pausar o reanudar QA*.
- **Causa:** los créditos del Learner Lab son limitados.
- **Dónde queda:** `infra/aws/ecs.tf`, `infra/aws/costos.tf`, `infra/aws/variables.tf` y `.github/workflows/pausar-qa.yml`.

## 4. Modelo de datos: versiones v2 y v3

- **Qué cambió:** el modelo físico de la semana 4 (versión 1, 5 esquemas y 23 tablas) recibió migraciones nuevas, sin modificar las anteriores. Por ejemplo: llaves foráneas que la base de datos asegura (no solo la API), columna `VERSION` para control de concurrencia optimista, restricciones del RUT y un índice único que garantiza un solo coordinador vigente por equipo.
- **Causa:** al programar `ms-organizacion` y `ms-empleados` se encontraron ajustes necesarios.
- **Dónde queda:** `docs/CAMBIOS_MODELO_DATOS.md`, `db/org/` y `db/emp/`.

## 5. Mensajería: outbox e idempotencia

- **Qué cambió:** los eventos de `ms-empleados` se guardan en una tabla outbox (`EMP.OUTBOX_EVENTO`) y se publican en Azure Service Bus. `fn-notificaciones` registra cada evento procesado y descarta las copias.
- **Causa:** evitar pérdida de eventos si falla la publicación, y evitar correos o procesos duplicados si el mismo evento llega dos veces.
- **Dónde queda:** `services/ms-empleados/.../outbox/` (`RegistroEventos`, `CanalServiceBus`, `OutboxEvento`), `services/fn-notificaciones/.../RegistroProcesados.java` y el criterio CP-16.

## 6. Registro de defectos y optimización de rendimiento (semana 8)

- **Qué cambió:** se registraron 23 defectos (D-01 a D-23), cada uno con gravedad, impacto y prueba de regresión. Se aplicaron nueve optimizaciones (O-1 a O-9): división del frontend por pantalla, compresión gzip, pool de conexiones fijo, cachés por equipo, consultas consolidadas, límite del API Gateway de 100 solicitudes por segundo, secuencias de 50 e inserción por lotes, y caché de la propuesta vigente.
- **Causa:** la prueba de carga con 50 usuarios mostró errores (46,9 % en la primera medición) y un p95 de 1.420 ms en la API anónima.
- **Resultado:** el p95 con sesión quedó en 497 ms con 0 % de errores, y el p95 de la API anónima en 634 ms. Ambas cifras cumplen el criterio de CP-12 (menos de 800 ms). Se citan con su etiqueta: la de 497 ms es con sesión y la de 634 ms es anónima.
- **Dónde queda:** `docs/REGISTRO_DEFECTOS.md`, `docs/RENDIMIENTO_S8.md` y `docs/AVANCE_SPRINT4.md`.

## 7. Retroalimentación de la semana 8

| Ajuste | Qué se hizo | Commit o archivo |
|---|---|---|
| D-22: tarjeta «Empleados en rotación» mostraba el total de la empresa | Se corrigió para que cuente solo la sucursal del Coordinador | `c1b2692` |
| D-23: grupos repetidos y número de sucursal en «¿Quién te reemplaza?» | Se corrigió la lista de grupos y se muestra el nombre de la sucursal | `c1b2692` |
| F02: alta de empresa | Se implementó el alta por `POST /api/v1/empresa` (solo Administrador) y el alta completa por el operador de plataforma | `0f16b0a`, `8a7867c`, `eb0f38d` |
| URL de la API | Se declara la URL vigente de QA en el README | `c1b2692` |
| Correo del evento | Al registrar un empleado, `fn-notificaciones` envía el correo de bienvenida de TurnoJusto | `a7a1395` |
| D-15: errores de conexión al descargar la SPA bajo carga | Se acepta como riesgo para la EFT, con mitigación de SPA en CDN | `ab7b394` |

## 8. Lo que no cambió

- El dominio de los usuarios demo (`@CloudeGrupo2.onmicrosoft.com`) se mantiene: es el dominio del tenant de Entra ID.
