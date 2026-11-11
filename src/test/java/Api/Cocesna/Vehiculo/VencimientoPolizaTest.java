package Api.Cocesna.Vehiculo;

import Api.Cocesna.Vehiculo.DTO.VehiculoDTO;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Service.VehiculoService;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VencimientoPolizaTest {

    private static Date dia(LocalDate fecha) {
        return Date.from(fecha.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    private static VehiculoDTO dto(Date vencimiento) {
        VehiculoDTO d = new VehiculoDTO();
        d.setPoliza("POL-2026001");
        d.setAseguradora("ASESUISA");
        d.setVencimientoPoliza(vencimiento);
        return d;
    }

    private static void aplicar(VehiculoEntity entidad, VehiculoDTO dto) throws Exception {
        Method metodo = VehiculoService.class.getDeclaredMethod("aplicarPoliza", VehiculoEntity.class, VehiculoDTO.class);
        metodo.setAccessible(true);
        try {
            metodo.invoke(null, entidad, dto);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception causa) throw causa;
            throw e;
        }
    }

    @Test
    void rechazaUnVencimientoAnteriorAHoy() {
        VehiculoEntity nueva = new VehiculoEntity();
        assertThrows(IllegalArgumentException.class, () -> aplicar(nueva, dto(dia(LocalDate.now().minusDays(1)))));
    }

    @Test
    void aceptaHoyYFechasFuturas() throws Exception {
        VehiculoEntity entidad = new VehiculoEntity();
        aplicar(entidad, dto(dia(LocalDate.now())));
        aplicar(entidad, dto(dia(LocalDate.now().plusMonths(6))));
        assertEquals("POL-2026001", entidad.getPoliza());
    }

    @Test
    void unaPolizaYaVencidaSePuedeConservarSinCambiarLaFecha() throws Exception {
        Date vencida = dia(LocalDate.now().minusMonths(2));
        VehiculoEntity existente = new VehiculoEntity();
        existente.setVencimientoPoliza(vencida);
        aplicar(existente, dto(vencida));
        assertEquals(vencida, existente.getVencimientoPoliza());
        assertThrows(IllegalArgumentException.class, () -> aplicar(existente, dto(dia(LocalDate.now().minusMonths(1)))));
    }
}
