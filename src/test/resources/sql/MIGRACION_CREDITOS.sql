-- ============================================================================
-- MIGRACION_CREDITOS.sql
-- Crea TBL_CREDITOVEHICULO: credito mensual por vehiculo (Combustible / Mantenimiento).
--
--  * No modifica ni borra ninguna tabla existente.
--  * Se puede ejecutar mas de una vez (revisa si la tabla / indice ya existen y
--    no duplica la copia inicial de datos).
--  * Para revertir: DROP TABLE TBL_CREDITOVEHICULO;
--
-- Credito efectivo de un mes (lo resuelve el backend):
--   1) fila de ese mes; 2) si no hay, la del mes anterior mas reciente (se hereda);
--   3) si tampoco hay: Combustible usa el valor por defecto segun el tipo de
--      vehiculo (camion 400, pickup 200, otro 150) y Mantenimiento queda sin asignar.
-- ============================================================================

DECLARE
    v_existe NUMBER;
BEGIN
    SELECT COUNT(*) INTO v_existe FROM USER_TABLES WHERE TABLE_NAME = 'TBL_CREDITOVEHICULO';

    IF v_existe = 0 THEN
        EXECUTE IMMEDIATE '
            CREATE TABLE TBL_CREDITOVEHICULO(
                ID_CREDITO INT GENERATED ALWAYS AS IDENTITY,
                FK_VEHICULO INT NOT NULL,
                TIPO VARCHAR2(20) NOT NULL CHECK(TIPO IN (''Combustible'',''Mantenimiento'')),
                PERIODO VARCHAR2(7) NOT NULL CHECK(REGEXP_LIKE(PERIODO,''^[0-9]{4}-(0[1-9]|1[0-2])$'')),
                MONTO NUMBER(10,2) NOT NULL CHECK(MONTO>=0),
                FK_USUARIO_ACTUALIZO INT,
                FECHA_ACTUALIZACION DATE DEFAULT SYSDATE NOT NULL,
                CONSTRAINT PK_IDCREDITO PRIMARY KEY(ID_CREDITO),
                CONSTRAINT UK_CREDITO UNIQUE(FK_VEHICULO, TIPO, PERIODO),
                CONSTRAINT FK_IDVEHICULO_CREDITO FOREIGN KEY(FK_VEHICULO) REFERENCES TBL_VEHICULO(ID_VEHICULO) ON DELETE CASCADE,
                CONSTRAINT FK_IDUSUARIO_CREDITO FOREIGN KEY(FK_USUARIO_ACTUALIZO) REFERENCES TBL_USUARIO(ID_USUARIO) ON DELETE SET NULL
            )';
    END IF;

    SELECT COUNT(*) INTO v_existe FROM USER_INDEXES WHERE INDEX_NAME = 'IDX_CREDITO_TIPO_PERIODO';

    IF v_existe = 0 THEN
        EXECUTE IMMEDIATE 'CREATE INDEX IDX_CREDITO_TIPO_PERIODO ON TBL_CREDITOVEHICULO(TIPO, PERIODO)';
    END IF;
END;
/

-- Copia inicial: el presupuesto que hoy vive en TBL_ASIGNACIONVEHICULO.PRESUPUESTOMENSUAL
-- pasa a ser el credito de Combustible del mes actual. Por cada vehiculo se toma la
-- asignacion CONDUCTOR_ACTUAL con monto; si no hay, la mas reciente con monto.
-- Los vehiculos sin monto no generan fila (usan el valor por defecto segun su tipo).
INSERT INTO TBL_CREDITOVEHICULO (FK_VEHICULO, TIPO, PERIODO, MONTO)
SELECT x.FK_VEHICULO, 'Combustible', TO_CHAR(SYSDATE, 'YYYY-MM'), x.PRESUPUESTOMENSUAL
FROM (
    SELECT a.FK_VEHICULO,
           a.PRESUPUESTOMENSUAL,
           ROW_NUMBER() OVER (
               PARTITION BY a.FK_VEHICULO
               ORDER BY CASE WHEN a.OBSERVACIONES = 'CONDUCTOR_ACTUAL' THEN 0 ELSE 1 END,
                        a.ID_ASIGNACION DESC
           ) AS RN
    FROM TBL_ASIGNACIONVEHICULO a
    WHERE a.PRESUPUESTOMENSUAL IS NOT NULL
      AND a.PRESUPUESTOMENSUAL >= 0
) x
WHERE x.RN = 1
  AND NOT EXISTS (
      SELECT 1
      FROM TBL_CREDITOVEHICULO c
      WHERE c.FK_VEHICULO = x.FK_VEHICULO
        AND c.TIPO = 'Combustible'
        AND c.PERIODO = TO_CHAR(SYSDATE, 'YYYY-MM')
  );

COMMIT;

SELECT TIPO, PERIODO, COUNT(*) AS REGISTROS, SUM(MONTO) AS TOTAL
FROM TBL_CREDITOVEHICULO
GROUP BY TIPO, PERIODO
ORDER BY PERIODO, TIPO;
