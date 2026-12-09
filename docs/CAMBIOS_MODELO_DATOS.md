# Cambios en el modelo de datos · v2 (Sprint 1) y v3 (Sprint 2)

El modelo físico de la semana 4 (versión 1) tenía 5 esquemas y 23 tablas. Al programar `ms-organizacion` y `ms-empleados` encontramos ajustes necesarios, que se aplican como migraciones nuevas sin modificar las anteriores. Así, cualquier ambiente se puede reconstruir en orden con Flyway.

| Migración | Esquema | Cambio | Motivo |
|---|---|---|---|
| `org/V3__mejoras_sprint1.sql` | ORG | FK `EQUIPO.EMPRESA_ID` → `EMPRESA` y FK `COORDINADOR_EQUIPO.EMPRESA_ID` → `EMPRESA` | En v1 la empresa del equipo solo se validaba en la API. Ahora la base también la asegura. |
| | ORG | Columna `VERSION` en `EMPRESA`, `SUCURSAL` y `EQUIPO` | Control de concurrencia optimista (`@Version`). Si dos administradores editan lo mismo a la vez, el segundo recibe 409 y no pisa el cambio del primero. |
| | ORG | `CHECK` del formato del RUT (`76123456-0`) y del correo de contacto | El RUT se guarda normalizado (sin puntos). El dígito verificador lo valida la API. |
| | ORG | Índice único por función `UX_COOEQU_VIGENTE` | Asegura que cada equipo tenga **un solo coordinador vigente** (`VIGENTE_HASTA` nulo). |
| | ORG | Índices `IX_SUC_EMPRESA_ESTADO` y `IX_EQU_EMPRESA_SUCURSAL` | Aceleran las listas de sucursales y equipos que usan las pantallas. |
| `emp/V2__mejoras_sprint1.sql` | EMP | Columna `VERSION` en `EMPLEADO` | Concurrencia optimista al editar fichas. |
| | EMP | `CHECK` del formato del RUT y del correo | Rechaza en la base los datos mal formados (casos CP-21 y CP-22). |
| | EMP | `CHECK` que impide desactivar con una fecha anterior al ingreso a la rotación | Coherencia de fechas para el cálculo de la cuota esperada `e = T × c / Σc`. |
| | EMP | Índices `IX_EMP_EMPRESA_ESTADO`, `IX_EMP_BUSQUEDA` (por `UPPER(APELLIDOS)`) e `IX_OUTEVE_PENDIENTES` | Aceleran la búsqueda de empleados (P04) y el publicador del outbox. |
| `tur/V2__doble_aprobacion_reemplazos.sql` | TUR | `REEMPLAZO` registra **dos decisiones**: `DECISION_ORIGEN` (el coordinador de la sucursal del reemplazante autoriza su salida) y `DECISION_DESTINO` (el coordinador de la sucursal del turno acepta su incorporación). Cada una guarda la ficha y la cuenta de quien decidió, la fecha y el comentario. Columna virtual `TIPO` (`INTERNO` o `ENTRE_SUCURSALES`), estados nuevos `APROBACION_PARCIAL` y `VENCIDO`, `VERSION` e índices para la bandeja de cada coordinador. Reemplaza a `RESUELTO_POR` y `RESUELTO_EN`. | Retroalimentación de la semana 4: un reemplazo entre sucursales requiere la autorización de ambos coordinadores y antes se registraba una sola resolución. |
| `org/V4` y `emp/V3` | ORG y EMP | Datos semilla del ambiente QA | Empresa ficticia con 3 sucursales, 5 equipos y 18 fichas para probar y para la revisión docente. Los RUT son inventados, con dígito verificador válido. |

## Decisiones que se mantienen

- **Sin llaves foráneas entre esquemas.** `EMP.EMPLEADO.SUCURSAL_ID` es una referencia lógica: `ms-empleados` le pregunta a `ms-organizacion` si la sucursal y el equipo existen y están activos antes de guardar.
- **Usuarios de ejecución con mínimo privilegio.** Los servicios se conectan como `ORG_APP` y `EMP_APP`, que solo tienen SELECT, INSERT, UPDATE y DELETE sobre su esquema. Las migraciones las aplica el usuario dueño del esquema.
- **Identidad.** La ficha, el rol, la empresa y la sucursal de cada persona se guardan en Oracle. `EMPLEADO.USUARIO_OID` guarda el identificador de su cuenta en Entra, que se crea por invitación automática al registrarla.

