DECLARE
    v_pendientes NUMBER;
BEGIN
    SELECT COUNT(*) INTO v_pendientes
    FROM TBL_USUARIO u
    JOIN TBL_ROL r ON r.ID_ROL = u.FK_ROL
    WHERE r.NOMBREROL IN ('Analista de Combustible', 'Analista Administrativo');

    IF v_pendientes > 0 THEN
        RAISE_APPLICATION_ERROR(-20001, 'Existen usuarios con roles obsoletos. Reasígnelos a Administrador, Técnico de Mantenimiento o Conductor antes de continuar.');
    END IF;

    DELETE FROM TBL_ROL WHERE NOMBREROL IN ('Analista de Combustible', 'Analista Administrativo');
    COMMIT;
END;
/
