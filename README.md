# TurnoJusto

Plataforma cloud native para la **gestión de empleados y turnos rotativos equitativos** en empresas con una o más sucursales.

Proyecto de la asignatura **Taller Aplicado de Software (TSY2201)**, Duoc UC · Grupo 2: Cynthia Torres y Cristobal Camps · Docente: Alonso Esteban Castillo Pizarro.

> **Sistema en línea:** https://turnojusto.xkcx.cl · **API (QA, vigente):** https://0omhkyiitf.execute-api.us-east-1.amazonaws.com (Amazon API Gateway, `turnojusto-qa`; la misma URL usan `regresion-qa.yml` y la colección de Postman)
>
> **Estado: Sprint 4 (semana 8) · versión `v0.5.0`.** Las 11 funcionalidades están desplegadas: cinco microservicios en AWS ECS Fargate, la función `fn-notificaciones` en Azure Functions con Azure Service Bus, y el frontend en turnojusto.xkcx.cl. En la semana 8 se probó, corrigió y optimizó el sistema: [docs/AVANCE_SPRINT4.md](docs/AVANCE_SPRINT4.md) resume pruebas, fallas, correcciones y arquitectura; [docs/RENDIMIENTO_S8.md](docs/RENDIMIENTO_S8.md) tiene las mediciones antes y después (p95 de 497 ms y 0 % de errores con 50 usuarios con sesión) y [docs/REGISTRO_DEFECTOS.md](docs/REGISTRO_DEFECTOS.md) cada falla con su gravedad, impacto y prueba de regresión (sprints anteriores: [1](docs/AVANCE_SPRINT1.md), [2](docs/AVANCE_SPRINT2.md) y [3](docs/AVANCE_SPRINT3.md)). El informe de la semana está en [docs/gestion](docs/gestion/README.md) y los documentos de la Experiencia 1 actualizados (versión 6) en [docs/experiencia1](docs/experiencia1/README.md). La relación entre cada caso del plan de pruebas y su evidencia está en [docs/TRAZABILIDAD_PRUEBAS.md](docs/TRAZABILIDAD_PRUEBAS.md).

---

## Arquitectura multinube

```
                     ┌────────────────────────── Microsoft Azure ─────────────────────────┐
                     │  Microsoft Entra (IDaaS): login OIDC + PKCE, MFA, tokens JWT v2    │
                     │  Microsoft Graph: invitación automática de las cuentas nuevas      │
                     │  Service Bus: tópicos eventos-turnos y eventos-empleados  ◄── outbox│
                     │  Functions: fn-notificaciones ──► Communication Services Email     │
                     └──────────────▲───────────────────────────────▲────────────────────┘
                                    │ token                         │ invitación
┌──────────────────────────── Amazon Web Services ──────────────────┼───────────────────────┐
│                                                                    │                       │
│  SPA React (MSAL) ── https://turnojusto.xkcx.cl (rama web del repo, publicada por el CI)  │
│        │ HTTPS + Bearer JWT                                        │                       │
│        ▼                                                           │                       │
│  API Gateway (HTTP API) ── autorizador JWT de Entra ── VPC Link    │                       │
│        │   ALB interno (:8081 organización · :8082 empleados · :8083 turnos · :8084 asignación · :8085 reportes)
│        ├──► ECS Fargate · ms-organizacion ◄──── REST ────► ECS Fargate · ms-empleados      │
│        │       (empresa, sucursales, equipos, feriados)  (fichas, traslados, disponibilidad)│
│        ├──► ECS Fargate · ms-turnos      (turnos tipo, calendarios, Mis turnos, reemplazos) │
│        ├──► ECS Fargate · ms-asignacion  (algoritmo equitativo: propuesta editable)        │
│        └──► ECS Fargate · ms-reportes    (equidad por persona y sucursal; Excel)           │
│  ECR (imágenes) · Secrets Manager (claves) · CloudWatch Logs                               │
└────────────────┬───────────────────────────────────────────────────┬───────────────────────┘
                 │ TLS 1.2 (JDBC)                                    │
┌────────────────▼──────────── Oracle Cloud Infrastructure ──────────▼───────────────────────┐
│  Autonomous Database (Always Free, Santiago) · un esquema por microservicio:                │
│  ORG · EMP · TUR · ASG · REP  (usuario dueño para Flyway + usuario <ESQ>_APP con solo DML)  │
└────────────────────────────────────────────────────────────────────────────────────────────┘
```

