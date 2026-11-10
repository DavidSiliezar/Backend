package Api.Cocesna.Vehiculo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class EstadoPolizaTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 10);

    private static java.sql.Date fecha(int anio, int mes, int dia) {
        return java.sql.Date.valueOf(LocalDate.of(anio, mes, dia));
    }

    @Test
    @DisplayName("Clasifica la póliza según su vencimiento")
    void clasificaSegunVencimiento() {
        assertEquals(EstadoPoliza.SIN_POLIZA, EstadoPoliza.calcular(null, fecha(2027, 1, 1), HOY));
        assertEquals(EstadoPoliza.SIN_VENCIMIENTO, EstadoPoliza.calcular("POL-1", null, HOY));
        assertEquals(EstadoPoliza.VENCIDA, EstadoPoliza.calcular("POL-1", fecha(2026, 11, 9), HOY));
        assertEquals(EstadoPoliza.POR_VENCER, EstadoPoliza.calcular("POL-1", fecha(2026, 11, 10), HOY));
        assertEquals(EstadoPoliza.POR_VENCER, EstadoPoliza.calcular("POL-1", fecha(2026, 12, 10), HOY));
        assertEquals(EstadoPoliza.VIGENTE, EstadoPoliza.calcular("POL-1", fecha(2026, 12, 11), HOY));
    }

    @Test
    @DisplayName("Calcula los días restantes")
    void diasRestantes() {
        assertEquals(-1L, EstadoPoliza.diasParaVencer(fecha(2026, 11, 9), HOY));
        assertEquals(30L, EstadoPoliza.diasParaVencer(fecha(2026, 12, 10), HOY));
        assertNull(EstadoPoliza.diasParaVencer(null, HOY));
    }
}
