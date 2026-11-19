package Api.Cocesna.Vehiculo.Service;

import Api.Cocesna.Accidente.Repository.AccidenteRepository;
import Api.Cocesna.Area.Entity.AreaEntity;
import Api.Cocesna.Area.Repository.AreaRepository;
import Api.Cocesna.Combustible.Repository.CombustibleRepository;
import Api.Cocesna.Config.CloudinaryService;
import Api.Cocesna.Detallemantenimiento.Repository.DetallemantenimientoRepository;
import Api.Cocesna.Registromantenimiento.Repository.RegistromantenimientoRepository;
import Api.Cocesna.Tipo.Repository.TipoRepository;
import Api.Cocesna.Vehiculo.DTO.VehiculoDTO;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VehiculoFichaTecnicaTest {

    private VehiculoRepository repo;
    private AreaRepository areaRepo;
    private VehiculoService service;
    private AreaEntity area;

    @BeforeEach
    void setUp() {
        repo = mock(VehiculoRepository.class);
        areaRepo = mock(AreaRepository.class);
        service = new VehiculoService(repo, mock(TipoRepository.class), mock(AccidenteRepository.class), mock(CombustibleRepository.class),
                mock(RegistromantenimientoRepository.class), mock(DetallemantenimientoRepository.class), mock(CloudinaryService.class), areaRepo);
        area = new AreaEntity();
        area.setIdArea(4);
        area.setNombre("Electromecánica");
        when(areaRepo.getReferenceById(4)).thenReturn(area);
        when(repo.save(any(VehiculoEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private VehiculoDTO ficha() {
        VehiculoDTO d = new VehiculoDTO();
        d.setPlaca("MI-1510");
        d.setAnio(2018);
        d.setKilometraje(1000.0);
        d.setNumerovin("8AJFS8CD601217935");
        d.setEstado("Operativo");
        d.setFkArea(4);
        d.setColor("Blanco");
        d.setNumeroMotor("2kdu963846");
        d.setCilindros(4);
        d.setCilindrada(2.8);
        d.setTransmision("manual");
        d.setTraccion("4x4");
        d.setCabina("Doble cabina");
        d.setPresionLlantas(35);
        d.setMedidaLlantas("255/70r17 a/t");
        return d;
    }

    @Test
    @DisplayName("Al registrar un vehículo se guardan los datos de la ficha técnica normalizados")
    void altaGuardaFicha() {
        VehiculoEntity e = service.convertirAEntity(ficha());
        assertSame(area, e.getArea());
        assertEquals("Blanco", e.getColor());
        assertEquals("2KDU963846", e.getNumeroMotor());
        assertEquals(4, e.getCilindros());
        assertEquals(2.8, e.getCilindrada(), 0.001);
        assertEquals("Manual", e.getTransmision());
        assertEquals("4X4", e.getTraccion());
        assertEquals("Doble cabina", e.getCabina());
        assertEquals(35, e.getPresionLlantas());
        assertEquals("255/70R17 A/T", e.getMedidaLlantas());
    }

    @Test
    @DisplayName("La transmisión automática se guarda con tilde, sin importar cómo se escriba")
    void transmisionAutomatica() {
        assertEquals("Automática", VehiculoService.normalizarTransmision("automatica"));
        assertEquals("Automática", VehiculoService.normalizarTransmision("Automática"));
        assertNull(VehiculoService.normalizarTransmision("  "));
    }

    @Test
    @DisplayName("Una edición completa sin datos de ficha no borra los que ya estaban (cliente viejo)")
    void putNoBorraLoGuardado() {
        VehiculoEntity e = service.convertirAEntity(ficha());
        VehiculoDTO soloBasico = new VehiculoDTO();
        service.aplicarFichaTecnica(e, soloBasico, true);
        assertSame(area, e.getArea());
        assertEquals("Blanco", e.getColor());
        assertEquals("2KDU963846", e.getNumeroMotor());
        assertEquals(35, e.getPresionLlantas());
    }

    @Test
    @DisplayName("PATCH con el campo en null sí vacía el dato")
    void patchVaciaDatos() {
        VehiculoEntity e = service.convertirAEntity(ficha());
        e.setIdVehiculo(9);
        when(repo.findById(9)).thenReturn(Optional.of(e));
        Map<String, Object> campos = new HashMap<>();
        campos.put("color", null);
        campos.put("fkArea", null);
        campos.put("cilindros", 6);
        service.actualizarParcial(9, campos);
        assertNull(e.getColor());
        assertNull(e.getArea());
        assertEquals(6, e.getCilindros());
        assertEquals("2KDU963846", e.getNumeroMotor());
    }

    @Test
    @DisplayName("PATCH rechaza tracción, cilindros y presión fuera de rango")
    void patchValida() {
        VehiculoEntity e = service.convertirAEntity(ficha());
        when(repo.findById(9)).thenReturn(Optional.of(e));
        assertThrows(IllegalArgumentException.class, () -> service.actualizarParcial(9, Map.of("traccion", "6X6")));
        assertThrows(IllegalArgumentException.class, () -> service.actualizarParcial(9, Map.of("cilindros", 20)));
        assertThrows(IllegalArgumentException.class, () -> service.actualizarParcial(9, Map.of("presionLlantas", 0)));
    }

    @Test
    @DisplayName("La fecha de la ficha no puede ser futura")
    void fechaFichaFutura() {
        VehiculoDTO d = ficha();
        d.setFechaFicha(Date.from(LocalDate.now().plusDays(2).atStartOfDay(ZoneId.systemDefault()).toInstant()));
        assertThrows(IllegalArgumentException.class, () -> service.aplicarFichaTecnica(new VehiculoEntity(), d, false));
        d.setFechaFicha(Date.from(LocalDate.of(2024, 5, 22).atStartOfDay(ZoneId.systemDefault()).toInstant()));
        assertDoesNotThrow(() -> service.aplicarFichaTecnica(new VehiculoEntity(), d, false));
    }

    @Test
    @DisplayName("El DTO que sale trae el área y los datos de la ficha")
    void dtoConFicha() {
        VehiculoEntity e = service.convertirAEntity(ficha());
        e.setIdVehiculo(3);
        VehiculoDTO d = service.convertirADTO(e);
        assertEquals(4, d.getFkArea());
        assertEquals("Electromecánica", d.getNombreArea());
        assertEquals("Blanco", d.getColor());
        assertEquals("4X4", d.getTraccion());
        assertEquals("255/70R17 A/T", d.getMedidaLlantas());
    }
}
