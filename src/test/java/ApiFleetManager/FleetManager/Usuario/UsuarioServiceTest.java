package ApiFleetManager.FleetManager.Usuario;

import ApiFleetManager.FleetManager.Rol.Entity.RolEntity;
import ApiFleetManager.FleetManager.Rol.Repository.RolRepository;
import ApiFleetManager.FleetManager.Usuario.DTO.UsuarioDTO;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Usuario.Repository.UsuarioRepository;
import ApiFleetManager.FleetManager.Usuario.Service.UsuarioService;
import ApiFleetManager.FleetManager.Config.CloudinaryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.multipart.MultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository repo;

    @Mock
    private RolRepository rolRepo;

    @Mock
    private CloudinaryService cloudinaryService;

    @Mock
    private ApiFleetManager.FleetManager.Asignacionvehiculo.Repository.AsignacionvehiculoRepository asignacionRepo;

    @Mock
    private ApiFleetManager.FleetManager.Accidente.Repository.AccidenteRepository accidenteRepo;

    @Mock
    private ApiFleetManager.FleetManager.Combustible.Repository.CombustibleRepository combustibleRepo;

    @Mock
    private ApiFleetManager.FleetManager.Registromantenimiento.Repository.RegistromantenimientoRepository mantenimientoRepo;

    private PasswordEncoder passwordEncoder;
    private UsuarioService usuarioService;

    @BeforeEach
    void setUp() {
        passwordEncoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        usuarioService = new UsuarioService(repo, rolRepo, passwordEncoder, cloudinaryService, null, asignacionRepo, accidenteRepo, combustibleRepo, mantenimientoRepo);
    }

    @Test
    @DisplayName("Debe guardar usuario con contraseña hasheada en Argon2id")
    void testInsertarUsuarioConArgon2() throws Exception {
        UsuarioDTO inputDto = new UsuarioDTO();
        inputDto.setNombre("Carlos");
        inputDto.setApellido("Perez");
        inputDto.setCarnet("CP202401");
        inputDto.setDui("12345678-9");
        inputDto.setTelefono("7777-8888");
        inputDto.setCorreo("carlos.perez@empresa.com");
        inputDto.setPasswordhash("ClaveSegura2026!");
        inputDto.setFkRol(1);

        RolEntity rol = new RolEntity();
        rol.setIdRol(1);
        rol.setNombrerol("Administrador");

        when(rolRepo.getReferenceById(1)).thenReturn(rol);
        when(repo.save(any(UsuarioEntity.class))).thenAnswer(invocation -> {
            UsuarioEntity entityToSave = invocation.getArgument(0);
            entityToSave.setIdUsuario(10);
            return entityToSave;
        });

        UsuarioDTO result = usuarioService.insertarDatos(inputDto, null);

        assertNotNull(result);
        assertEquals(10, result.getIdUsuario());
        assertNotNull(result.getPasswordhash());
        assertTrue(result.getPasswordhash().startsWith("$argon2id$"), "La contraseña guardada debe ser un hash Argon2id");
        assertTrue(passwordEncoder.matches("ClaveSegura2026!", result.getPasswordhash()), "La contraseña debe coincidir con el texto original");
        assertEquals("Administrador", result.getNombreRol());

        verify(repo, times(1)).save(any(UsuarioEntity.class));
    }

    @Test
    @DisplayName("Debe rechazar inserción de usuario si la contraseña es insegura")
    void testInsertarUsuarioClaveInseguraRechaza() {
        UsuarioDTO inputDto = new UsuarioDTO();
        inputDto.setNombre("Carlos");
        inputDto.setApellido("Perez");
        inputDto.setCarnet("CP202401");
        inputDto.setDui("12345678-9");
        inputDto.setTelefono("7777-8888");
        inputDto.setCorreo("carlos.perez@empresa.com");
        inputDto.setPasswordhash("simple123");
        inputDto.setFkRol(1);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                usuarioService.insertarDatos(inputDto, null));

        assertTrue(ex.getMessage().contains("al menos 8 caracteres"));
    }

    @Test
    @DisplayName("Debe eliminar conductor y limpiar sus dependencias correctamente")
    void testEliminarConductorExitoso() {
        UsuarioEntity conductor = new UsuarioEntity();
        conductor.setIdUsuario(33);
        conductor.setNombre("Juan");
        conductor.setApellido("Insano");

        RolEntity rolConductor = new RolEntity();
        rolConductor.setIdRol(2);
        rolConductor.setNombrerol("Conductor");
        conductor.setRol(rolConductor);

        when(repo.findById(33)).thenReturn(java.util.Optional.of(conductor));

        boolean resultado = usuarioService.eliminarInfo(33);

        assertTrue(resultado);
        verify(mantenimientoRepo, times(1)).desvincularAccidentesPorUsuarioId(33);
        verify(accidenteRepo, times(1)).deleteByUsuarioId(33);
        verify(combustibleRepo, times(1)).deleteByUsuarioId(33);
        verify(asignacionRepo, times(1)).deleteByUsuarioId(33);
        verify(repo, times(1)).deleteById(33);
    }
}
