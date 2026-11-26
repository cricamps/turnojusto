-- =====================================================================
-- TurnoJusto · Esquema ORG · Datos semilla del ambiente QA (Sprint 2)
-- Se ejecuta conectado como el usuario dueño ORG (Flyway, solo perfil QA).
-- =====================================================================

-- Día especial de QA para el caso CP-32: el viernes 18-12-2026 solo aplica a Casa Matriz (Centro)
INSERT INTO FERIADO (EMPRESA_ID, SUCURSAL_ID, FECHA, NOMBRE, ALCANCE, IRRENUNCIABLE, CREADO_POR)
  VALUES (1000, 1001, DATE '2026-12-18', 'Inventario anual de Casa Matriz', 'SUCURSAL', 0, 'semilla');
