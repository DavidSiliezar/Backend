package ApiFleetManager.FleetManager.Notificacion;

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

/** Ejecuta sobre H2 (modo Oracle) el CREATE TABLE real de MIGRACION_NOTIFICACIONES.sql. */
class MigracionNotificacionesSqlTest {

    private static String extraerDdl(String sql, String prefijo) {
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
    void laMigracionCreaLaTablaConSusRestricciones() throws Exception {
        String sql = Files.readString(Path.of("src/test/resources/sql/MIGRACION_NOTIFICACIONES.sql"), StandardCharsets.UTF_8).replace("\r\n", "\n");
        String ddl = extraerDdl(sql, "CREATE TABLE TBL_NOTIFICACION(");

        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:migracion_notificaciones;MODE=Oracle;DB_CLOSE_DELAY=-1");
             Statement st = c.createStatement()) {

            st.execute("CREATE TABLE TBL_USUARIO(ID_USUARIO INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, NOMBRE VARCHAR2(50))");
            st.execute("INSERT INTO TBL_USUARIO(NOMBRE) VALUES ('admin')");
            st.execute("INSERT INTO TBL_USUARIO(NOMBRE) VALUES ('conductor')");

            st.execute(ddl);

            // Alta minima: no leida y con fecha automatica.
            st.execute("INSERT INTO TBL_NOTIFICACION(FK_USUARIO_DESTINO, FK_USUARIO_ORIGEN, TIPO, TITULO, MENSAJE) "
                    + "VALUES (1, 2, 'SOLICITUD_CREDITO', 'Solicitud', 'Necesito 10 gal')");
            assertEquals(1, contar(st, "SELECT COUNT(*) FROM TBL_NOTIFICACION WHERE LEIDA = 0 AND FECHA IS NOT NULL"));

            // LEIDA solo admite 0 o 1 y el destinatario debe existir.
            assertThrows(SQLException.class, () -> st.execute(
                    "INSERT INTO TBL_NOTIFICACION(FK_USUARIO_DESTINO, TIPO, TITULO, MENSAJE, LEIDA) VALUES (1,'X','t','m',5)"));
            assertThrows(SQLException.class, () -> st.execute(
                    "INSERT INTO TBL_NOTIFICACION(FK_USUARIO_DESTINO, TIPO, TITULO, MENSAJE) VALUES (99,'X','t','m')"));

            // Al borrar el conductor el aviso queda sin origen; al borrar el destinatario se borra.
            st.execute("DELETE FROM TBL_USUARIO WHERE ID_USUARIO = 2");
            assertEquals(1, contar(st, "SELECT COUNT(*) FROM TBL_NOTIFICACION WHERE FK_USUARIO_ORIGEN IS NULL"));
            st.execute("DELETE FROM TBL_USUARIO WHERE ID_USUARIO = 1");
            assertEquals(0, contar(st, "SELECT COUNT(*) FROM TBL_NOTIFICACION"));
        }
    }
}
