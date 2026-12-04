# Avance del Sprint 3 · Semana 7 (30-11 al 06-12-2026)

**Objetivo del sprint:** terminar las 11 funcionalidades del alcance: avisos por correo desde una función serverless
alimentada por eventos, Mis turnos pensada para el celular, y que los turnos de quien se traslada o se desactiva queden
liberados para reasignarlos. Todo integrado y desplegado de forma independiente en la nube, con regresión automática.

**Versión:** `v0.4.0` · **Sistema:** https://turnojusto.xkcx.cl · **Repositorio:** https://github.com/cricamps/turnojusto

## Funcionalidades implementadas en este sprint

| # | Funcionalidad | Qué se puede hacer hoy en el sistema | Componente |
|---|---|---|---|
| F11 | Avisos por correo | Al publicar un calendario, cada persona recibe sus turnos del mes. Al pedir un reemplazo se avisa a quien cubriría y al coordinador que debe decidir (y, entre sucursales, al coordinador de la otra sucursal). También se avisa al aprobar, aprobar parcialmente, rechazar (con el motivo), cancelar o vencer una solicitud, al trasladar o desactivar a una persona y al reasignar un turno. En QA los correos llegan al buzón del equipo con el destinatario original en el asunto. | ms-turnos, ms-empleados, Azure Service Bus, **fn-notificaciones** (Azure Functions), Communication Services Email |
| F9 | Mis turnos para celular | Tarjetas legibles en 360 px: próximo turno destacado con cuántos días faltan, horas del mes, turnos que cubre por un reemplazo y los que cubre otra persona, y el botón **Pedir reemplazo** solo en los turnos propios futuros. | frontend |
| F10 / F3 | Liberación y reasignación de turnos | Al trasladar o desactivar a una persona, ms-empleados publica el evento; ms-turnos lo recibe por Service Bus y libera sus turnos publicados desde esa fecha (y cancela sus solicitudes abiertas). En *Calendario y propuesta* el coordinador ve **Turnos liberados** y los asigna a otra persona del equipo; queda en el historial y la persona recibe un correo. | ms-empleados → Service Bus → ms-turnos, frontend |

Con esto quedan las **11 funcionalidades** del alcance desplegadas (F1 a F8 en los Sprints 1 y 2; F10 y los reportes de F11 adelantados en `v0.3.0`).

## Arquitectura de mensajería

```
ms-turnos ──(outbox)──► Service Bus · tópico eventos-turnos ─────► suscripción fn-notificaciones ─┐
ms-empleados ─(outbox)─► Service Bus · tópico eventos-empleados ─┬► suscripción fn-notificaciones ─┼─► fn-notificaciones ─► Communication Services Email
                                                                 └► suscripción ms-turnos (filtro: EmpleadoTrasladado, EmpleadoDesactivado) ─► libera turnos
```

- **Transactional outbox:** el evento se guarda en la misma transacción que el cambio; un publicador lo envía cada 10 s y reintenta hasta 5 veces.
- **Duplicados:** el `MessageId` es el id del evento; el tópico detecta duplicados (10 min) y `fn-notificaciones` registra cada evento procesado en Table Storage (**CP-16**).
- **Event-carried state transfer:** cada evento trae sus destinatarios (nombre, correo y motivo); la función no consulta a otros servicios.
- **Fallos:** si un correo no se envía, la función lanza el error y Service Bus reintenta; tras 10 entregas el mensaje queda en la cola de mensajes muertos.

## Estado de la arquitectura de microservicios

| Componente | Nube | Despliegue | Estado |
|---|---|---|---|
| SPA React | Hosting HTTPS `turnojusto.xkcx.cl` | Rama `web`, publicada por el pipeline | Operativa |
| API Gateway + autorizador JWT de Entra | AWS | Terraform | Operativo |
| ms-organizacion, ms-empleados, ms-turnos, ms-asignacion, ms-reportes | AWS ECS Fargate (puertos 8081 a 8085 del ALB interno) | Imagen propia en ECR y servicio ECS independiente por microservicio | Operativos |
| Service Bus `sb-turnojusto-qa-*` (Standard) | Azure (East US 2) | `infra/azure/crear_recursos.sh` | Operativo |
| fn-notificaciones (Java 21, plan de consumo) | Azure Functions (East US 2) | Workflow *Despliegue fn-notificaciones* | Operativa |
| Communication Services Email (dominio administrado por Azure) | Azure | Mismo script | Operativo |
| Identidad (IDaaS) | Microsoft Entra ID | App TurnoJusto con 3 roles | Operativa |
| Base de datos | Oracle Autonomous Database (Santiago) | Esquemas ORG, EMP, TUR, ASG y REP en v3 (sin cambios en este sprint) | Operativa |

