-- ============================================================================
-- MIGRACION_RECORDATORIOS.sql
-- Recordatorios editables de mantenimiento, aviso de credito minimo de combustible
-- y bandeja de notificaciones con historial (eliminar sin perder el control de reenvios).
--
--  * Crea TBL_CONFIG_RECORDATORIO (ajustes clave/valor que edita el administrador / tecnico).
--  * TBL_REGISTROMANTENIMIENTO: agrega HORA_PROGRAMADA (HH:mm de la cita) y RECORDATORIOS
--    (TRIMESTRE,SEMANA,DIA,HORA / NINGUNO; NULL = usar los predeterminados).
--  * TBL_NOTIFICACION: agrega ELIMINADA (borrado logico: una notificacion eliminada no se
--    vuelve a enviar aunque su recordatorio siga vigente).
--  * No borra ni modifica datos existentes. Se puede ejecutar mas de una vez.
--  * Para revertir:
--      DROP TABLE TBL_CONFIG_RECORDATORIO;
--      ALTER TABLE TBL_REGISTROMANTENIMIENTO DROP (HORA_PROGRAMADA, RECORDATORIOS);
--      ALTER TABLE TBL_NOTIFICACION DROP COLUMN ELIMINADA;
-- ============================================================================

DECLARE
    v_existe NUMBER;
BEGIN
    SELECT COUNT(*) INTO v_existe FROM USER_TABLES WHERE TABLE_NAME = 'TBL_CONFIG_RECORDATORIO';
    IF v_existe = 0 THEN
        EXECUTE IMMEDIATE '
            CREATE TABLE TBL_CONFIG_RECORDATORIO(
                CLAVE VARCHAR2(40) NOT NULL,
                VALOR VARCHAR2(200) NOT NULL,
                FK_USUARIO_ACTUALIZO INT,
                FECHA_ACTUALIZACION DATE DEFAULT SYSDATE NOT NULL,
                CONSTRAINT PK_CONFIG_RECORDATORIO PRIMARY KEY(CLAVE),
                CONSTRAINT FK_USUARIO_CONFIG_REC FOREIGN KEY(FK_USUARIO_ACTUALIZO) REFERENCES TBL_USUARIO(ID_USUARIO) ON DELETE SET NULL
            )';
    END IF;

    SELECT COUNT(*) INTO v_existe FROM USER_TAB_COLUMNS
     WHERE TABLE_NAME = 'TBL_REGISTROMANTENIMIENTO' AND COLUMN_NAME = 'HORA_PROGRAMADA';
    IF v_existe = 0 THEN
        EXECUTE IMMEDIATE 'ALTER TABLE TBL_REGISTROMANTENIMIENTO ADD (HORA_PROGRAMADA VARCHAR2(5))';
    END IF;

    SELECT COUNT(*) INTO v_existe FROM USER_TAB_COLUMNS
     WHERE TABLE_NAME = 'TBL_REGISTROMANTENIMIENTO' AND COLUMN_NAME = 'RECORDATORIOS';
    IF v_existe = 0 THEN
        EXECUTE IMMEDIATE 'ALTER TABLE TBL_REGISTROMANTENIMIENTO ADD (RECORDATORIOS VARCHAR2(60))';
    END IF;

    SELECT COUNT(*) INTO v_existe FROM USER_TAB_COLUMNS
     WHERE TABLE_NAME = 'TBL_NOTIFICACION' AND COLUMN_NAME = 'ELIMINADA';
    IF v_existe = 0 THEN
        EXECUTE IMMEDIATE 'ALTER TABLE TBL_NOTIFICACION ADD (ELIMINADA NUMBER(1) DEFAULT 0 NOT NULL CHECK(ELIMINADA IN (0,1)))';
    END IF;
END;
/
