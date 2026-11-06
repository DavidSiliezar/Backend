-- ============================================================================
-- MIGRACION_NOTIFICACIONES.sql
-- Avisos para el Administrador y el Tecnico de Mantenimiento cuando un conductor:
--   * edita el galonaje de una de sus cargas de combustible (TIPO = EDICION_GALONAJE)
--   * solicita creditos de combustible                     (TIPO = SOLICITUD_CREDITO)
--
--  * Crea TBL_NOTIFICACION (si no existe): una fila por destinatario, con su propio estado LEIDA.
--  * No modifica ni borra datos ni otras tablas. Se puede ejecutar mas de una vez.
--  * Para revertir: DROP TABLE TBL_NOTIFICACION;
-- ============================================================================

DECLARE
    v_existe NUMBER;
BEGIN
    SELECT COUNT(*) INTO v_existe FROM USER_TABLES WHERE TABLE_NAME = 'TBL_NOTIFICACION';
    IF v_existe = 0 THEN
        EXECUTE IMMEDIATE '
            CREATE TABLE TBL_NOTIFICACION(
                ID_NOTIFICACION INT GENERATED ALWAYS AS IDENTITY,
                FK_USUARIO_DESTINO INT NOT NULL,
                FK_USUARIO_ORIGEN INT,
                TIPO VARCHAR2(40) NOT NULL,
                TITULO VARCHAR2(120 CHAR) NOT NULL,
                MENSAJE VARCHAR2(1000 CHAR) NOT NULL,
                ID_REFERENCIA INT,
                LEIDA NUMBER(1) DEFAULT 0 NOT NULL CHECK(LEIDA IN (0,1)),
                FECHA TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
                CONSTRAINT PK_IDNOTIFICACION PRIMARY KEY(ID_NOTIFICACION),
                CONSTRAINT FK_DESTINO_NOTIFICACION FOREIGN KEY(FK_USUARIO_DESTINO) REFERENCES TBL_USUARIO(ID_USUARIO) ON DELETE CASCADE,
                CONSTRAINT FK_ORIGEN_NOTIFICACION FOREIGN KEY(FK_USUARIO_ORIGEN) REFERENCES TBL_USUARIO(ID_USUARIO) ON DELETE SET NULL
            )';
    END IF;

    SELECT COUNT(*) INTO v_existe FROM USER_INDEXES WHERE INDEX_NAME = 'IDX_NOTIFICACION_DESTINO';
    IF v_existe = 0 THEN
        EXECUTE IMMEDIATE 'CREATE INDEX IDX_NOTIFICACION_DESTINO ON TBL_NOTIFICACION(FK_USUARIO_DESTINO, LEIDA)';
    END IF;
END;
/