| Patrón | Cómo se aplica |
|---|---|
| Microservicios + base de datos por servicio | `ms-organizacion` es dueño de ORG, `ms-empleados` de EMP, `ms-turnos` de TUR y `ms-asignacion` de ASG. No hay llaves foráneas entre esquemas. |
| API Gateway | Un solo punto de entrada valida el JWT (emisor, audiencia y vigencia) antes de enrutar. |
| Descubrimiento de servicios | Un ALB interno tiene un listener por microservicio (8081 a 8085). API Gateway llega a él por el VPC Link y los servicios se llaman entre sí por su DNS interno. Reemplaza a AWS Cloud Map, que el Learner Lab bloquea. |
| Token relay | Un servicio reenvía el token del usuario al llamar a otro, para que cada uno aplique sus propias reglas. |
| Outbox + mensajería | Los eventos (`EmpleadoTrasladado`, `TurnoPublicado`, `ReemplazoAprobado`, etc.) se guardan en la misma transacción que el cambio y un publicador los envía a Azure Service Bus (tópicos `eventos-turnos` y `eventos-empleados`) con el id del evento como `MessageId` (detección de duplicados). |
| Consumo idempotente | `fn-notificaciones` registra cada evento procesado en Azure Table Storage y descarta las copias (CP-16); ms-turnos libera turnos con una operación que no cambia nada si se repite. |
| Event-carried state transfer | Cada evento lleva sus destinatarios (nombre, correo y motivo), así la función no consulta a otros servicios. |
| Serverless (FaaS) | `fn-notificaciones` es una Azure Function en Java 21 con disparador de Service Bus: escala a cero y solo cobra por ejecución. |
| Resiliencia | Las llamadas internas usan timeouts (3 s y 10 s) y un reintento en las lecturas; si un servicio no responde se informa un 503 claro. |
| Multiempresa | Cada consulta se filtra por `EMPRESA_ID`. El Coordinador solo ve su sucursal (y registra o edita ahí fichas con rol Empleado) y el Empleado solo su propia ficha. |
| IDaaS | Entra autentica a la persona. Su ficha, su rol y su empresa se guardan en Oracle (`EMP.EMPLEADO`). |

## Estructura del repositorio

```
turnojusto/
├── services/
│   ├── ms-organizacion/   Java 21 · Spring Boot 4 · empresa, sucursales, equipos y feriados (F2, F4, F6)
│   ├── ms-empleados/      Java 21 · Spring Boot 4 · fichas, traslados, disponibilidad y contexto (F1, F3, F7)
│   ├── ms-turnos/         Java 21 · Spring Boot 4 · turnos, calendarios, historial y reemplazos (F5, F9, F10)
│   ├── ms-asignacion/     Java 21 · Spring Boot 4 · algoritmo de asignación equitativa (F8)
│   ├── ms-reportes/       Java 21 · Spring Boot 4 · Apache POI · reportes de equidad y Excel (F11)
│   └── fn-notificaciones/ Java 21 · Azure Functions · Service Bus · Communication Services Email (F11)
├── frontend/              React 19 · TypeScript · Vite · MUI · TanStack Query · MSAL (pantallas por rol)
├── db/                    Migraciones Flyway por esquema (V1 de la semana 4 + mejoras v2 + semilla QA)
├── infra/aws/             Terraform: ECR, ECS Fargate, ALB interno, API Gateway, VPC Link y Secrets Manager
├── infra/azure/           crear_recursos.sh: Service Bus, Function App y Communication Services Email (idempotente)
├── pruebas/               Colección Newman de permisos contra QA y reglas de OWASP ZAP
├── docs/                  Avance de cada sprint, gestión del Sprint 3, mockups y documentos de la Experiencia 1 (v5)
└── .github/workflows/     CI (build, pruebas y cobertura) y despliegue continuo a QA
```

