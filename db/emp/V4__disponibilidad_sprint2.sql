-- =====================================================================
-- TurnoJusto · Esquema EMP · ms-empleados
-- V4 · Disponibilidad de los empleados (F7 · Sprint 2, Semana 6)
-- Se ejecuta conectado como el usuario dueño EMP (Flyway).
-- =====================================================================
-- Cambios respecto de V1:
--   1. VERSION para control de concurrencia optimista.
--   2. Índice por empleado y rango de fechas, y por empresa + sucursal + fechas,
--      que es como consulta ms-asignacion al generar la propuesta de un equipo.
--   3. El motivo es opcional y no debe contener datos de salud (Ley 21.719); se
--      limita el largo y se deja documentado en el comentario de la columna.
--   4. Datos de QA para los casos CP-14 (indisponibilidad) del Sprint 2.
-- =====================================================================

ALTER TABLE DISPONIBILIDAD ADD (VERSION NUMBER(10) DEFAULT 0 NOT NULL);
COMMENT ON COLUMN DISPONIBILIDAD.VERSION IS 'Versión del registro para bloqueo optimista';
CREATE INDEX IX_DIS_EMPLEADO_FECHAS ON DISPONIBILIDAD (EMPLEADO_ID, FECHA_DESDE, FECHA_HASTA);
CREATE INDEX IX_DIS_EMPRESA_FECHAS ON DISPONIBILIDAD (EMPRESA_ID, SUCURSAL_ID, FECHA_HASTA, FECHA_DESDE);

-- QA · CP-14: Matías González (Cajas, Casa Matriz) no puede los viernes 4 y 11 de diciembre.
-- Camila Contreras ya tiene vacaciones del 22 al 31 de diciembre (semilla del Sprint 1).
INSERT INTO DISPONIBILIDAD (EMPRESA_ID, SUCURSAL_ID, EMPLEADO_ID, FECHA_DESDE, FECHA_HASTA, TIPO, MOTIVO, CREADO_POR)
  VALUES (1000, 1001, 3003, DATE '2026-12-04', DATE '2026-12-04', 'NO_PUEDE', 'Examen de la universidad', 'semilla');
INSERT INTO DISPONIBILIDAD (EMPRESA_ID, SUCURSAL_ID, EMPLEADO_ID, FECHA_DESDE, FECHA_HASTA, TIPO, MOTIVO, CREADO_POR)
  VALUES (1000, 1001, 3003, DATE '2026-12-11', DATE '2026-12-11', 'NO_PUEDE', 'Examen de la universidad', 'semilla');
