-- =====================================================================
-- TurnoJusto · Esquema ORG · ms-organizacion
-- V7 · Feriados de Chile del segundo semestre de 2027 (defecto D-20)
-- Se ejecuta conectado como el usuario dueño ORG (Flyway) o como ADMIN
-- anteponiendo el esquema (ORG.FERIADO).
-- =====================================================================
-- En las pruebas de QA de la semana 8 (10-12-2026) la pantalla Feriados de 2027
-- terminaba el 21 de mayo: V5 cargó solo el primer semestre de 2027. Con eso, una
-- propuesta de junio a diciembre de 2027 habría puesto turnos en feriados (CP-04).
-- Fuente: calendario de feriados 2027 publicado en noviembre de 2026 (17 feriados
-- nacionales, 5 irrenunciables). Se agrega el viernes 17 de septiembre (feriado
-- adicional de Fiestas Patrias, Ley 20.983, porque el 18 y el 19 caen en fin de
-- semana) y el feriado regional de Arica y Parinacota del 7 de junio.
-- El 20 de agosto es comunal (Chillán y Chillán Viejo): se registra como día
-- especial de la sucursal, igual que en V5.
-- =====================================================================

INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-06-21', 'Día Nacional de los Pueblos Indígenas', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-06-28', 'San Pedro y San Pablo', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-07-16', 'Día de la Virgen del Carmen', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-08-15', 'Asunción de la Virgen', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-09-17', 'Feriado adicional de Fiestas Patrias', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-09-18', 'Independencia Nacional', 'NACIONAL', 1, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-09-19', 'Día de las Glorias del Ejército', 'NACIONAL', 1, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-10-11', 'Encuentro de Dos Mundos', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-10-31', 'Día de las Iglesias Evangélicas y Protestantes', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-11-01', 'Día de Todos los Santos', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-12-08', 'Inmaculada Concepción', 'NACIONAL', 0, 'migracion');
INSERT INTO FERIADO (FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (DATE '2027-12-25', 'Navidad', 'NACIONAL', 1, 'migracion');
INSERT INTO FERIADO (REGION_CODIGO, FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES ('CL-AP', DATE '2027-06-07', 'Asalto y Toma del Morro de Arica', 'REGIONAL', 0, 'migracion');
