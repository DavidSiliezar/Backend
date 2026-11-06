package ApiFleetManager.FleetManager.Combustible;

import ApiFleetManager.FleetManager.Combustible.DTO.CombustibleDTO;
import ApiFleetManager.FleetManager.Combustible.Entity.CombustibleEntity;
import ApiFleetManager.FleetManager.Combustible.Repository.CombustibleRepository;
import ApiFleetManager.FleetManager.Combustible.Service.CombustibleService;
import ApiFleetManager.FleetManager.Config.CloudinaryService;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Usuario.Repository.UsuarioRepository;
import ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity;
import ApiFleetManager.FleetManager.Vehiculo.Repository.VehiculoRepository;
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
    private VehiculoEntity vehiculo;

    @BeforeEach
    void setUp() {
        repo = mock(CombustibleRepository.class);
        vehiculoRepo = mock(VehiculoRepository.class);
        usuarioRepo = mock(UsuarioRepository.class);
        service = new CombustibleService(repo, vehiculoRepo, usuarioRepo, mock(CloudinaryService.class),
                mock(ApiFleetManager.FleetManager.Notificacion.Service.NotificacionService.class));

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
        dto.setGalonestotales(10.0);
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