## Calidad

| Componente | Pruebas | Cobertura de líneas | Cobertura de ramas |
|---|---|---|---|
| ms-organizacion | 58 | 77,6 % (antes 66,5 %) | 63,1 % |
| ms-empleados | 74 | 76,4 % | 65,4 % |
| ms-turnos | 79 | 81,3 % | 68,3 % |
| ms-asignacion | 30 | 80,0 % | 70,1 % |
| ms-reportes | 19 | 89,0 % | 74,3 % |
| fn-notificaciones (nuevo) | 14 | 74,9 % | 69,1 % |
| Frontend | 24 (Vitest) + 2 (Playwright, Pixel 5 · 360 px) | — | — |

- **Caja blanca:** 274 pruebas JUnit 5 con JaCoCo en el CI; todos los componentes sobre 70 % de líneas.
- **Caja gris:** Playwright monta la página real de Mis turnos con datos de QA (CP-11); MockMvc ejercita la cadena de seguridad real con JWT simulados.
- **Caja negra:** colección Newman contra el API Gateway de QA (salud, CP-01, CP-03, CP-13 y CP-34) y escaneo pasivo OWASP ZAP después de cada despliegue (`regresion-qa.yml`).

El detalle está en el [informe de control de calidad](gestion/README.md).

### Retroalimentación de la semana 6: trazabilidad de las pruebas

El docente pidió ordenar la relación entre los casos del plan de pruebas y las pruebas automatizadas (por ejemplo, CP-28 y CP-29
se usaban en pruebas de solicitudes y de doble aprobación) e indicar qué se verificó y con qué evidencia. Se hizo lo siguiente:

- Se revisaron todas las pruebas: **44** cambiaron su identificador para nombrar el caso que realmente cubren, y las 14 solicitudes de
  permisos de la colección Newman también.
- Dos casos nuevos en el plan: **CP-33** (doble aprobación entre sucursales) y **CP-34** (permisos por rol en cada recurso).
- La revisión encontró dos diferencias con el plan y se corrigieron: un rechazo sin motivo respondía 422 y CP-29 espera **400**
  (`RechazoRequest`); y CP-20 a CP-24 los ejecuta el **Coordinador**, pero el sistema solo dejaba registrar fichas al
  Administrador. Ahora el Coordinador registra y edita fichas de su sucursal con rol Empleado (`v0.4.3`).
- [`docs/TRAZABILIDAD_PRUEBAS.md`](TRAZABILIDAD_PRUEBAS.md) muestra, para cada uno de los 34 casos, la prueba que lo cubre, la evidencia
  en QA, qué falta y su estado: 19 **Aprobados**, 14 **Parciales** (por ejemplo CP-28: falta revisar en QA el correo con el motivo) y
  1 **Pendiente** (CP-12, carga con JMeter).

## Documentos actualizados en esta entrega

- [`docs/gestion`](gestion/README.md): informe de gestión del Sprint 3 (plan de gestión de cambios con su registro, verificación del alcance, cronograma con Gantt y tablero Kanban) e informe de control de calidad (caja blanca, gris y negra).
- [`docs/experiencia1`](experiencia1/README.md): los 5 documentos de la Experiencia 1 en versión 5 (el plan de pruebas incluye la matriz de trazabilidad y los casos CP-33 y CP-34).
- [`docs/TRAZABILIDAD_PRUEBAS.md`](TRAZABILIDAD_PRUEBAS.md): matriz de trazabilidad entre el plan de pruebas y la evidencia.
- [`README.md`](../README.md), [`CHANGELOG.md`](../CHANGELOG.md) y [`pruebas/README.md`](../pruebas/README.md).

## Pendiente para el Sprint 4 (semana 8)

Cerrar los casos en Parcial con el recorrido en QA y la evidencia de los buzones, completar CP-30 (excluir a quien registró
«no puede»), pruebas de rendimiento con JMeter (CP-12), contraste final del algoritmo con los datos anonimizados del piloto (CP-05),
usabilidad con el equipo piloto (UAT), afinar la política de seguridad de contenido (CSP) que pide ZAP y el paso a producción.
