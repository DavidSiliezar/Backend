package ApiFleetManager.FleetManager.Credito;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Ejecuta sobre H2 (modo Oracle) las sentencias reales de MIGRACION_CREDITOS.sql: el CREATE TABLE y la copia
 * inicial desde PRESUPUESTOMENSUAL. El bloque PL/SQL que envuelve el CREATE solo lo entiende Oracle,
 * asi que aqui se extrae la sentencia que contiene.
 */
class MigracionCreditosSqlTest {

    private static String leerMigracion() throws Exception {
        String sql = Files.readString(Path.of("src/test/resources/sql/MIGRACION_CREDITOS.sql"), StandardCharsets.UTF_8);
        return sql.replace("\r\n", "\n");
    }

    /** Sentencia dentro de EXECUTE IMMEDIATE '...' que empieza con el prefijo indicado (comillas dobles -> simples). */
    private static String extraerDdl(String sql, String prefijo) {
        int i = sql.indexOf(prefijo);
        assertTrue(i >= 0, "No se encontro: " + prefijo);
        int fin = sql.indexOf("';", i);
        return sql.substring(i, fin).replace("''", "'").trim();
    }

    private static String extraerInsert(String sql) {
        int i = sql.indexOf("INSERT INTO TBL_CREDITOVEHICULO");
        assertTrue(i >= 0);
        return sql.substring(i, sql.indexOf(";", i)).trim();
    }

    private static int contar(Statement st, String consulta) throws SQLException {
        try (ResultSet rs = st.executeQuery(consulta)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    @Test
    void laMigracionCreaLaTablaCopiaLosPresupuestosYEsRepetible() throws Exception {
        String sql = leerMigracion();
        String ddl = extraerDdl(sql, "CREATE TABLE TBL_CREDITOVEHICULO(");
        String index = extraerDdl(sql, "CREATE INDEX IDX_CREDITO_TIPO_PERIODO");
        String insert = extraerInsert(sql);

        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:migracion;MODE=Oracle;DB_CLOSE_DELAY=-1");
             Statement st = c.createStatement()) {

            st.execute("CREATE TABLE TBL_USUARIO(ID_USUARIO INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, NOMBRE VARCHAR2(50))");
            st.execute("CREATE TABLE TBL_VEHICULO(ID_VEHICULO INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, PLACA VARCHAR2(15))");
            st.execute("CREATE TABLE TBL_ASIGNACIONVEHICULO(ID_ASIGNACION INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, "
                    + "FK_USUARIO INT, FK_VEHICULO INT, OBSERVACIONES VARCHAR2(300), PRESUPUESTOMENSUAL NUMBER(10,2))");
            st.execute("INSERT INTO TBL_USUARIO(NOMBRE) VALUES ('u')");
            for (int i = 1; i <= 4; i++) st.execute("INSERT INTO TBL_VEHICULO(PLACA) VALUES ('P" + i + "')");

            // v1: historial 100 + actual 250 -> debe quedar 250 (CONDUCTOR_ACTUAL gana)
            st.execute("INSERT INTO TBL_ASIGNACIONVEHICULO(FK_USUARIO,FK_VEHICULO,OBSERVACIONES,PRESUPUESTOMENSUAL) VALUES (1,1,'HISTORIAL_VEHICULO',100)");
            st.execute("INSERT INTO TBL_ASIGNACIONVEHICULO(FK_USUARIO,FK_VEHICULO,OBSERVACIONES,PRESUPUESTOMENSUAL) VALUES (1,1,'CONDUCTOR_ACTUAL',250)");
            // v2: solo historial, dos filas -> la mas reciente (300)
            st.execute("INSERT INTO TBL_ASIGNACIONVEHICULO(FK_USUARIO,FK_VEHICULO,OBSERVACIONES,PRESUPUESTOMENSUAL) VALUES (1,2,'HISTORIAL_VEHICULO',200)");
            st.execute("INSERT INTO TBL_ASIGNACIONVEHICULO(FK_USUARIO,FK_VEHICULO,OBSERVACIONES,PRESUPUESTOMENSUAL) VALUES (1,2,'HISTORIAL_VEHICULO',300)");
            // v3: asignacion sin monto -> sin fila (usara el valor por defecto del tipo)
            st.execute("INSERT INTO TBL_ASIGNACIONVEHICULO(FK_USUARIO,FK_VEHICULO,OBSERVACIONES,PRESUPUESTOMENSUAL) VALUES (1,3,'CONDUCTOR_ACTUAL',NULL)");
            // v4: sin asignaciones

            st.execute(ddl);
            st.execute(index);
            st.execute(insert);

            String periodo = YearMonth.now().toString();
            assertEquals(2, contar(st, "SELECT COUNT(*) FROM TBL_CREDITOVEHICULO"));
            assertEquals(250, contar(st, "SELECT MONTO FROM TBL_CREDITOVEHICULO WHERE FK_VEHICULO = 1 AND TIPO = 'Combustible' AND PERIODO = '" + periodo + "'"));
            assertEquals(300, contar(st, "SELECT MONTO FROM TBL_CREDITOVEHICULO WHERE FK_VEHICULO = 2"));
            assertEquals(0, contar(st, "SELECT COUNT(*) FROM TBL_CREDITOVEHICULO WHERE FK_VEHICULO IN (3, 4)"));

            // Segunda ejecucion: no duplica
            st.execute(insert);
            assertEquals(2, contar(st, "SELECT COUNT(*) FROM TBL_CREDITOVEHICULO"));

            // Las restricciones del esquema rechazan datos malos
            assertThrows(SQLException.class, () -> st.execute("INSERT INTO TBL_CREDITOVEHICULO(FK_VEHICULO,TIPO,PERIODO,MONTO) VALUES (1,'Combustible','" + periodo + "',10)"), "UK duplicado");
            assertThrows(SQLException.class, () -> st.execute("INSERT INTO TBL_CREDITOVEHICULO(FK_VEHICULO,TIPO,PERIODO,MONTO) VALUES (3,'Otro','2030-01',10)"), "tipo invalido");
            assertThrows(SQLException.class, () -> st.execute("INSERT INTO TBL_CREDITOVEHICULO(FK_VEHICULO,TIPO,PERIODO,MONTO) VALUES (3,'Combustible','2030-13',10)"), "periodo invalido");
            assertThrows(SQLException.class, () -> st.execute("INSERT INTO TBL_CREDITOVEHICULO(FK_VEHICULO,TIPO,PERIODO,MONTO) VALUES (3,'Combustible','2030-01',-1)"), "monto negativo");
            assertThrows(SQLException.class, () -> st.execute("INSERT INTO TBL_CREDITOVEHICULO(FK_VEHICULO,TIPO,PERIODO,MONTO) VALUES (999,'Combustible','2030-01',10)"), "vehiculo inexistente");

            // ON DELETE CASCADE con el vehiculo
            st.execute("DELETE FROM TBL_VEHICULO WHERE ID_VEHICULO = 1");
            assertEquals(1, contar(st, "SELECT COUNT(*) FROM TBL_CREDITOVEHICULO"));
        }
    }
}