## Doble aprobación de reemplazos (retroalimentación de la semana 4)

Ejemplo: Antonia (Maipú) cubre el turno del sábado de Camila en Centro.

| Decisión | Quién | Qué decide | Columnas |
|---|---|---|---|
| Origen | Coordinador de Maipú, la sucursal de Antonia | Autoriza que Antonia salga de Maipú ese día | `DECISION_ORIGEN`, `ORIGEN_COORDINADOR_ID`, `ORIGEN_DECIDIDO_POR`, `ORIGEN_DECIDIDO_EN`, `ORIGEN_COMENTARIO` |
| Destino | Coordinador de Centro, la sucursal del turno | Acepta que Antonia se incorpore al turno | `DECISION_DESTINO`, `DESTINO_COORDINADOR_ID`, `DESTINO_DECIDIDO_POR`, `DESTINO_DECIDIDO_EN`, `DESTINO_COMENTARIO` |

Un reemplazo **interno** (misma sucursal) solo requiere la decisión de destino. La columna virtual `TIPO` se calcula a partir de las sucursales, así que no se puede contradecir.

```mermaid
stateDiagram-v2
    [*] --> SOLICITADO
    SOLICITADO --> APROBADO: interno · aprueba destino
    SOLICITADO --> APROBACION_PARCIAL: entre sucursales · aprueba el primero (origen o destino)
    APROBACION_PARCIAL --> APROBADO: aprueba el segundo
    SOLICITADO --> RECHAZADO: cualquiera rechaza (motivo obligatorio)
    APROBACION_PARCIAL --> RECHAZADO: el segundo rechaza
    SOLICITADO --> CANCELADO: el solicitante la retira
    APROBACION_PARCIAL --> CANCELADO
    SOLICITADO --> VENCIDO: el turno empieza sin decisión
    APROBACION_PARCIAL --> VENCIDO
    APROBADO --> [*]
    RECHAZADO --> [*]
```

**Qué pasa en cada caso**

- **Aprobación parcial:** el turno sigue asignado al solicitante. Se publica `ReemplazoAprobacionParcial` para avisar a la otra sucursal y al trabajador.
- **Aprobado:** solo en este estado `ms-turnos` actualiza `ASIGNACION_TURNO` (`EMPLEADO_EFECTIVO_ID` y `ESTADO = 'REEMPLAZADO'`), en la misma transacción. Luego publica `ReemplazoAprobado`, que actualiza los reportes de equidad.
- **Rechazado por cualquiera de los dos:** el estado es final. La decisión pendiente ya no se pide y el turno queda con quien lo pidió. Se publica `ReemplazoRechazado` con el motivo y el trabajador puede pedir otro reemplazo.
- **Vencido:** si el turno comienza sin todas las aprobaciones, un proceso programado cierra la solicitud y el turno queda con el solicitante.

**Reglas que asegura la base (CHECK en la misma fila)**

| Restricción | Regla |
|---|---|
| `CK_REEMPLAZO_3` y `CK_REEMPLAZO_4` | Cada decisión se guarda completa: valor, coordinador (ficha y cuenta) y fecha, o queda vacía. |
| `CK_REEMPLAZO_5` | Un rechazo siempre lleva un comentario. |
| `CK_REEMPLAZO_6` | Un reemplazo interno no tiene decisión de origen. |
| `CK_REEMPLAZO_7` | Las dos decisiones las toman personas distintas, y ninguna es el solicitante ni el reemplazante. |
| `CK_REEMPLAZO_8` | El estado coincide con las decisiones. Por ejemplo, un reemplazo entre sucursales no puede quedar `APROBADO` con una sola aprobación. |

Las pruebas están en `db/pruebas/tur_V2_pruebas_doble_aprobacion.sql` y su resultado en `docs/EVIDENCIA_BD_V2.md`.

## v3 · Sprint 2 (semana 6)

Migraciones nuevas para configuración de turnos (F5), feriados (F6), disponibilidad (F7) y la propuesta equitativa (F8). Igual que en v2, no se modifica ninguna migración anterior.

