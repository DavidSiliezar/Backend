package ApiFleetManager.FleetManager.Authentication.Service;

import ApiFleetManager.FleetManager.Authentication.DTO.FirstUserRegisterDTO;
import ApiFleetManager.FleetManager.Authentication.DTO.FirstUserSendCodeDTO;
import ApiFleetManager.FleetManager.Authentication.DTO.VerifyResetCodeDTO;
import ApiFleetManager.FleetManager.Email.EmailService;
import ApiFleetManager.FleetManager.Rol.Entity.RolEntity;
import ApiFleetManager.FleetManager.Rol.Repository.RolRepository;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Usuario.Repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FirstUserServiceTest {

    @Mock
    private UsuarioRepository usuarioRepo;

    @Mock
    private RolRepository rolRepo;

    @Mock
    private EmailService emailService;

    private PasswordEncoder passwordEncoder;
    private FirstUserService firstUserService;

    private final String testCorreo = "admin@fleetmanager.com";

    @BeforeEach
    void setUp() {
        passwordEncoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        firstUserService = new FirstUserService(usuarioRepo, rolRepo, passwordEncoder, emailService);
    }

    private FirstUserSendCodeDTO crearSendDto() {
        FirstUserSendCodeDTO sendDto = new FirstUserSendCodeDTO();
        sendDto.setNombre("Admin");
        sendDto.setApellido("Root");
        sendDto.setDui("12345678-9");
        sendDto.setTelefono("7777-8888");
        sendDto.setCorreo(testCorreo);
        return sendDto;
    }

    @Test
    @DisplayName("Debe rechazar registro de primer usuario con contraseña insegura")
    void testRegistrarPrimerUsuarioClaveInsegura() {
        when(usuarioRepo.count()).thenReturn(0L);

        // 1. Solicitar código
        firstUserService.solicitarCodigo(crearSendDto());

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviarCodigoPrimerUsuario(eq(testCorreo), captor.capture(), eq("Admin"));
        String codigo = captor.getValue();

        // 2. Verificar código
        firstUserService.verificarCodigo(new VerifyResetCodeDTO(testCorreo, codigo));

        // 3. Intentar registrar con contraseña sin mayúscula ni símbolo
        FirstUserRegisterDTO regDto = new FirstUserRegisterDTO();
        regDto.setCorreo(testCorreo);
        regDto.setCodigo(codigo);
        regDto.setPassword("clavesimple123");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                firstUserService.registrarPrimerUsuario(regDto));

        assertTrue(ex.getMessage().contains("al menos 8 caracteres"));
    }

    @Test
    @DisplayName("Debe registrar primer usuario exitosamente con contraseña segura")
    void testRegistrarPrimerUsuarioClaveSegura() {
        when(usuarioRepo.count()).thenReturn(0L);

        RolEntity rolAdmin = new RolEntity();
        rolAdmin.setIdRol(1);
        rolAdmin.setNombrerol("Administrador");
        when(rolRepo.findByNombrerol("Administrador")).thenReturn(java.util.List.of(rolAdmin));
        when(usuarioRepo.save(any(UsuarioEntity.class))).thenAnswer(inv -> {
            UsuarioEntity u = inv.getArgument(0);
            u.setIdUsuario(1);
            return u;
        });

        // 1. Solicitar código
        firstUserService.solicitarCodigo(crearSendDto());

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviarCodigoPrimerUsuario(eq(testCorreo), captor.capture(), eq("Admin"));
        String codigo = captor.getValue();

        // 2. Verificar código
        firstUserService.verificarCodigo(new VerifyResetCodeDTO(testCorreo, codigo));

        // 3. Registrar con clave segura
        FirstUserRegisterDTO regDto = new FirstUserRegisterDTO();
        regDto.setCorreo(testCorreo);
        regDto.setCodigo(codigo);
        regDto.setPassword("AdminRoot2026!");

        var resp = firstUserService.registrarPrimerUsuario(regDto);
        assertTrue(resp.isSuccess());
        assertNotNull(resp.getData());
        assertTrue(passwordEncoder.matches("AdminRoot2026!", resp.getData().getPasswordhash()));
    }
}
