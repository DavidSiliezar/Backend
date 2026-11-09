package Api.Cocesna.Notificacion;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

/** Ejecuta sobre H2 (modo Oracle) las sentencias reales de MIGRACION_RECORDATORIOS.sql (el bloque PL/SQL solo lo entiende Oracle). */
class MigracionRecordatoriosSqlTest {

    private static String extraer(String sql, String prefijo) {
        int i = sql.indexOf(prefijo);
        assertTrue(i >= 0, "No se encontro: " + prefijo);
        int fin = sql.indexOf("';", i);
        return sql.substring(i, fin).replace("''", "'").trim();
    }

    private static int contar(Statement st, String consulta) throws SQLException {
        try (ResultSet rs = st.executeQuery(consulta)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    @Test
    void laMigracionCreaLaTablaYLasColumnas() throws Exception {
        String sql = Files.readString(Path.of("src/test/resources/sql/MIGRACION_RECORDATORIOS.sql"), StandardCharsets.UTF_8).replace("\r\n", "\n");

        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:migracion_recordatorios;MODE=Oracle;DB_CLOSE_DELAY=-1");
             Statement st = c.createStatement()) {
            st.execute("CREATE TABLE TBL_USUARIO(ID_USUARIO INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, NOMBRE VARCHAR2(50))");
            st.execute("CREATE TABLE TBL_REGISTROMANTENIMIENTO(ID_REGISTROMANTENIMIENTO INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, OBSERVACIONES VARCHAR2(500))");
            st.execute("CREATE TABLE TBL_NOTIFICACION(ID_NOTIFICACION INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, LEIDA NUMBER(1) DEFAULT 0 NOT NULL)");
            st.execute("INSERT INTO TBL_USUARIO(NOMBRE) VALUES ('admin')");
            st.execute("INSERT INTO TBL_REGISTROMANTENIMIENTO(OBSERVACIONES) VALUES ('previo')");
            st.execute("INSERT INTO TBL_NOTIFICACION(LEIDA) VALUES (1)");

            st.execute(extraer(sql, "CREATE TABLE TBL_CONFIG_RECORDATORIO("));
            st.execute(extraer(sql, "ALTER TABLE TBL_REGISTROMANTENIMIENTO ADD (HORA_PROGRAMADA"));
            st.execute(extraer(sql, "ALTER TABLE TBL_REGISTROMANTENIMIENTO ADD (RECORDATORIOS"));
            st.execute(extraer(sql, "ALTER TABLE TBL_NOTIFICACION ADD (ELIMINADA"));

            // Los datos existentes se conservan y quedan con los valores por defecto
            assertEquals(1, contar(st, "SELECT COUNT(*) FROM TBL_REGISTROMANTENIMIENTO WHERE HORA_PROGRAMADA IS NULL AND RECORDATORIOS IS NULL"));
            assertEquals(1, contar(st, "SELECT COUNT(*) FROM TBL_NOTIFICACION WHERE ELIMINADA = 0 AND LEIDA = 1"));

            st.execute("UPDATE TBL_REGISTROMANTENIMIENTO SET HORA_PROGRAMADA = '14:30', RECORDATORIOS = 'SEMANA,DIA,HORA'");
            assertEquals(1, contar(st, "SELECT COUNT(*) FROM TBL_REGISTROMANTENIMIENTO WHERE HORA_PROGRAMADA = '14:30'"));

            // ELIMINADA solo admite 0 o 1
            assertThrows(SQLException.class, () -> st.execute("UPDATE TBL_NOTIFICACION SET ELIMINADA = 5"));
            st.execute("UPDATE TBL_NOTIFICACION SET ELIMINADA = 1");

            // Ajustes: la clave es unica y se puede guardar con o sin usuario
            st.execute("INSERT INTO TBL_CONFIG_RECORDATORIO(CLAVE, VALOR, FK_USUARIO_ACTUALIZO) VALUES ('MANT_AVISOS', 'TRIMESTRE,SEMANA,DIA,HORA', 1)");
            st.execute("INSERT INTO TBL_CONFIG_RECORDATORIO(CLAVE, VALOR) VALUES ('CRED_MIN_MONTO', '20.00')");
            assertThrows(SQLException.class, () -> st.execute("INSERT INTO TBL_CONFIG_RECORDATORIO(CLAVE, VALOR) VALUES ('CRED_MIN_MONTO', '5')"));
            assertEquals(2, contar(st, "SELECT COUNT(*) FROM TBL_CONFIG_RECORDATORIO WHERE FECHA_ACTUALIZACION IS NOT NULL"));
            // El usuario que edito no impide borrar al usuario (queda sin autor)
            st.execute("DELETE FROM TBL_USUARIO");
            assertEquals(1, contar(st, "SELECT COUNT(*) FROM TBL_CONFIG_RECORDATORIO WHERE CLAVE='MANT_AVISOS' AND FK_USUARIO_ACTUALIZO IS NULL"));
        }
    }
}
