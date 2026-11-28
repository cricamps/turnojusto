# Avance del Sprint 2 · Semana 6 (23-11 al 29-11-2026)

**Objetivo del sprint:** que un coordinador configure los turnos de su equipo, registre feriados y días especiales, conozca la disponibilidad de cada persona y obtenga una propuesta mensual equitativa que pueda ajustar y publicar. Todo desplegado como microservicios independientes en la nube.

**Versión:** `v0.2.0-sprint2` · **Sistema:** https://turnojusto.xkcx.cl

## Funcionalidades implementadas y desplegadas

| # | Funcionalidad | Qué se puede hacer hoy en el sistema | Servicio |
|---|---|---|---|
| F5 | Configuración de turnos | En *Configuración de turnos*, crear y editar los turnos de cada equipo: día de la semana, hora de inicio y término, personas requeridas (1 a 20) y vigencia. Si el turno sale del horario de la sucursal se guarda con la marca **Fuera de horario**. No se puede repetir un turno el mismo día y hora con vigencias que se cruzan (409). Un turno que ya se usó en un calendario publicado no se edita: se termina su vigencia y se crea otro, así los meses anteriores conservan su horario. | ms-turnos (nuevo) |
| F6 | Calendario de feriados | En *Feriados*, ver los feriados nacionales de Chile 2026 y del primer semestre de 2027, los regionales de la sucursal y sus días especiales. El Administrador (cualquier sucursal) y el Coordinador (la suya) registran y eliminan días especiales, por ejemplo un inventario. Ninguno de esos días genera turnos en esa sucursal. | ms-organizacion |
| F7 | Disponibilidad | En *Mi disponibilidad* el Empleado registra los días en que no puede y sus vacaciones (desde hoy en adelante). En la ficha de cada persona, pestaña *Disponibilidad*, el Coordinador y el Administrador registran además licencias y permisos. Las restricciones de una persona no se pueden cruzar. | ms-empleados |
| F8 | Generación automática equitativa | En *Calendario y propuesta*, elegir equipo y mes y pulsar **Generar propuesta**. El sistema muestra el calendario propuesto, la tabla de equidad (capacidad *c*, cuota *e = T × c / Σc*, déficit previo, asignados y desviación *d*), los indicadores (T, Σc, desviación máxima, % de excepciones, turnos omitidos por feriado y tiempo de cálculo) y las excepciones con su causa. El coordinador puede **cambiar a una persona** de un turno (el sistema solo acepta a alguien del equipo que esté disponible ese día y recalcula las cuotas) y luego **Publicar**. Cada publicación crea una versión del calendario del mes y queda en el **historial**. | ms-asignacion (nuevo) + ms-turnos |
| F9 (adelanto) | Mis turnos | El Empleado ve sus turnos publicados del mes con el próximo destacado, si cubre un reemplazo y un botón **Pedir reemplazo** en cada turno futuro. La versión para celular se completa en el Sprint 3. | ms-turnos |
| F10 (adelanto del Sprint 3) | Reemplazos con doble aprobación | En *Reemplazos*, cualquier persona pide que un compañero (de su sucursal o de otra) cubra un turno publicado que aún no empieza. El coordinador de la sucursal del turno lo **aprueba** o **rechaza** con motivo; si el reemplazante es de otra sucursal, además su coordinador **autoriza la salida**, en cualquier orden (con una sola aprobación queda *Aprobación parcial* y el turno sigue con quien lo pidió). Al quedar aprobado, el turno pasa a quien lo cubre, queda en el historial del calendario y en *Mis turnos* de ambos. Las solicitudes sin decidir vencen solas cuando empieza el turno. | ms-turnos + ms-empleados (directorio) |
| F11 (adelanto del Sprint 3) | Reportes y exportación a Excel | En *Reportes*, elegir un rango de meses (y sucursal, el Administrador): indicadores consolidados, tabla por sucursal, acumulado por persona (asignados, cubiertos, reemplazos dados y recibidos, cuota *e*, desviación *d* y promedio mensual, en rojo si \|d\| > 1) y totales por mes. **Exportar a Excel** descarga un .xlsx con las hojas Resumen, Personas, Sucursales y Por mes. Un reemplazo suma el turno a quien lo cubrió. | **ms-reportes** (nuevo) |

### Cómo probarlo con los datos de QA

Usuarios de prueba en Microsoft Entra ID (al pulsar *Ingresar con mi cuenta*, Microsoft pide elegir la cuenta; las contraseñas se entregan al docente por un canal privado):

