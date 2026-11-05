package ApiFleetManager.FleetManager.Falla;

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

/**
 * Ejecuta sobre H2 (modo Oracle) el CREATE TABLE real de MIGRACION_FALLAS.sql. El bloque PL/SQL que lo envuelve
 * solo lo entiende Oracle, asi que aqui se extrae la sentencia que contiene.
 */
class MigracionFallasSqlTest {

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
        String sql = Files.readString(Path.of("MIGRACION_FALLAS.sql"), StandardCharsets.UTF_8).replace("\r\n", "\n");
        String ddl = extraerDdl(sql, "CREATE TABLE TBL_FALLA(");

        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:migracion_fallas;MODE=Oracle;DB_CLOSE_DELAY=-1");
             Statement st = c.createStatement()) {

            st.execute("CREATE TABLE TBL_USUARIO(ID_USUARIO INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, NOMBRE VARCHAR2(50))");
            st.execute("CREATE TABLE TBL_VEHICULO(ID_VEHICULO INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, PLACA VARCHAR2(15))");
            st.execute("INSERT INTO TBL_USUARIO(NOMBRE) VALUES ('conductor')");
            st.execute("INSERT INTO TBL_VEHICULO(PLACA) VALUES ('P001')");

            st.execute(ddl);

            // Alta minima: el estado por defecto es PENDIENTE y la fecha se completa sola.
            st.execute("INSERT INTO TBL_FALLA(FK_VEHICULO, FK_USUARIO, CATEGORIA, GRAVEDAD, DESCRIPCION) "
                    + "VALUES (1, 1, 'MOTOR', 'ALTA', 'Ruido en el motor')");
            assertEquals(1, contar(st, "SELECT COUNT(*) FROM TBL_FALLA WHERE ESTADO='PENDIENTE' AND FECHA_REPORTE IS NOT NULL"));

            // Valores fuera del catalogo se rechazan.
            assertThrows(SQLException.class, () -> st.execute(
                    "INSERT INTO TBL_FALLA(FK_VEHICULO, FK_USUARIO, CATEGORIA, GRAVEDAD, DESCRIPCION) VALUES (1,1,'XXX','ALTA','d')"));
            assertThrows(SQLException.class, () -> st.execute(
                    "INSERT INTO TBL_FALLA(FK_VEHICULO, FK_USUARIO, CATEGORIA, GRAVEDAD, DESCRIPCION) VALUES (1,1,'MOTOR','XXX','d')"));
            assertThrows(SQLException.class, () -> st.execute(
                    "INSERT INTO TBL_FALLA(FK_VEHICULO, FK_USUARIO, CATEGORIA, GRAVEDAD, DESCRIPCION, ESTADO) VALUES (1,1,'MOTOR','ALTA','d','XXX')"));
            // Un vehiculo inexistente tambien se rechaza.
            assertThrows(SQLException.class, () -> st.execute(
                    "INSERT INTO TBL_FALLA(FK_VEHICULO, FK_USUARIO, CATEGORIA, GRAVEDAD, DESCRIPCION) VALUES (99,1,'MOTOR','ALTA','d')"));

            // Al borrar el vehiculo se borran sus fallas; al borrar el usuario la falla queda sin reportante.
            st.execute("INSERT INTO TBL_VEHICULO(PLACA) VALUES ('P002')");
            st.execute("INSERT INTO TBL_FALLA(FK_VEHICULO, FK_USUARIO, CATEGORIA, GRAVEDAD, DESCRIPCION) VALUES (2,1,'FRENOS','BAJA','d')");
            st.execute("DELETE FROM TBL_USUARIO WHERE ID_USUARIO = 1");
            assertEquals(2, contar(st, "SELECT COUNT(*) FROM TBL_FALLA WHERE FK_USUARIO IS NULL"));
            st.execute("DELETE FROM TBL_VEHICULO WHERE ID_VEHICULO = 2");
            assertEquals(1, contar(st, "SELECT COUNT(*) FROM TBL_FALLA"));
        }
    }
}
