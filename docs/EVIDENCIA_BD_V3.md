# Evidencia · Script de base de datos v3 aplicado en Oracle (Sprint 2)

- **Base de datos:** TurnoJusto (`turnojustogrupo02`), Oracle Autonomous Database 19c, Siempre gratis, región Chile Central (Santiago).
- **Fecha:** 26-11-2026.
- **Qué se ejecutó:** `org/V5__feriados_chile.sql`, `org/V6__datos_semilla_qa_sprint2.sql`, `emp/V4__disponibilidad_sprint2.sql`, `tur/V3__mejoras_sprint2.sql`, `tur/V4__datos_semilla_qa.sql` y `asg/V2__mejoras_sprint2.sql`, en ese orden, como ADMIN desde Database Actions con `ALTER SESSION SET CURRENT_SCHEMA`.
- **Resultado:** 84 sentencias ejecutadas, **0 errores**.

## Datos cargados

| Tabla | Filas |
|---|---|
| ORG.FERIADO | 23 (21 nacionales de 2026 y 2027, 1 regional y 1 día especial de QA) |
| EMP.DISPONIBILIDAD | 3 (vacaciones de Camila Contreras y los dos «no puede» de Matías González) |
| TUR.CONFIG_TURNO | 5 turnos tipo (1 marcado fuera de horario) |
| ASG.PROPUESTA_EXCEPCION | tabla nueva, vacía |

## Pruebas de las restricciones nuevas

Cada caso se ejecutó con `ROLLBACK`, así que la base quedó sin datos de prueba (0 calendarios y 0 propuestas al terminar).

| Caso | Esperado | Obtenido |
|---|---|---|
| Feriado nacional repetido (25-12-2026) | Rechazo | ORA-00001 `ORG.UQ_FERIADO_1` ✔ |
| Dos calendarios PUBLICADO del mismo equipo y mes | Rechazo | ORA-00001 `TUR.UX_CALENDARIO_PUBLICADO` ✔ |
| Versión 1 REEMPLAZADA y versión 2 PUBLICADA (control) | Aceptado | OK ✔ |
| Dos propuestas vigentes (GENERADA y AJUSTADA) del mismo mes | Rechazo | ORA-00001 `ASG.UX_PROPUESTA_VIGENTE` ✔ |
| Una propuesta DESCARTADA y otra GENERADA del mismo mes (control) | Aceptado | OK ✔ |
| Propuesta PUBLICADA sin calendario | Rechazo | ORA-02290 `ASG.CK_PROPUESTA_4` ✔ |
| Excepción SOBRE_CUOTA sin persona | Rechazo | ORA-02290 `ASG.CK_PROPUESTA_EXCEPCION_3` ✔ |
| Turno con 21 personas (CP-26) | Rechazo | ORA-02290 `TUR.CK_CONFIG_TURNO_4` ✔ |
| Turno repetido el mismo día, hora y vigencia (CP-27) | Rechazo | ORA-00001 `TUR.UQ_CONFIG_TURNO_1` ✔ |
| Turno válido (control, identidad después de 5005) | Aceptado | OK ✔ |

## Conexión de los microservicios nuevos

`ms-turnos` se conecta como `TUR_APP` y `ms-asignacion` como `ASG_APP`, igual que los servicios del Sprint 1: TLS en el puerto 1521, solo permisos DML sobre su propio esquema y contraseña en GitHub Secrets y AWS Secrets Manager (`turnojusto/qa/db/tur_app` y `turnojusto/qa/db/asg_app`).
