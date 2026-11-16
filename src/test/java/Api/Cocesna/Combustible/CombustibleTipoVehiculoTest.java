package Api.Cocesna.Combustible;

import Api.Cocesna.Combustible.DTO.CombustibleDTO;
import Api.Cocesna.Combustible.Entity.CombustibleEntity;
import Api.Cocesna.Combustible.Repository.CombustibleRepository;
import Api.Cocesna.Combustible.Service.CombustibleService;
import Api.Cocesna.Config.CloudinaryService;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import Api.Cocesna.Vehiculo.Entity.VehiculoEntity;
import Api.Cocesna.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CombustibleTipoVehiculoTest {

    private CombustibleRepository repo;
    private VehiculoRepository vehiculoRepo;
    private UsuarioRepository usuarioRepo;
    private CombustibleService service;
    private Api.Cocesna.Vale.Repository.SolicitudValeRepository valeRepo;
    private VehiculoEntity vehiculo;

    @BeforeEach
    void setUp() {
        repo = mock(CombustibleRepository.class);
        vehiculoRepo = mock(VehiculoRepository.class);
        usuarioRepo = mock(UsuarioRepository.class);
        valeRepo = mock(Api.Cocesna.Vale.Repository.SolicitudValeRepository.class);
        when(valeRepo.primeraAprobacion(7)).thenReturn(new java.util.Date(0));
        when(valeRepo.aprobadoPorVehiculo(7)).thenReturn(java.math.BigDecimal.valueOf(500));
        when(repo.gastadoDesde(any(), any())).thenReturn(0.0);
        service = new CombustibleService(repo, vehiculoRepo, usuarioRepo, mock(CloudinaryService.class),
                mock(Api.Cocesna.Notificacion.Service.NotificacionService.class), valeRepo);

        vehiculo = new VehiculoEntity();
        vehiculo.setIdVehiculo(7);
        vehiculo.setPlaca("P123-456");
        vehiculo.setKilometraje(1000.0);
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setNombre("Ana");
        usuario.setApellido("Lopez");

        when(vehiculoRepo.getReferenceById(7)).thenReturn(vehiculo);
        when(usuarioRepo.getReferenceById(3)).thenReturn(usuario);
        when(repo.save(any(CombustibleEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private CombustibleDTO carga(String tipo) {
        CombustibleDTO dto = new CombustibleDTO();
        dto.setCosto(45.0);
        dto.setImagenfactura("factura.jpg");
        dto.setTipocombustible(tipo);
        dto.setFkVehiculo(7);
        dto.setFkUsuario(3);
        return dto;
    }

    @Test
    @DisplayName("Un vehículo diésel solo admite cargas de diésel")
    void vehiculoDieselRechazaGasolina() {
        vehiculo.setTipocombustible("Diésel");
        assertThrows(IllegalArgumentException.class, () -> service.insertarDatos(carga("Gasolina Regular"), null));
        assertThrows(IllegalArgumentException.class, () -> service.insertarDatos(carga("Gasolina Súper"), null));
        assertDoesNotThrow(() -> service.insertarDatos(carga("Diésel"), null));
    }

    @Test
    @DisplayName("Un vehículo de gasolina admite regular o súper y rechaza diésel")
    void vehiculoGasolinaRechazaDiesel() {
        vehiculo.setTipocombustible("Gasolina");
        assertThrows(IllegalArgumentException.class, () -> service.insertarDatos(carga("Diésel"), null));
        assertDoesNotThrow(() -> service.insertarDatos(carga("Gasolina Regular"), null));
        assertDoesNotThrow(() -> service.insertarDatos(carga("Gasolina Súper"), null));
    }

    @Test
    @DisplayName("Un vehículo sin tipo definido no restringe la carga")
    void vehiculoSinTipoNoRestringe() {
        vehiculo.setTipocombustible(null);
        assertDoesNotThrow(() -> service.insertarDatos(carga("Diésel"), null));
        assertDoesNotThrow(() -> service.insertarDatos(carga("Gasolina Súper"), null));
    }

    @Test
    @DisplayName("El mensaje de rechazo identifica el vehículo y el tipo")
    void mensajeDeRechazo() {
        vehiculo.setTipocombustible("Diésel");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.insertarDatos(carga("Gasolina Regular"), null));
        assertEquals("El vehículo P123-456 utiliza Diésel y no admite cargas de Gasolina Regular", ex.getMessage());
    }
}