Cada carpeta `services/*` es un proyecto independiente, con su propio `pom.xml` y `Dockerfile`, y se construye y despliega por separado.

## Funcionalidades

| # | Funcionalidad | Estado |
|---|---|---|
| F1 | Acceso seguro con Entra, roles y aislamiento por empresa y sucursal | Implementada |
| F2 | Datos de la empresa y registro de sucursales (dirección, comuna, región y horario) | Implementada |
| F3 | Gestión de empleados: ficha, búsqueda con filtros, traslados con historial, desactivación y reactivación | Implementada |
| F4 | Equipos por sucursal y asignación de coordinador con historial | Implementada |
| F5 | Configuración de turnos por equipo (día, horario, personas y vigencia) | Implementada (Sprint 2) |
| F6 | Feriados nacionales y regionales de Chile y días especiales por sucursal | Implementada (Sprint 2) |
| F7 | Disponibilidad: no puede, vacaciones, licencias y permisos | Implementada (Sprint 2) |
| F8 | Generación automática equitativa, edición antes de publicar, versiones e historial | Implementada (Sprint 2) |
| F9 | Mis turnos, pensada para el celular (360 px) | Implementada (Sprint 3) |
| F10 | Reemplazos con doble aprobación; liberación y reasignación de turnos en traslados y desactivaciones | Implementada (Sprint 3) |
| F11 | Avisos por correo, reportes de equidad y exportación a Excel | Implementada (Sprint 3) |

## API

| Servicio | Recurso | Operaciones |
|---|---|---|
| ms-organizacion | `/api/v1/empresa` | `GET`, `PUT` |
| | `/api/v1/regiones` | `GET` |
| | `/api/v1/sucursales` | `GET`, `POST`, `GET/PUT /{id}`, `POST /{id}/activar` y `POST /{id}/desactivar` |
| | `/api/v1/equipos` | `GET`, `POST`, `GET/PUT /{id}`, `PUT /{id}/coordinador`, `GET /{id}/coordinadores`, `POST /{id}/activar` y `POST /{id}/desactivar` |
| ms-empleados | `/api/v1/empleados` | `GET` (búsqueda paginada), `POST`, `GET /me`, `GET /resumen`, `GET/PUT /{id}` |
| | `/api/v1/empleados/{id}/traslados` | `GET`, `POST` |
| | `/api/v1/empleados/{id}/desactivar` y `/{id}/reactivar` | `POST` |
| | `/api/v1/empleados/{id}/disponibilidad` | `GET`, `POST`, `DELETE /{restriccionId}` |
| | `/api/v1/empleados/disponibilidad?equipoId&desde&hasta` | `GET` (restricciones de un equipo) |
| | `/api/v1/empleados/directorio` | `GET` (nombre, sucursal y equipo de las personas activas; todos los roles) |
| | `/api/v1/empleados/contactos` | `POST` (correo de las personas de un evento y de los coordinadores de sus sucursales; lo usa ms-turnos) |
| ms-organizacion | `/api/v1/feriados?sucursalId&desde&hasta` | `GET`, `POST` (día especial), `DELETE /{id}` |
| ms-turnos | `/api/v1/turnos/config` | `GET`, `POST`, `PUT /{id}`, `POST /{id}/finalizar`, `/{id}/activar` y `/{id}/desactivar` |
| | `/api/v1/calendarios` | `GET ?equipoId&anio&mes`, `POST` (publicar), `GET /historial`, `GET /mis-turnos`, `GET /publicados?desde&hasta`, `POST /asignaciones/{id}/reasignar` |
| | `/api/v1/reemplazos` | `POST` (pedir), `GET ?bandeja`, `GET /{id}`, `POST /{id}/aprobar`, `/{id}/rechazar` y `/{id}/cancelar`, `GET /aprobados?desde&hasta` |
| ms-reportes | `/api/v1/reportes/equidad` | `GET ?desde&hasta&sucursalId` (JSON) y `GET /excel` (.xlsx) |
| ms-asignacion | `/api/v1/propuestas` | `POST` (generar), `GET ?equipoId&anio&mes`, `GET /{id}`, `PUT /{id}/detalles/{detalleId}`, `POST /{id}/publicar`, `POST /{id}/descartar` |

