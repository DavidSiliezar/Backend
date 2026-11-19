package Api.Cocesna.Factura;

import Api.Cocesna.Combustible.Repository.CombustibleRepository;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Factura.DTO.FacturaCombustibleDTO;
import Api.Cocesna.Factura.Entity.FacturaCombustibleEntity;
import Api.Cocesna.Factura.Repository.FacturaCombustibleRepository;
import Api.Cocesna.Factura.Service.FacturaCombustibleService;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

class FacturaCombustibleServiceTest {

    private FacturaCombustibleRepository repo;
    private VehiculoRepository vehiculoRepo;
    private UsuarioRepository usuarioRepo;
    private CombustibleRepository combustibleRepo;
    private FacturaCombustibleService service;

    @BeforeEach
    void setUp() {
        repo = mock(FacturaCombustibleRepository.class);
        vehiculoRepo = mock(VehiculoRepository.class);
        usuarioRepo = mock(UsuarioRepository.class);
        combustibleRepo = mock(CombustibleRepository.class);
        service = new FacturaCombustibleService(repo, vehiculoRepo, usuarioRepo, combustibleRepo);

        VehiculoEntity v = new VehiculoEntity();
        v.setIdVehiculo(7);
        v.setPlaca("MI-2150");
        when(vehiculoRepo.findById(7)).thenReturn(Optional.of(v));
        when(usuarioRepo.findByCorreoIgnoreCase(any())).thenReturn(Optional.empty());
        when(repo.save(any(FacturaCombustibleEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(combustibleRepo.sumaCargasEntre(anyInt(), any(), any())).thenReturn(55.0);
    }

    /** Factura real 18154: 12.4325 gal x 4.1239 + Fovial 2.4865 + Cotrans 1.2433 = 55.00. */
    private FacturaCombustibleDTO factura18154() {
        FacturaCombustibleDTO d = new FacturaCombustibleDTO();
        d.setNumeroFactura("18154");
        d.setFechaEmision(LocalDate.of(2026, 9, 28));
        d.setIdVehiculo(7);
        d.setTipoCombustible("Diesel");
        d.setGalones(new BigDecimal("12.4325"));
        d.setPrecioGalon(new BigDecimal("4.1239"));
        d.setFovial(new BigDecimal("2.4865"));
        d.setCotrans(new BigDecimal("1.2433"));
        d.setTotal(new BigDecimal("55.00"));
        d.setCupones("AC10042 al AC10043");
        return d;
    }

    @Test
    @DisplayName("La factura real 18154 se registra y cuadra con las cargas de $55")
    void registraFacturaReal() {
        FacturaCombustibleDTO guardada = service.crear(factura18154(), "asistente@cocesna.org");
        assertEquals("18154", guardada.getNumeroFactura());
        assertEquals("MI-2150", guardada.getPlaca());
        assertEquals(new BigDecimal("55.00"), guardada.getTotal());
        assertEquals(new BigDecimal("55.00"), guardada.getSumaCargas());
        assertTrue(guardada.getCoincideConCargas());
    }

    @Test
    @DisplayName("Si las cargas no suman el total, lo indica con la diferencia")
    void avisaDiferenciaConCargas() {
        when(combustibleRepo.sumaCargasEntre(anyInt(), any(), any())).thenReturn(45.0);
        FacturaCombustibleDTO guardada = service.crear(factura18154(), "x@x.com");
        assertFalse(guardada.getCoincideConCargas());
        assertEquals(new BigDecimal("10.00"), guardada.getDiferenciaCargas());
    }

    @Test
    @DisplayName("Rechaza una factura cuyo total no cuadra con galones, precio, Fovial y Cotrans")
    void rechazaTotalQueNoCuadra() {
        FacturaCombustibleDTO d = factura18154();
        d.setTotal(new BigDecimal("60.00"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.crear(d, "x@x.com"));
        assertTrue(e.getMessage().contains("no concuerda"));
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("Acepta redondeos de hasta cinco centavos")
    void aceptaRedondeoPequeno() {
        FacturaCombustibleDTO d = factura18154();
        d.setTotal(new BigDecimal("55.03"));
        assertDoesNotThrow(() -> service.crear(d, "x@x.com"));
    }

    @Test
    @DisplayName("No permite repetir el numero de factura")
    void rechazaNumeroRepetido() {
        when(repo.existsByNumeroFacturaIgnoreCase("18154")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.crear(factura18154(), "x@x.com"));
    }

    @Test
    @DisplayName("No permite una fecha futura")
    void rechazaFechaFutura() {
        FacturaCombustibleDTO d = factura18154();
        d.setFechaEmision(LocalDate.now().plusDays(1));
        assertThrows(IllegalArgumentException.class, () -> service.crear(d, "x@x.com"));
    }

    @Test
    @DisplayName("La placa debe existir")
    void rechazaPlacaInexistente() {
        FacturaCombustibleDTO d = factura18154();
        d.setIdVehiculo(99);
        when(vehiculoRepo.findById(99)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.crear(d, "x@x.com"));
    }

    @Test
    @DisplayName("Al editar se puede conservar el mismo numero, pero no tomar el de otra factura")
    void editarValidaNumero() {
        FacturaCombustibleEntity existente = new FacturaCombustibleEntity();
        existente.setIdFactura(1);
        existente.setVehiculo(vehiculoRepo.findById(7).get());
        existente.setFechaEmision(LocalDate.of(2026, 9, 28));
        existente.setTotal(new BigDecimal("55.00"));
        when(repo.findById(1)).thenReturn(Optional.of(existente));
        when(repo.findByNumeroFacturaIgnoreCase("18154")).thenReturn(Optional.of(existente));
        assertDoesNotThrow(() -> service.actualizar(1, factura18154()));

        FacturaCombustibleEntity otra = new FacturaCombustibleEntity();
        otra.setIdFactura(2);
        when(repo.findByNumeroFacturaIgnoreCase("18154")).thenReturn(Optional.of(otra));
        assertThrows(IllegalArgumentException.class, () -> service.actualizar(1, factura18154()));
    }
}
