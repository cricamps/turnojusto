DECLARE
  n NUMBER := 0;
  PROCEDURE f(p_fecha DATE, p_nombre VARCHAR2, p_alcance VARCHAR2, p_irr NUMBER, p_region VARCHAR2 DEFAULT NULL) IS
    c NUMBER;
  BEGIN
    SELECT COUNT(*) INTO c FROM ORG.FERIADO WHERE FECHA = p_fecha AND ALCANCE = p_alcance AND NVL(REGION_CODIGO,'-') = NVL(p_region,'-');
    IF c = 0 THEN
      INSERT INTO ORG.FERIADO (REGION_CODIGO, FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR) VALUES (p_region, p_fecha, p_nombre, p_alcance, p_irr, 'migracion V7');
      n := n + 1;
    END IF;
  END;
BEGIN
  f(DATE '2027-06-21', 'Día Nacional de los Pueblos Indígenas', 'NACIONAL', 0);
  f(DATE '2027-06-28', 'San Pedro y San Pablo', 'NACIONAL', 0);
  f(DATE '2027-07-16', 'Día de la Virgen del Carmen', 'NACIONAL', 0);
  f(DATE '2027-08-15', 'Asunción de la Virgen', 'NACIONAL', 0);
  f(DATE '2027-09-17', 'Feriado adicional de Fiestas Patrias', 'NACIONAL', 0);
  f(DATE '2027-09-18', 'Independencia Nacional', 'NACIONAL', 1);
  f(DATE '2027-09-19', 'Día de las Glorias del Ejército', 'NACIONAL', 1);
  f(DATE '2027-10-11', 'Encuentro de Dos Mundos', 'NACIONAL', 0);
  f(DATE '2027-10-31', 'Día de las Iglesias Evangélicas y Protestantes', 'NACIONAL', 0);
  f(DATE '2027-11-01', 'Día de Todos los Santos', 'NACIONAL', 0);
  f(DATE '2027-12-08', 'Inmaculada Concepción', 'NACIONAL', 0);
  f(DATE '2027-12-25', 'Navidad', 'NACIONAL', 1);
  f(DATE '2027-06-07', 'Asalto y Toma del Morro de Arica', 'REGIONAL', 0, 'CL-AP');
  COMMIT;
  DBMS_OUTPUT.PUT_LINE('V7: ' || n || ' feriados insertados');
END;
/
SELECT TO_CHAR(FECHA,'DD-MM-YYYY') FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE FROM ORG.FERIADO WHERE FECHA >= DATE '2027-06-01' AND FECHA < DATE '2028-01-01' ORDER BY FECHA;