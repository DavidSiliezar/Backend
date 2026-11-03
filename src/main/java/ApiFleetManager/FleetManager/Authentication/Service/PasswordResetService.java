package ApiFleetManager.FleetManager.Authentication.Service;

import ApiFleetManager.FleetManager.Authentication.DTO.ForgotPasswordDTO;
import ApiFleetManager.FleetManager.Authentication.DTO.ResetPasswordDTO;
import ApiFleetManager.FleetManager.Authentication.DTO.VerifyResetCodeDTO;
import ApiFleetManager.FleetManager.Email.EmailService;
import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
import ApiFleetManager.FleetManager.Response.ApiResponse;
import ApiFleetManager.FleetManager.Security.PasswordValidator;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Usuario.Repository.UsuarioRepository;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@Transactional(readOnly = true)
public class PasswordResetService {

    private static final int MAX_INTENTOS = 5;
    private static final int EXPIRACION_MINUTOS = 15;

    private final Map<String, OtpEntry> otpStorage = new ConcurrentHashMap<>();

    private final UsuarioRepository usuarioRepo;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final SecureRandom secureRandom = new SecureRandom();

    public PasswordResetService(UsuarioRepository usuarioRepo,
                                PasswordEncoder passwordEncoder,
                                EmailService emailService) {
        this.usuarioRepo = usuarioRepo;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    @Transactional
    public ApiResponse<Void> solicitarRecuperacion(@Valid ForgotPasswordDTO dto) {
        if (dto == null || dto.getCorreo() == null || dto.getCorreo().isBlank()) {
            throw new IllegalArgumentException("El correo electrónico es obligatorio");
        }

        String correo = dto.getCorreo().trim().toLowerCase();
        Optional<UsuarioEntity> usuarioOpt = usuarioRepo.findByCorreo(correo);
        if (usuarioOpt.isEmpty()) {
            usuarioOpt = usuarioRepo.findByCorreoIgnoreCase(correo);
        }

        if (usuarioOpt.isEmpty()) {
            log.warn("Solicitud de recuperación para correo no registrado: {}", correo);
            throw new ResourceNotFoundException("El correo electrónico ingresado no está registrado en el sistema.");
        }

        UsuarioEntity usuario = usuarioOpt.get();
        String codigo = String.format("%06d", secureRandom.nextInt(1000000));

        OtpEntry otp = new OtpEntry(
                codigo,
                LocalDateTime.now().plusMinutes(EXPIRACION_MINUTOS),
                0,
                false
        );
        otpStorage.put(correo, otp);

        emailService.enviarCodigoRecuperacion(usuario.getCorreo(), codigo, usuario.getNombre());
        log.info("Código de recuperación generado y enviado para el usuario {}", correo);

        return new ApiResponse<>(true, "Hemos enviado un código de verificación a tu correo electrónico.", null);
    }

    public ApiResponse<Boolean> verificarCodigo(@Valid VerifyResetCodeDTO dto) {
        if (dto == null || dto.getCorreo() == null || dto.getCodigo() == null) {
            throw new IllegalArgumentException("El correo y el código son obligatorios");
        }

        String correo = dto.getCorreo().trim().toLowerCase();
        String codigo = dto.getCodigo().trim();

        OtpEntry otp = otpStorage.get(correo);

        if (otp == null) {
            throw new IllegalArgumentException("No hay ninguna solicitud de recuperación activa para este correo.");
        }

        if (otp.isExpirado()) {
            otpStorage.remove(correo);
            throw new IllegalArgumentException("El código de verificación ha expirado. Por favor, solicita uno nuevo.");
        }

        if (otp.isMaxIntentosAlcanzado()) {
            otpStorage.remove(correo);
            throw new IllegalArgumentException("Se ha superado el número máximo de intentos permitidos. Por favor, solicita un nuevo código.");
        }

        if (!otp.getCodigo().equals(codigo)) {
            otp.incrementarIntentos();
            if (otp.isMaxIntentosAlcanzado()) {
                otpStorage.remove(correo);
                throw new IllegalArgumentException("Se ha superado el número máximo de intentos permitidos. Por favor, solicita un nuevo código.");
            }
            throw new IllegalArgumentException("El código de verificación es incorrecto");
        }

        otp.setVerificado(true);
        return new ApiResponse<>(true, "Código verificado exitosamente", true);
    }

    @Transactional
    public ApiResponse<Void> restablecerPassword(@Valid ResetPasswordDTO dto) {
        if (dto == null || dto.getCorreo() == null || dto.getCodigo() == null || dto.getNuevaPassword() == null) {
            throw new IllegalArgumentException("Todos los campos son obligatorios");
        }

        PasswordValidator.validate(dto.getNuevaPassword());

        String correo = dto.getCorreo().trim().toLowerCase();
        String codigo = dto.getCodigo().trim();

        OtpEntry otp = otpStorage.get(correo);

        if (otp == null) {
            throw new IllegalArgumentException("No hay ninguna solicitud de recuperación activa o el código ha expirado.");
        }

        if (otp.isExpirado()) {
            otpStorage.remove(correo);
            throw new IllegalArgumentException("El código de verificación ha expirado. Por favor, solicita uno nuevo.");
        }

        if (!otp.getCodigo().equals(codigo)) {
            throw new IllegalArgumentException("El código de verificación es incorrecto.");
        }

        if (!otp.isVerificado()) {
            throw new IllegalArgumentException("El código no ha sido verificado previamente. Debes verificar el código antes de cambiar la contraseña.");
        }

        Optional<UsuarioEntity> usuarioOpt = usuarioRepo.findByCorreo(correo);
        if (usuarioOpt.isEmpty()) {
            usuarioOpt = usuarioRepo.findByCorreoIgnoreCase(correo);
        }
        UsuarioEntity usuario = usuarioOpt
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con el correo: " + correo));

        String passwordHash = passwordEncoder.encode(dto.getNuevaPassword());
        usuario.setPasswordhash(passwordHash);
        usuarioRepo.save(usuario);

        otpStorage.remove(correo);

        log.info("Contraseña actualizada exitosamente en TBL_USUARIO para el usuario {}", correo);

        return new ApiResponse<>(true, "Contraseña actualizada exitosamente", null);
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OtpEntry {
        private String codigo;
        private LocalDateTime fechaExpiracion;
        private int intentos;
        private boolean verificado;

        public boolean isExpirado() {
            return LocalDateTime.now().isAfter(fechaExpiracion);
        }

        public void incrementarIntentos() {
            this.intentos++;
        }

        public boolean isMaxIntentosAlcanzado() {
            return this.intentos >= MAX_INTENTOS;
        }
    }
}
