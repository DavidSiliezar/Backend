package ApiFleetManager.FleetManager.Notificacion;

import ApiFleetManager.FleetManager.Combustible.Entity.CombustibleEntity;
import ApiFleetManager.FleetManager.Combustible.Repository.CombustibleRepository;
import ApiFleetManager.FleetManager.Combustible.Service.CombustibleService;
import ApiFleetManager.FleetManager.Config.CloudinaryService;
import ApiFleetManager.FleetManager.Notificacion.DTO.EdicionGalonajeDTO;
import ApiFleetManager.FleetManager.Notificacion.DTO.SolicitudCreditoDTO;
import ApiFleetManager.FleetManager.Notificacion.Entity.NotificacionEntity;
import ApiFleetManager.FleetManager.Notificacion.Repository.NotificacionRepository;
import ApiFleetManager.FleetManager.Notificacion.Service.NotificacionService;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Usuario.Repository.UsuarioRepository;
import ApiFleetManager.FleetManager.Vehiculo.Entity.VehiculoEntity;
import ApiFleetManager.FleetManager.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import ApiFleetManager.FleetManager.Notificacion.Repository.PushSuscripcionRepository;
import ApiFleetManager.FleetManager.Notificacion.Service.PushService;
import org.springframework.security.access.AccessDeniedException;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EdicionGalonajeYSolicitudTest {

    private CombustibleRepository combustibleRepo;
    private UsuarioRepository usuarioRepo;
    private NotificacionRepository notificacionRepo;
    private CombustibleService combustibleService;
    private NotificacionService notificacionService;
    private UsuarioEntity conductor;
    private UsuarioEntity admin;
    private UsuarioEntity tecnico;
    private CombustibleEntity carga;

    private static UsuarioEntity usuario(int id, String nombre, String apellido, String correo) {
        UsuarioEntity u = new UsuarioEntity();
        u.setIdUsuario(id);
        u.setNombre(nombre);
        u.setApellido(apellido);
        u.setCorreo(correo);
        return u;
    }

    @BeforeEach
    void setUp() {
        combustibleRepo = mock(CombustibleRepository.class);
        usuarioRepo = mock(UsuarioRepository.class);
        notificacionRepo = mock(NotificacionRepository.class);
        notificacionService = new NotificacionService(notificacionRepo, mock(PushSuscripcionRepository.class), usuarioRepo, mock(PushService.class));
        when(notificacionRepo.save(any(NotificacionEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        combustibleService = new CombustibleService(combustibleRepo, mock(VehiculoRepository.class), usuarioRepo,
                mock(CloudinaryService.class), notificacionService);

        conductor = usuario(3, "Ana", "Lopez", "ana@cocesna.org");
        admin = usuario(1, "David", "Admin", "admin@cocesna.org");
        tecnico = usuario(2, "Tito", "Tecnico", "tecnico@cocesna.org");

        VehiculoEntity vehiculo = new VehiculoEntity();
        vehiculo.setIdVehiculo(7);
        vehiculo.setPlaca("P123-456");

        carga = new CombustibleEntity();
        carga.setIdCombustible(12);
        carga.setGalonestotales(10.0);
        carga.setCosto(48.0);
        carga.setEstado("Aprobado");
        carga.setEstacion("Texaco");
        carga.setFechacarga(new Date());
        carga.setVehiculo(vehiculo);
        carga.setUsuario(conductor);

        when(usuarioRepo.findByCorreoIgnoreCase("ana@cocesna.org")).thenReturn(Optional.of(conductor));
        when(usuarioRepo.findByCorreoIgnoreCase("otro@cocesna.org")).thenReturn(Optional.of(usuario(9, "Otro", "Conductor", "otro@cocesna.org")));
        when(usuarioRepo.findByRol_NombrerolIn(NotificacionService.ROLES_GESTION)).thenReturn(List.of(admin, tecnico));
        when(combustibleRepo.findById(12)).thenReturn(Optional.of(carga));
        when(combustibleRepo.save(any(CombustibleEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private EdicionGalonajeDTO edicion(double galones, String motivo) {
        EdicionGalonajeDTO dto = new EdicionGalonajeDTO();
        dto.setGalones(galones);
        dto.setMotivo(motivo);
        return dto;
    }

    @Test
    @DisplayName("El conductor edita el galonaje de su carga y se avisa al administrador y al técnico con el cambio")
    void edicionAvisaAGestionConValorAnteriorYNuevo() {
        combustibleService.editarGalonajeConductor(12, edicion(12.5, "Error de dedo"), "ana@cocesna.org");

        assertEquals(12.5, carga.getGalonestotales());
        assertEquals(48.0, carga.getCosto(), "El costo pagado no cambia");

        ArgumentCaptor<NotificacionEntity> captor = ArgumentCaptor.forClass(NotificacionEntity.class);
        verify(notificacionRepo, times(2)).save(captor.capture());
        List<NotificacionEntity> avisos = captor.getAllValues();
        assertEquals(List.of(admin, tecnico), avisos.stream().map(NotificacionEntity::getUsuario).toList());
        NotificacionEntity aviso = avisos.get(0);
        assertEquals(NotificacionService.TIPO_EDICION_GALONAJE, aviso.getTipo());
        assertEquals("combustible.html", aviso.getUrl());
        assertTrue(aviso.getMensaje().contains("Ana Lopez"), aviso.getMensaje());
        assertTrue(aviso.getMensaje().contains("de 10.00 gal a 12.50 gal"), aviso.getMensaje());
        assertTrue(aviso.getMensaje().contains("P123-456"), aviso.getMensaje());
        assertTrue(aviso.getMensaje().contains("Motivo: Error de dedo"), aviso.getMensaje());
    }

    @Test
    @DisplayName("Un conductor no puede editar la carga de otro, ni dejar el mismo valor, ni tocar una rechazada")
    void edicionRechazaCasosInvalidos() {
        assertThrows(AccessDeniedException.class, () -> combustibleService.editarGalonajeConductor(12, edicion(11, null), "otro@cocesna.org"));
        assertThrows(IllegalArgumentException.class, () -> combustibleService.editarGalonajeConductor(12, edicion(10.0, null), "ana@cocesna.org"));
        carga.setEstado("Rechazado");
        assertThrows(IllegalArgumentException.class, () -> combustibleService.editarGalonajeConductor(12, edicion(11, null), "ana@cocesna.org"));
        verify(notificacionRepo, never()).save(any());
        assertEquals(10.0, carga.getGalonestotales());
    }

    @Test
    @DisplayName("La solicitud de créditos no exige galonaje previo y avisa a los dos roles de gestión")
    void solicitudDeCreditoAvisaAGestion() {
        SolicitudCreditoDTO dto = new SolicitudCreditoDTO();
        dto.setGalones(15.0);
        dto.setMonto(75.0);
        dto.setMotivo("Viaje a sede regional");

        assertEquals(2, notificacionService.solicitarCredito(dto, "ana@cocesna.org"));

        ArgumentCaptor<NotificacionEntity> captor = ArgumentCaptor.forClass(NotificacionEntity.class);
        verify(notificacionRepo, times(2)).save(captor.capture());
        NotificacionEntity aviso = captor.getValue();
        assertEquals(NotificacionService.TIPO_SOLICITUD_CREDITO, aviso.getTipo());
        assertTrue(aviso.getMensaje().contains("15.00 gal / $75.00"), aviso.getMensaje());
        assertTrue(aviso.getMensaje().contains("Viaje a sede regional"), aviso.getMensaje());
    }

    @Test
    @DisplayName("La solicitud de créditos necesita monto o galones")
    void solicitudVaciaSeRechaza() {
        assertThrows(IllegalArgumentException.class, () -> notificacionService.solicitarCredito(new SolicitudCreditoDTO(), "ana@cocesna.org"));
        verify(notificacionRepo, never()).save(any());
    }
}
