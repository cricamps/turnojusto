-- =====================================================================
-- TurnoJusto · Esquema ASG · V3 · Secuencias para inserción por lotes (Semana 8, O-8 / D-16)
-- Taller Aplicado de Software (TSY2201) · Cynthia Torres / Cristobal Camps
-- =====================================================================
-- Motivo: con GENERATED ... AS IDENTITY, Hibernate debe insertar fila por fila para conocer cada
-- identificador; ms-asignacion (AWS, Virginia) y la base (Oracle Cloud, Santiago) están a ~60 ms
-- por viaje, y una propuesta de un mes son cientos de filas. Con una secuencia que avanza de 50
-- en 50, Hibernate reserva 50 identificadores por viaje y envía las filas en lotes (jdbc.batch_size).
--
-- Las columnas siguen siendo IDENTITY «BY DEFAULT ON NULL»: aceptan el valor que envía la aplicación
-- y siguen generando uno si llega nulo (cargas manuales). Cada secuencia parte sobre el máximo actual
-- más 100, para que el primer bloque reservado (valor − 49 … valor) nunca choque con filas existentes.
--
-- Se ejecuta como ADMIN desde Database Actions con ALTER SESSION SET CURRENT_SCHEMA = ASG,
-- ANTES de desplegar la versión de ms-asignacion que usa las secuencias.

ALTER SESSION SET CURRENT_SCHEMA = ASG;

DECLARE
    PROCEDURE crear(p_secuencia VARCHAR2, p_tabla VARCHAR2, p_columna VARCHAR2) IS
        v_inicio NUMBER;
    BEGIN
        EXECUTE IMMEDIATE 'SELECT NVL(MAX(' || p_columna || '), 0) + 100 FROM ASG.' || p_tabla INTO v_inicio;
        EXECUTE IMMEDIATE 'CREATE SEQUENCE ASG.' || p_secuencia || ' START WITH ' || v_inicio
            || ' INCREMENT BY 50 MINVALUE 1 NOCYCLE CACHE 20';
        EXECUTE IMMEDIATE 'GRANT SELECT ON ASG.' || p_secuencia || ' TO ASG_APP';
    END;
BEGIN
    crear('SEQ_PROPUESTA',           'PROPUESTA',           'PROPUESTA_ID');
    crear('SEQ_PROPUESTA_CUOTA',     'PROPUESTA_CUOTA',     'CUOTA_ID');
    crear('SEQ_PROPUESTA_DETALLE',   'PROPUESTA_DETALLE',   'DETALLE_ID');
    crear('SEQ_PROPUESTA_EXCEPCION', 'PROPUESTA_EXCEPCION', 'EXCEPCION_ID');
END;
/

-- Verificación: 4 secuencias con incremento 50 y permiso de lectura para ASG_APP
SELECT SEQUENCE_NAME, INCREMENT_BY, LAST_NUMBER FROM ALL_SEQUENCES
 WHERE SEQUENCE_OWNER = 'ASG' AND SEQUENCE_NAME LIKE 'SEQ_PROPUESTA%' ORDER BY SEQUENCE_NAME;
SELECT TABLE_NAME, PRIVILEGE FROM DBA_TAB_PRIVS
 WHERE OWNER = 'ASG' AND GRANTEE = 'ASG_APP' AND TABLE_NAME LIKE 'SEQ_PROPUESTA%' ORDER BY TABLE_NAME;