| Migración | Esquema | Cambio | Motivo |
|---|---|---|---|
| `org/V5__feriados_chile.sql` | ORG | Carga los 16 feriados nacionales de 2026, el regional de Arica (7 de junio) y los del primer semestre de 2027, y `org/V6` agrega un día especial de QA (18-12-2026 en Casa Matriz, caso CP-32) | La generación de turnos no depende de una API externa (riesgo R15). Los feriados comunes no tienen empresa y solo cambian con una migración. |
| | ORG | Índice único por función `UX_FERIADO_COMUN` | Deja explícita la regla «un feriado común por fecha, alcance y región». La prueba en Oracle mostró que `UQ_FERIADO_1` ya rechaza el duplicado; el índice queda como respaldo y acelera la consulta de feriados comunes. |
| | ORG | `VERSION` e índices por fecha y por empresa + sucursal | Concurrencia optimista y consulta rápida de un mes. |
| `emp/V4__disponibilidad_sprint2.sql` | EMP | `VERSION` en `DISPONIBILIDAD` e índices por empleado y por empresa + sucursal + fechas | Así consulta ms-asignacion las restricciones de un equipo en un mes. |
| | EMP | Datos de QA: Matías González no puede los viernes 4 y 11 de diciembre | Caso CP-14. |
| `tur/V3__mejoras_sprint2.sql` | TUR | `VERSION` y `FUERA_DE_HORARIO` en `CONFIG_TURNO` | Concurrencia optimista y la marca «Fuera de horario» del caso CP-25, calculada al guardar contra el horario de la sucursal. |
| | TUR | `VERSION_REGISTRO` en `CALENDARIO` | `VERSION` ya era la versión del calendario del mes (1, 2, …); hacía falta otra columna para el bloqueo optimista. |
| | TUR | Índice único por función `UX_CALENDARIO_PUBLICADO` | Solo un calendario PUBLICADO por equipo y mes; al publicar otra versión, la anterior pasa a REEMPLAZADO. |
| | TUR | Índices para Mis turnos (empleado + fecha), para leer un calendario y para el outbox | Consultas frecuentes del Sprint 2. |
| `tur/V4__datos_semilla_qa.sql` | TUR | Turnos tipo de los equipos de QA (viernes tarde, sábado mañana, recepción de lunes, viernes cierre y domingo) | Probar la generación con datos reales de la empresa ficticia. |
| `asg/V2__mejoras_sprint2.sql` | ASG | `PROPUESTA`: `VERSION`, `TURNOS_OMITIDOS`, `CALENDARIO_ID`, `PUBLICADA_EN/POR`, `CHECK` de año y de coherencia al publicar | Bloqueo optimista, mostrar cuántos turnos se omitieron por feriado y enlazar con el calendario creado en ms-turnos. |
| | ASG | Índice único por función `UX_PROPUESTA_VIGENTE` | Una sola propuesta sin publicar (GENERADA o AJUSTADA) por equipo y mes. |
| | ASG | `PROPUESTA_DETALLE.EMPLEADO_ORIGINAL_ID` | Recordar a quién propuso el algoritmo cuando el coordinador cambia a una persona; ms-turnos lo deja en el historial (CP-07). |
| | ASG | Tabla nueva `PROPUESTA_EXCEPCION` (tipos `COBERTURA_INCOMPLETA` y `SOBRE_CUOTA`, con su causa) | En v1 una excepción solo podía marcarse en una fila de detalle, pero un cupo vacío no tiene fila. El plan exige registrar cada excepción con su causa. |

### Semana 8 (Sprint 4)

| Migración | Esquema | Cambio | Motivo |
|---|---|---|---|
| `asg/V3__secuencias_insercion_por_lotes.sql` | ASG | Secuencias `SEQ_PROPUESTA`, `SEQ_PROPUESTA_CUOTA`, `SEQ_PROPUESTA_DETALLE` y `SEQ_PROPUESTA_EXCEPCION` con incremento 50, partiendo sobre el máximo actual + 100, y `SELECT` para `ASG_APP`. Las columnas siguen siendo `IDENTITY BY DEFAULT ON NULL` | Optimización O-8 (defecto D-16): Hibernate reserva 50 identificadores por viaje y guarda la propuesta en lotes de 50 filas en vez de una por una. Aplicada el 09-12-2026 como ADMIN desde Database Actions (`docs/evidencias/s8/O-8_secuencias_ASG_V3.jpg`). |

El script consolidado con todas las migraciones, en orden, está en `db/TurnoJusto_script_completo_v3.sql`.