El contrato OpenAPI 3 de cada servicio se publica en `<API>/{organizacion|empleados|turnos|asignacion|reportes}/v3/api-docs`. Los errores siguen el formato RFC 9457 (`application/problem+json`) y traen el mensaje en español.

## Base de datos

- `db/V0__usuarios_por_servicio.sql`: usuarios por servicio. Se ejecuta como ADMIN.
- `db/org/V1`, `db/emp/V1`, …: modelo físico de la semana 4, con 5 esquemas y 23 tablas.
- `db/org/V3__mejoras_sprint1.sql` y `db/emp/V2__mejoras_sprint1.sql`: **mejoras del modelo (v2)**. El detalle está en [docs/CAMBIOS_MODELO_DATOS.md](docs/CAMBIOS_MODELO_DATOS.md).
- `db/org/V4__datos_semilla_qa.sql` y `db/emp/V3__datos_semilla_qa.sql`: datos ficticios para QA: empresa *Comercial Los Andes SpA*, 3 sucursales, 5 equipos y 18 fichas.
- **Modelo v3 (Sprint 2):** `org/V5` (feriados de Chile), `org/V6`, `emp/V4` (disponibilidad), `tur/V3`, `tur/V4` y `asg/V2` (excepciones de la propuesta). Detalle en [docs/CAMBIOS_MODELO_DATOS.md](docs/CAMBIOS_MODELO_DATOS.md).
- `db/TurnoJusto_script_completo_v3.sql`: todas las migraciones en un solo script, en orden.

## Integración y despliegue continuo

| Workflow | Cuándo corre | Qué hace |
|---|---|---|
| `CI` | En cada push y pull request | Corre `mvn verify` en cada microservicio (pruebas JUnit 5 + Mockito y cobertura JaCoCo), luego Vitest y el build del frontend, y al final `terraform validate`. |
| `Despliegue QA` | En cada push a `main`, o de forma manual | Aplica Terraform, construye y publica las imágenes en ECR con el SHA del commit, actualiza ECS y publica la SPA en la rama `web`, que el cPanel de turnojusto.xkcx.cl descarga cada 5 minutos. |
| `Despliegue fn-notificaciones` | En cada push a `main` que cambia la función | Compila y prueba la función, guarda el paquete y, con `AZURE_CREDENTIALS`, la publica en la Function App (Flex Consumption). |
| `Regresión QA` | Al terminar *Despliegue QA* y los días hábiles | Corre la colección Newman de permisos y salud contra QA y el escaneo pasivo de OWASP ZAP. Si QA está apagado, se omite. |
| `Pausar o reanudar QA` | Manual | Baja los 5 microservicios a 0 contenedores o los vuelve a 1. |

### Configuración del repositorio (Settings → Secrets and variables → Actions)

| Tipo | Nombre | Valor |
|---|---|---|
| Secreto | `AWS_CREDENCIALES` | Bloque `[default]` de *AWS Details → AWS CLI* del Learner Lab. Hay que renovarlo en cada sesión del lab. |
| Secreto | `TJ_DB_CLAVE_ORG` / `TJ_DB_CLAVE_EMP` / `TJ_DB_CLAVE_TUR` / `TJ_DB_CLAVE_ASG` | Contraseñas de `ORG_APP`, `EMP_APP`, `TUR_APP` y `ASG_APP` en Oracle. |
| Secreto | `ENTRA_SECRETO` | Secreto de cliente de la app TurnoJusto en Entra (Microsoft Graph). |
| Secreto | `TJ_SERVICEBUS_CONEXION` | Conexión de Service Bus de la política `turnojusto-servicios` (la deja `infra/azure/crear_recursos.sh`). |
| Secreto (opcional) | `AZURE_CREDENTIALS` | Principal de servicio con rol Contributor sobre `rg-turnojusto-qa`. Sin él, la función se publica desde Cloud Shell con `infra/azure/desplegar_funcion.sh`. |
| Variable | `AZURE_FUNCTIONAPP_NAME` | Nombre de la Function App de QA. |
| Secreto y variable | `QA_CLAVE_EMPLEADO`, `QA_CLAVE_COORDINADOR`, `QA_USUARIO_EMPLEADO`, `QA_USUARIO_COORDINADOR` | Cuentas demo para la colección Newman (opcional). |
| Variable | `TJ_DB_URL` | URL JDBC TLS de la Autonomous Database. |
| Variable | `ENTRA_TENANT_ID`, `ENTRA_CLIENT_ID`, `ENTRA_SCOPE` | Datos del registro de la app en Entra. |
| Variable (opcional) | `TJ_FARGATE_SPOT`, `TJ_APAGADO_NOCTURNO` | `true` por defecto. Con `false` se vuelve a Fargate normal o se desactiva el apagado nocturno (ver *Ahorro de créditos*). |

