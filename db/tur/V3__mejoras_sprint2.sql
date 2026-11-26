-- =====================================================================
-- TurnoJusto · Esquema TUR · ms-turnos
-- V3 · Mejoras al modelo detectadas al programar el Sprint 2 (Semana 6)
-- Se ejecuta conectado como el usuario dueño TUR (Flyway).
-- =====================================================================
-- Cambios respecto de V1 y V2:
--   1. VERSION en CONFIG_TURNO y CALENDARIO para control de concurrencia optimista.
--   2. Solo puede haber un calendario PUBLICADO por equipo y mes: al publicar una
--      nueva versión, la anterior pasa a REEMPLAZADO en la misma transacción.
--   3. Índices para "Mis turnos" (empleado + fecha), para leer un calendario y para
--      el publicador del outbox.
--   4. La configuración de un turno guarda si queda fuera del horario de la
--      sucursal (CP-25), calculado al guardar contra el horario de ms-organizacion.
-- =====================================================================

ALTER TABLE CONFIG_TURNO ADD (
    VERSION          NUMBER(10) DEFAULT 0 NOT NULL,
    FUERA_DE_HORARIO NUMBER(1) DEFAULT 0 NOT NULL,
    CONSTRAINT CK_CONFIG_TURNO_8 CHECK (FUERA_DE_HORARIO IN (0,1))
);
COMMENT ON COLUMN CONFIG_TURNO.VERSION IS 'Versión del registro para bloqueo optimista';
COMMENT ON COLUMN CONFIG_TURNO.FUERA_DE_HORARIO IS '1 si el turno empieza antes de la apertura o termina después del cierre de la sucursal';

ALTER TABLE CALENDARIO ADD (VERSION_REGISTRO NUMBER(10) DEFAULT 0 NOT NULL);
COMMENT ON COLUMN CALENDARIO.VERSION_REGISTRO IS 'Versión del registro para bloqueo optimista (VERSION es la versión del calendario del mes)';

CREATE UNIQUE INDEX UX_CALENDARIO_PUBLICADO ON CALENDARIO (
    CASE WHEN ESTADO = 'PUBLICADO' THEN EQUIPO_ID END,
    CASE WHEN ESTADO = 'PUBLICADO' THEN ANIO END,
    CASE WHEN ESTADO = 'PUBLICADO' THEN MES END);

CREATE INDEX IX_ASITUR_EMPLEADO_FECHA ON ASIGNACION_TURNO (EMPLEADO_ID, FECHA);
CREATE INDEX IX_ASITUR_CALENDARIO_ID ON ASIGNACION_TURNO (CALENDARIO_ID);
CREATE INDEX IX_CAL_EQUIPO_PERIODO ON CALENDARIO (EQUIPO_ID, ANIO, MES, ESTADO);
CREATE INDEX IX_CONTUR_EQUIPO_ID ON CONFIG_TURNO (EQUIPO_ID, ACTIVO);
CREATE INDEX IX_OUTEVE_PENDIENTES ON OUTBOX_EVENTO (ESTADO, CREADO_EN);
