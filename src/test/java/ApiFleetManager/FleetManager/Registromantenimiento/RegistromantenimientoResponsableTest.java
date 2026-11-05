package ApiFleetManager.FleetManager.Registromantenimiento;

import ApiFleetManager.FleetManager.Accidente.Repository.AccidenteRepository;
import ApiFleetManager.FleetManager.Config.CloudinaryService;
import ApiFleetManager.FleetManager.Estadomantenimiento.Repository.EstadomantenimientoRepository;
import ApiFleetManager.FleetManager.Prioridadmantenimiento.Repository.PrioridadmantenimientoRepository;
import ApiFleetManager.FleetManager.Registromantenimiento.DTO.RegistromantenimientoDTO;
import ApiFleetManager.FleetManager.Registromantenimiento.Entity.RegistromantenimientoEntity;
import ApiFleetManager.FleetManager.Registromantenimiento.Repository.RegistromantenimientoRepository;
import ApiFleetManager.FleetManager.Registromantenimiento.Service.RegistromantenimientoService;
import ApiFleetManager.FleetManager.Taller.Repository.TallerRepository;
import ApiFleetManager.FleetManager.Tipomantenimiento.Repository.TipomantenimientoRepository;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Usuario.Repository.UsuarioRepository;
import ApiFleetManager.FleetManager.Vehiculo.Repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RegistromantenimientoResponsableTest {

    private RegistromantenimientoRepository repo;
    private UsuarioRepository usuarioRepo;
    private RegistromantenimientoService service;

    @BeforeEach
    void setUp() {
        repo = mock(RegistromantenimientoRepository.class);
        usuarioRepo = mock(UsuarioRepository.class);
        service = new RegistromantenimientoService(repo, mock(VehiculoRepository.class), mock(TallerRepository.class),
                mock(TipomantenimientoRepository.class), mock(AccidenteRepository.class), mock(EstadomantenimientoRepository.class),
                mock(PrioridadmantenimientoRepository.class), mock(CloudinaryService.class), usuarioRepo);

        UsuarioEntity sesion = new UsuarioEntity();
        sesion.setIdUsuario(5);
        sesion.setNombre("Carlos");
        sesion.setApellido("Mejia");
        when(usuarioRepo.findByCorreoIgnoreCase("tecnico@cocesna.org")).thenReturn(Optional.of(sesion));
        when(usuarioRepo.findByCorreoIgnoreCase("nadie@cocesna.org")).thenReturn(Optional.empty());
        when(repo.save(any(RegistromantenimientoEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private RegistromantenimientoDTO dto() {
        RegistromantenimientoDTO dto = new RegistromantenimientoDTO();
        dto.setFechaentrada(new Date());
        dto.setFkResponsable(999);
        return dto;
    }

    @Test
    @DisplayName("El responsable se toma de la sesión y no del cuerpo de la petición")
    void responsableDesdeSesion() throws Exception {
        RegistromantenimientoDTO resultado = service.insertarDatos(dto(), null, "tecnico@cocesna.org");
        assertEquals(5, resultado.getFkResponsable());
        assertEquals("Carlos Mejia", resultado.getNombreResponsable());
    }

    @Test
    @DisplayName("Si la sesión no corresponde a un usuario el responsable queda vacío")
    void responsableDesconocido() throws Exception {
        RegistromantenimientoDTO resultado = service.insertarDatos(dto(), null, "nadie@cocesna.org");
        assertNull(resultado.getFkResponsable());
        assertNull(resultado.getNombreResponsable());
    }

    @Test
    @DisplayName("Al editar no se reemplaza un responsable ya registrado")
    void edicionConservaResponsable() throws Exception {
        UsuarioEntity original = new UsuarioEntity();
        original.setIdUsuario(1);
        original.setNombre("Original");
        original.setApellido("Responsable");
        RegistromantenimientoEntity existente = new RegistromantenimientoEntity();
        existente.setResponsable(original);
        existente.setFechaentrada(new Date());
        when(repo.findById(10)).thenReturn(Optional.of(existente));

        RegistromantenimientoDTO resultado = service.actualizarInfo(10, dto(), null, "tecnico@cocesna.org");
        assertEquals(1, resultado.getFkResponsable());
    }

    @Test
    @DisplayName("Al editar un registro antiguo sin responsable se asigna el de la sesión")
    void edicionAsignaResponsableFaltante() throws Exception {
        RegistromantenimientoEntity existente = new RegistromantenimientoEntity();
        existente.setFechaentrada(new Date());
        when(repo.findById(11)).thenReturn(Optional.of(existente));

        RegistromantenimientoDTO resultado = service.actualizarInfo(11, dto(), null, "tecnico@cocesna.org");
        assertEquals(5, resultado.getFkResponsable());
    }

    @Test
    @DisplayName("PATCH (completar/denegar) asigna el responsable de la sesión si el registro no tenía")
    void patchAsignaResponsableFaltante() {
        RegistromantenimientoEntity existente = new RegistromantenimientoEntity();
        existente.setFechaentrada(new Date());
        when(repo.findById(12)).thenReturn(Optional.of(existente));

        RegistromantenimientoDTO resultado = service.actualizarParcial(12, java.util.Map.of("observaciones", "ok"), "tecnico@cocesna.org");
        assertEquals(5, resultado.getFkResponsable());
        assertEquals("Carlos Mejia", resultado.getNombreResponsable());
    }

    @Test
    @DisplayName("PATCH no reemplaza un responsable ya registrado ni acepta uno enviado en el cuerpo")
    void patchConservaResponsable() {
        UsuarioEntity original = new UsuarioEntity();
        original.setIdUsuario(1);
        original.setNombre("Original");
        original.setApellido("Responsable");
        RegistromantenimientoEntity existente = new RegistromantenimientoEntity();
        existente.setResponsable(original);
        existente.setFechaentrada(new Date());
        when(repo.findById(13)).thenReturn(Optional.of(existente));

        RegistromantenimientoDTO resultado = service.actualizarParcial(13, java.util.Map.of("fkResponsable", 999, "observaciones", "x"), "tecnico@cocesna.org");
        assertEquals(1, resultado.getFkResponsable());
    }
}