> En AWS Academy los contenedores de ECS se detienen al terminar la sesión del Learner Lab y vuelven a iniciarse en la sesión siguiente. Para revisar el sistema hay que iniciar el lab y, si las credenciales cambiaron, actualizar `AWS_CREDENCIALES` y volver a ejecutar *Despliegue QA*.

## Desarrollo local

```bash
# Microservicios (requiere Java 21 y Maven)
cd services/ms-empleados && mvn verify
# Frontend
cd frontend && cp .env.example .env.local && npm install && npm run dev
```

## Equipo y metodología

Usamos Scrum con sprints semanales. Cristobal Camps es líder técnico y Scrum Master, y Cynthia Torres es Product Owner y líder de calidad. Cada sprint se integra en `main`, pasa el CI y queda etiquetado (`v0.1.0-sprint1`, …).

## Ajustes por las restricciones de AWS Academy Learner Lab

La política de la organización (SCP) del Learner Lab deniega tres piezas del diseño de la semana 4. Se reemplazaron sin cambiar la arquitectura de microservicios:

| Diseño original | Error en el Learner Lab | Reemplazo |
|---|---|---|
| AWS Cloud Map (`turnojusto.local`) | `servicediscovery:CreatePrivateDnsNamespace` no autorizado | ALB interno con un listener y un grupo de destino por microservicio |
| S3 + CloudFront para la SPA | `s3:GetBucketObjectLockConfiguration` y `cloudfront:CreateOriginAccessControl` con *explicit deny* | Hosting HTTPS en `turnojusto.xkcx.cl` (cPanel) alimentado por la rama `web` |
| VPC Link en todas las subredes | La zona `use1-az3` no admite VPC Link | Las subredes se filtran por AZ ID (`zonas_permitidas`) |

## Ahorro de créditos de AWS Academy

El Learner Lab tiene un presupuesto fijo de US$ 50. Con los 5 contenedores encendidos todo el día el gasto era de
unos US$ 4,3 diarios (Fargate ~3,0, IP públicas ~0,6, ALB ~0,55, el resto ~0,15). `infra/aws/costos.tf` lo reduce sin
cambiar la arquitectura:

| Medida | Cómo | Efecto estimado |
|---|---|---|
| Fargate Spot | Estrategia de capacidad `FARGATE_SPOT` en los servicios de ECS | Cómputo hasta 70 % más barato; si AWS reclama la capacidad, ECS levanta otro contenedor |
| Apagado nocturno | Acciones programadas de Application Auto Scaling: 0 contenedores a las 23:00 y 1 a las 08:00 (hora de Chile) | Sin cómputo ni IP públicas 9 horas al día |
| Pausa manual | Workflow *Pausar o reanudar QA* | Solo queda el costo fijo (~US$ 0,7 al día) |

Con las dos primeras el gasto baja a unos US$ 1,6 al día. Un despliegue no vuelve a encender QA de noche
(`ignore_changes = [desired_count]`): la versión nueva arranca con el próximo encendido. Para revisar fuera de
horario, ejecutar *Pausar o reanudar QA → reanudar* (unos 3 minutos). El balanceador interno se mantiene porque Cloud
Map, la alternativa sin costo fijo, está bloqueado en el lab.