| Cuenta | Persona y rol |
|---|---|
| `coordinador.demo@CloudeGrupo2.onmicrosoft.com` | Carlos Soto Fuentes, Coordinador de Cajas en Casa Matriz |
| `empleado.demo@CloudeGrupo2.onmicrosoft.com` | Valentina Rojas Díaz, Empleada de Cajas en Casa Matriz |

1. Iniciar sesión como el coordinador de prueba.
2. *Configuración de turnos*: el equipo Cajas tiene «Viernes tarde» (17:00–21:00, 2 personas) y «Sábado mañana» (09:00–14:00, 2 personas).
3. *Feriados*, año 2026: el 18-12 es día especial de Casa Matriz y el 25-12 es Navidad.
4. *Calendario y propuesta*, equipo Cajas, diciembre de 2026, **Generar propuesta**: no aparecen el viernes 18 ni el viernes 25; Matías González no queda asignado los viernes 4 y 11 (registró que no puede) y Camila Contreras no tiene turnos desde el 22 (vacaciones).
5. Cambiar a una persona de un turno, publicar y revisar el historial. (El calendario de diciembre de Cajas ya está publicado en QA.)
6. Con la cuenta del empleado, abrir *Mis turnos* y pulsar **Pedir reemplazo** en un turno futuro; elegir a un compañero e indicar el motivo.
7. Con la cuenta del coordinador, abrir *Reemplazos → Por decidir* y **Aprobar** (o **Rechazar** con motivo). Al aprobarse, el turno pasa a quien lo cubre, queda en el historial y aparece en *Mis turnos* de ambos.
8. En *Reportes*, elegir el rango de meses: el reemplazo suma el turno a quien lo cubrió. **Exportar a Excel** descarga el .xlsx.

Verificado en QA el 28-11-2026: Valentina pidió que Benjamín Martínez cubriera su turno del sábado 19-12, Carlos Soto lo aprobó y el reporte de diciembre quedó con Benjamín en 3 turnos cubiertos (+0,33) y Valentina en 2 (−0,67), con la desviación máxima en 0,67.

## El algoritmo de asignación equitativa

Está en `services/ms-asignacion/src/main/java/cl/turnojusto/asignacion/algoritmo` y no depende de Spring ni de la base de datos, para probarlo con casos borde y con datos históricos.

1. **Turnos del mes**: los turnos tipo vigentes de cada día, sin los feriados ni los días especiales de la sucursal.
2. **Capacidad *c***: turnos-fecha en que la persona podía ser asignada (ya ingresó a la rotación, sigue activa y no registró una restricción).
3. **T**: turnos-persona que se pueden cubrir. Si un turno pide más personas de las disponibles, el cupo vacío se registra como excepción `COBERTURA_INCOMPLETA`.
4. **Meta del mes** = *e* + déficit del último mes publicado, así la desviación es acumulada.
5. **Asignación**: los turnos se recorren en orden cronológico y cada cupo va a quien tiene más turnos pendientes respecto de las oportunidades que le quedan en el mes. La rotación de parejas es una preferencia (penaliza 0,10 repetir pareja). Si alguien debe quedar más de 1 turno sobre su meta porque no había otra persona, se registra `SOBRE_CUOTA` con la causa.

**Contraste preliminar (CP-05):** con 6 meses (junio a noviembre de 2026) de un equipo de 6 personas, con ingresos a mitad de período, una desactivación, vacaciones y “no puede”, la desviación máxima fue **0,55 turnos** y no hubo excepciones. El archivo de entrada es un sustituto con la misma forma que los datos del piloto; cuando llegue el archivo anonimizado se reemplaza sin cambiar la prueba (`ContrasteHistoricoTest`).

## Estado de la arquitectura de microservicios

