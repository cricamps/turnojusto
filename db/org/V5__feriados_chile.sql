-- =====================================================================
-- TurnoJusto · Esquema ORG · ms-organizacion
-- V5 · Carga inicial de feriados de Chile (F6 · Sprint 2, Semana 6)
-- Se ejecuta conectado como el usuario dueño ORG (Flyway).
-- =====================================================================
-- El plan de riesgos indicaba no depender de una API externa de feriados en el
-- momento de generar turnos: los feriados se cargan aquí y ms-asignacion los
-- consulta a ms-organizacion. Los feriados nacionales y regionales son datos
-- comunes a todas las empresas (EMPRESA_ID nulo) y solo se cambian con una nueva
-- migración. Los "días especiales" de una sucursal los registra el Administrador
-- o el Coordinador desde la aplicación (ALCANCE = 'SUCURSAL').
-- Fuente: calendario oficial de feriados 2026 (16 nacionales, 5 irrenunciables
-- según la Ley 19.973) y feriados de 2027 ya fijados por ley.
-- El feriado del 20 de agosto es comunal (Chillán y Chillán Viejo) y no se carga,
-- porque el modelo maneja alcance nacional, regional o de sucursal; si una
-- sucursal está en esas comunas se registra como día especial.
-- =====================================================================

-- Mejora del modelo: un feriado nacional o regional no se repite en la misma fecha
-- aunque REGION_CODIGO y SUCURSAL_ID sean nulos (UQ_FERIADO_1 no lo garantiza
-- cuando ambas columnas son nulas para el mismo alcance).
CREATE UNIQUE INDEX UX_FERIADO_COMUN ON FERIADO (
    CASE WHEN ALCANCE IN ('NACIONAL','REGIONAL') THEN FECHA END,
    CASE WHEN ALCANCE IN ('NACIONAL','REGIONAL') THEN ALCANCE END,
    CASE WHEN ALCANCE IN ('NACIONAL','REGIONAL') THEN NVL(REGION_CODIGO, '-') END);
CREATE INDEX IX_FER_FECHA ON FERIADO (FECHA);
CREATE INDEX IX_FER_EMPRESA_SUCURSAL ON FERIADO (EMPRESA_ID, SUCURSAL_ID, FECHA);
ALTER TABLE FERIADO ADD (VERSION NUMBER(10) DEFAULT 0 NOT NULL);
COMMENT ON COLUMN FERIADO.VERSION IS 'Versión del registro para bloqueo optimista';

-- 2026
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-01-01', 'Año Nuevo', 'NACIONAL', 1, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-04-03', 'Viernes Santo', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-04-04', 'Sábado Santo', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-05-01', 'Día Nacional del Trabajo', 'NACIONAL', 1, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-05-21', 'Día de las Glorias Navales', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-06-21', 'Día Nacional de los Pueblos Indígenas', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-06-29', 'San Pedro y San Pablo', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-07-16', 'Día de la Virgen del Carmen', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-08-15', 'Asunción de la Virgen', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-09-18', 'Independencia Nacional', 'NACIONAL', 1, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-09-19', 'Día de las Glorias del Ejército', 'NACIONAL', 1, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-10-12', 'Encuentro de Dos Mundos', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-10-31', 'Día de las Iglesias Evangélicas y Protestantes', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-11-01', 'Día de Todos los Santos', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-12-08', 'Inmaculada Concepción', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2026-12-25', 'Navidad', 'NACIONAL', 1, 'migracion');
INSERT INTO FERIADO (REGION_CODIGO, FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES ('CL-AP', DATE '2026-06-07', 'Asalto y Toma del Morro de Arica', 'REGIONAL', 0, 'migracion');

-- 2027 (primer semestre)
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-01-01', 'Año Nuevo', 'NACIONAL', 1, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-03-26', 'Viernes Santo', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-03-27', 'Sábado Santo', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-05-01', 'Día Nacional del Trabajo', 'NACIONAL', 1, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-05-21', 'Día de las Glorias Navales', 'NACIONAL', 0, 'migracion');

-- Día especial de QA para el caso CP-32: el viernes 18-12-2026 solo aplica a Casa Matriz (Centro)
INSERT INTO FERIADO (EMPRESA_ID, SUCURSAL_ID, FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR)
  VALUES (1000, 1001, DATE '2026-12-18', 'Inventario anual de Casa Matriz', 'SUCURSAL', 0, 'semilla');
