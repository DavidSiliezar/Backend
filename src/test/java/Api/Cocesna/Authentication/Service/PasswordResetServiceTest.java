package Api.Cocesna.Authentication.Service;

import Api.Cocesna.Authentication.DTO.ForgotPasswordDTO;
import Api.Cocesna.Authentication.DTO.ResetPasswordDTO;
import Api.Cocesna.Authentication.DTO.VerifyResetCodeDTO;
import Api.Cocesna.Email.EmailService;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Response.ApiResponse;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UsuarioRepository usuarioRepo;

    @Mock
    private EmailService emailService;

    private PasswordEncoder passwordEncoder;
    private PasswordResetService resetService;

    private UsuarioEntity mockUsuario;
    private final String testCorreo = "test@fleetmanager.com";

    @BeforeEach
    void setUp() {
        passwordEncoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        resetService = new PasswordResetService(usuarioRepo, passwordEncoder, emailService);

        mockUsuario = new UsuarioEntity();
        mockUsuario.setIdUsuario(1);
        mockUsuario.setCorreo(testCorreo);
        mockUsuario.setNombre("Carlos");
        mockUsuario.setApellido("Perez");
        mockUsuario.setPasswordhash(passwordEncoder.encode("OldPassword123!"));
    }

    @Test
    @DisplayName("Paso 1: Solicitar código genera OTP de 6 dígitos y llama a EmailService")
    void testSolicitarRecuperacionSuccess() {
        when(usuarioRepo.findByCorreo(testCorreo.toLowerCase())).thenReturn(Optional.of(mockUsuario));

        ForgotPasswordDTO dto = new ForgotPasswordDTO(testCorreo);
        ApiResponse<Void> response = resetService.solicitarRecuperacion(dto);

        assertTrue(response.isSuccess());

        ArgumentCaptor<String> codigoCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService, times(1)).enviarCodigoRecuperacion(eq(testCorreo.toLowerCase()), codigoCaptor.capture(), eq("Carlos"));

        String codigoGenerado = codigoCaptor.getValue();
        assertNotNull(codigoGenerado);
        assertEquals(6, codigoGenerado.length());
        assertTrue(codigoGenerado.matches("\\d{6}"));
    }

    @Test
    @DisplayName("Paso 1: Correo no existente responde igual que uno existente y no envía correo")
    void testSolicitarRecuperacionCorreoNoRegistrado() {
        String correoNoExistente = "noexiste@fleetmanager.com";
        when(usuarioRepo.findByCorreo(correoNoExistente)).thenReturn(Optional.empty());
        when(usuarioRepo.findByCorreoIgnoreCase(correoNoExistente)).thenReturn(Optional.empty());
        when(usuarioRepo.findByCorreo(testCorreo)).thenReturn(Optional.of(mockUsuario));

        ApiResponse<Void> noExiste = resetService.solicitarRecuperacion(new ForgotPasswordDTO(correoNoExistente));
        ApiResponse<Void> existe = resetService.solicitarRecuperacion(new ForgotPasswordDTO(testCorreo));

        assertEquals(existe.isSuccess(), noExiste.isSuccess());
        assertEquals(existe.getMessage(), noExiste.getMessage());
        verify(emailService, times(1)).enviarCodigoRecuperacion(any(), any(), any());
    }

    @Test
    @DisplayName("Si el envío del correo falla, la respuesta sigue siendo la misma")
    void testFalloDeCorreoNoRevela() {
        when(usuarioRepo.findByCorreo(testCorreo)).thenReturn(Optional.of(mockUsuario));
        doThrow(new RuntimeException("SMTP caído")).when(emailService).enviarCodigoRecuperacion(any(), any(), any());
        assertEquals(PasswordResetService.MENSAJE_SOLICITUD, resetService.solicitarRecuperacion(new ForgotPasswordDTO(testCorreo)).getMessage());
    }

    @Test
    @DisplayName("Hay que esperar 60 segundos entre códigos y hay un máximo por hora que no se reinicia al pedir otro")
    void testLimitesDeSolicitud() {
        AuthServiceBloqueoTest.RelojDePrueba reloj = new AuthServiceBloqueoTest.RelojDePrueba();
        PasswordResetService servicio = new PasswordResetService(usuarioRepo, passwordEncoder, emailService, reloj);
        when(usuarioRepo.findByCorreo(testCorreo)).thenReturn(Optional.of(mockUsuario));
        ForgotPasswordDTO dto = new ForgotPasswordDTO(testCorreo);

        servicio.solicitarRecuperacion(dto);
        reloj.avanzar(java.time.Duration.ofSeconds(30));
        Api.Cocesna.Exception.NegocioException espera = assertThrows(Api.Cocesna.Exception.NegocioException.class, () -> servicio.solicitarRecuperacion(dto));
        assertTrue(espera.getMessage().contains("30 segundos"));

        for (int i = 2; i <= PasswordResetService.MAX_CODIGOS_POR_HORA; i++) {
            reloj.avanzar(java.time.Duration.ofSeconds(61));
            servicio.solicitarRecuperacion(dto);
        }
        reloj.avanzar(java.time.Duration.ofSeconds(61));
        Api.Cocesna.Exception.NegocioException porHora = assertThrows(Api.Cocesna.Exception.NegocioException.class, () -> servicio.solicitarRecuperacion(dto));
        assertTrue(porHora.getMessage().contains("demasiados códigos"));
        verify(emailService, times(PasswordResetService.MAX_CODIGOS_POR_HORA)).enviarCodigoRecuperacion(any(), any(), any());

        // Pasada la hora desde el primero, se puede pedir otra vez.
        reloj.avanzar(java.time.Duration.ofMinutes(60));
        assertTrue(servicio.solicitarRecuperacion(dto).isSuccess());
    }

    @Test
    @DisplayName("El límite también aplica a correos que no existen (no se distingue)")
    void testLimiteCorreoInexistente() {
        String otro = "noexiste@fleetmanager.com";
        when(usuarioRepo.findByCorreo(otro)).thenReturn(Optional.empty());
        when(usuarioRepo.findByCorreoIgnoreCase(otro)).thenReturn(Optional.empty());
        resetService.solicitarRecuperacion(new ForgotPasswordDTO(otro));
        assertThrows(Api.Cocesna.Exception.NegocioException.class, () -> resetService.solicitarRecuperacion(new ForgotPasswordDTO(otro)));
    }

    @Test
    @DisplayName("Paso 2: Verificar código con código incorrecto falla e incrementa intentos")
    void testVerificarCodigoIncorrecto() {
        when(usuarioRepo.findByCorreo(testCorreo.toLowerCase())).thenReturn(Optional.of(mockUsuario));

        resetService.solicitarRecuperacion(new ForgotPasswordDTO(testCorreo));

        VerifyResetCodeDTO dto = new VerifyResetCodeDTO(testCorreo, "000000");

        assertThrows(IllegalArgumentException.class, () -> resetService.verificarCodigo(dto));
    }

    @Test
    @DisplayName("Paso 2: Superar máximo de 5 intentos bloquea e invalida el OTP")
    void testMaxIntentosBloqueo() {
        when(usuarioRepo.findByCorreo(testCorreo.toLowerCase())).thenReturn(Optional.of(mockUsuario));

        resetService.solicitarRecuperacion(new ForgotPasswordDTO(testCorreo));

        for (int i = 0; i < 4; i++) {
            assertThrows(IllegalArgumentException.class, () ->
                    resetService.verificarCodigo(new VerifyResetCodeDTO(testCorreo, "000000")));
        }

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                resetService.verificarCodigo(new VerifyResetCodeDTO(testCorreo, "000000")));

        assertTrue(ex.getMessage().contains("número máximo de intentos"));
    }

    @Test
    @DisplayName("Flujo completo: Solicitar -> Verificar -> Cambiar Contraseña con Argon2")
    void testFlujoCompletoExitoso() {
        when(usuarioRepo.findByCorreo(testCorreo.toLowerCase())).thenReturn(Optional.of(mockUsuario));
        when(usuarioRepo.save(any(UsuarioEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        resetService.solicitarRecuperacion(new ForgotPasswordDTO(testCorreo));

        ArgumentCaptor<String> codigoCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviarCodigoRecuperacion(eq(testCorreo.toLowerCase()), codigoCaptor.capture(), eq("Carlos"));
        String codigoValido = codigoCaptor.getValue();

        ApiResponse<Boolean> verifyResp = resetService.verificarCodigo(new VerifyResetCodeDTO(testCorreo, codigoValido));
        assertTrue(verifyResp.isSuccess());
        assertTrue(verifyResp.getData());

        String nuevaClave = "NuevaClaveSuperSegura2026!";
        ResetPasswordDTO resetDto = new ResetPasswordDTO(testCorreo, codigoValido, nuevaClave);
        ApiResponse<Void> resetResp = resetService.restablecerPassword(resetDto);

        assertTrue(resetResp.isSuccess());

        ArgumentCaptor<UsuarioEntity> usuarioCaptor = ArgumentCaptor.forClass(UsuarioEntity.class);
        verify(usuarioRepo).save(usuarioCaptor.capture());

        UsuarioEntity savedUsuario = usuarioCaptor.getValue();
        assertTrue(savedUsuario.getPasswordhash().startsWith("$argon2id$"));
        assertTrue(passwordEncoder.matches(nuevaClave, savedUsuario.getPasswordhash()));
        assertFalse(passwordEncoder.matches("OldPassword123!", savedUsuario.getPasswordhash()));

        assertThrows(IllegalArgumentException.class, () ->
                resetService.restablecerPassword(resetDto));
    }

    @Test
    @DisplayName("Paso 3: No permite resetear contraseña si el código no fue verificado previamente")
    void testResetPasswordRechazaSinVerificar() {
        when(usuarioRepo.findByCorreo(testCorreo.toLowerCase())).thenReturn(Optional.of(mockUsuario));

        resetService.solicitarRecuperacion(new ForgotPasswordDTO(testCorreo));

        ArgumentCaptor<String> codigoCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviarCodigoRecuperacion(eq(testCorreo.toLowerCase()), codigoCaptor.capture(), eq("Carlos"));
        String codigoValido = codigoCaptor.getValue();

        ResetPasswordDTO resetDto = new ResetPasswordDTO(testCorreo, codigoValido, "NuevaClave12345!");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                resetService.restablecerPassword(resetDto));

        assertTrue(ex.getMessage().contains("no ha sido verificado previamente"));
    }

    @Test
    @DisplayName("Paso 3: Rechaza nueva contraseña que no cumpla las políticas de seguridad")
    void testResetPasswordRechazaClaveInsegura() {
        ResetPasswordDTO resetDto = new ResetPasswordDTO(testCorreo, "123456", "insegura");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                resetService.restablecerPassword(resetDto));
        assertTrue(ex.getMessage().contains("al menos 8 caracteres"));
    }
}