| Componente | Nube | Despliegue | Estado |
|---|---|---|---|
| SPA React | Hosting HTTPS `turnojusto.xkcx.cl` | El pipeline la publica en la rama `web`; el cPanel la descarga cada 5 minutos | Operativa |
| API Gateway (HTTP API + autorizador JWT de Entra) | AWS | Terraform; rutas nuevas `/api/v1/feriados`, `/turnos`, `/calendarios` y `/propuestas` | Operativo |
| ms-organizacion | AWS ECS Fargate (listener 8081) | Imagen propia en ECR, servicio ECS independiente | Operativo |
| ms-empleados | AWS ECS Fargate (listener 8082) | Imagen propia en ECR, servicio ECS independiente | Operativo |
| **ms-turnos** (nuevo) | AWS ECS Fargate (listener 8083) | Imagen propia en ECR, servicio ECS independiente, usuario `TUR_APP` | Operativo |
| **ms-asignacion** (nuevo) | AWS ECS Fargate (listener 8084) | Imagen propia en ECR, servicio ECS independiente, usuario `ASG_APP` | Operativo |
| Descubrimiento y balanceo | ALB interno de AWS, un listener por microservicio | Terraform | Operativo |
| Identidad (IDaaS) | Microsoft Entra ID (Azure) | App TurnoJusto con 3 app roles | Operativa |
| Base de datos | Oracle Autonomous Database (Santiago) | Esquemas ORG, EMP, TUR y ASG en v3 | Operativa |
| **ms-reportes** (nuevo, adelanto del Sprint 3) | AWS ECS Fargate (listener 8085) | Imagen propia en ECR, servicio ECS independiente; arma los reportes en línea con el token del usuario, sin base de datos propia en este incremento | Operativo |
| fn-notificaciones y Service Bus | Azure | Sprint 3 (el outbox ya registra `ReemplazoSolicitado`, `ReemplazoAprobado`, `ReemplazoRechazado` y `ReemplazoVencido`) | Pendiente |

Cada microservicio se construye, publica y despliega por separado, con su `Dockerfile` multietapa (usuario sin privilegios y *health check*), su repositorio en ECR, su definición de tarea, su servicio ECS, su grupo de logs y su usuario de base de datos con solo DML sobre su esquema. La salud de cada uno es pública en `<API>/{organizacion|empleados|turnos|asignacion|reportes}/actuator/health` y su contrato OpenAPI en `<API>/<servicio>/v3/api-docs`.

### Comunicación entre servicios

```
SPA ──► API Gateway ──► ms-asignacion ──► ms-turnos        (turnos tipo; publicar el calendario)
                              │      └──► ms-organizacion  (equipo y feriados de la sucursal)
                              └─────────► ms-empleados     (integrantes y disponibilidad)
        ms-turnos ──► ms-organizacion (horario de la sucursal) y ms-empleados (integrantes y directorio)
SPA ──► API Gateway ──► ms-reportes ──► ms-turnos (turnos publicados y reemplazos aprobados), ms-asignacion (cuotas),
                                        ms-empleados (directorio) y ms-organizacion (sucursales y equipos)
```

Todas las llamadas internas van por el ALB con el token del usuario (*token relay*), timeouts de 3 s y 10 s y un reintento en las lecturas; si un servicio no responde, el usuario recibe un 503 con un mensaje claro. La publicación guarda el evento `TurnoPublicado` en el outbox de ms-turnos en la misma transacción.

## Calidad

| Componente | Pruebas | Cobertura de líneas |
|---|---|---|
| ms-organizacion | 48 | 66,5 % |
| ms-empleados | 63 | 74,0 % |
| ms-turnos | 64 | 80,6 % |
| ms-asignacion | 30 | 79,9 % |
| ms-reportes (nuevo) | 19 | 89,0 % |
| Frontend | 17 (Vitest) | — |

Casos del plan de pruebas cubiertos por pruebas automatizadas en este sprint: **CP-03, CP-04, CP-05 (preliminar), CP-06, CP-07 (parcial), CP-14, CP-15 (parcial), CP-25, CP-26, CP-27 y CP-32**, y con el adelanto del Sprint 3 los de reemplazos **CP-28, CP-29, CP-30 y CP-31**. El nombre de cada prueba comienza con el ID del caso. El estado de los 32 casos está en el plan de pruebas v4 (`docs/experiencia1`).

## Documentos actualizados en esta entrega

Ver [`docs/experiencia1/README.md`](experiencia1/README.md): propuesta y plan de trabajo, plan de pruebas, plan de riesgos, plan de calidad y plan de comunicaciones en su versión 4, más [`CAMBIOS_MODELO_DATOS.md`](CAMBIOS_MODELO_DATOS.md) (modelo v3) y el script `db/TurnoJusto_script_completo_v3.sql`.

## Pendiente para el Sprint 3

Reemplazos (F10) y reportes con exportación a Excel (F11) ya se adelantaron y están en QA (versión `v0.3.0`). Quedan las notificaciones por correo con Azure Functions y Service Bus (y con ellas el modelo de lectura REP de ms-reportes alimentado por eventos), Mis turnos para celular, la colección Newman de permisos contra QA y subir la cobertura de ms-organizacion sobre 70 %.
