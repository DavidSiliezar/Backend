package Api.Cocesna.Authentication.Service;

import Api.Cocesna.Authentication.DTO.ForgotPasswordDTO;
import Api.Cocesna.Authentication.DTO.ResetPasswordDTO;
import Api.Cocesna.Authentication.DTO.VerifyResetCodeDTO;
import Api.Cocesna.Email.EmailService;
import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Response.ApiResponse;
import Api.Cocesna.Security.PasswordValidator;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import Api.Cocesna.Exception.NegocioException;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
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
    /** Tiempo mínimo entre un código y el siguiente para el mismo correo. */
    public static final Duration ESPERA_ENTRE_CODIGOS = Duration.ofSeconds(60);
    /** Máximo de códigos por correo en una hora (ventana móvil: pedir otro código no reinicia la cuenta). */
    public static final int MAX_CODIGOS_POR_HORA = 5;
    /** Respuesta única, exista o no el correo, para no revelar qué correos están registrados. */
    public static final String MENSAJE_SOLICITUD = "Si el correo está registrado, te enviamos un código de verificación. Revisa tu bandeja de entrada y la carpeta de spam.";

    private final Map<String, OtpEntry> otpStorage = new ConcurrentHashMap<>();
    private final Map<String, Deque<Instant>> solicitudes = new ConcurrentHashMap<>();
    private final Clock reloj;

    private final UsuarioRepository usuarioRepo;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final SecureRandom secureRandom = new SecureRandom();

    @org.springframework.beans.factory.annotation.Autowired
    public PasswordResetService(UsuarioRepository usuarioRepo,
                                PasswordEncoder passwordEncoder,
                                EmailService emailService) {
        this(usuarioRepo, passwordEncoder, emailService, Clock.systemUTC());
    }

    public PasswordResetService(UsuarioRepository usuarioRepo,
                                PasswordEncoder passwordEncoder,
                                EmailService emailService,
                                Clock reloj) {
        this.usuarioRepo = usuarioRepo;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.reloj = reloj;
    }

    /**
     * Aplica los límites de solicitudes al correo (exista o no, para responder igual).
     * Lanza NegocioException con un mensaje claro si hay que esperar.
     */
    private void controlarFrecuencia(String correo) {
        Instant ahora = reloj.instant();
        Deque<Instant> historial = solicitudes.computeIfAbsent(correo, k -> new ArrayDeque<>());
        synchronized (historial) {
            while (!historial.isEmpty() && !historial.peekFirst().isAfter(ahora.minus(Duration.ofHours(1)))) {
                historial.pollFirst();
            }
            if (!historial.isEmpty()) {
                long segundos = Duration.between(ahora, historial.peekLast().plus(ESPERA_ENTRE_CODIGOS)).getSeconds();
                if (segundos > 0) {
                    throw new NegocioException("Espera " + segundos + " segundos antes de pedir otro código.");
                }
            }
            if (historial.size() >= MAX_CODIGOS_POR_HORA) {
                long minutos = Math.max(1, (Duration.between(ahora, historial.peekFirst().plus(Duration.ofHours(1))).getSeconds() + 59) / 60);
                throw new NegocioException("Has pedido demasiados códigos. Intenta de nuevo en " + minutos + (minutos == 1 ? " minuto." : " minutos."));
            }
            historial.addLast(ahora);
        }
    }

    @Transactional
    public ApiResponse<Void> solicitarRecuperacion(@Valid ForgotPasswordDTO dto) {
        if (dto == null || dto.getCorreo() == null || dto.getCorreo().isBlank()) {
            throw new IllegalArgumentException("El correo electrónico es obligatorio");
        }

        String correo = dto.getCorreo().trim().toLowerCase();
        controlarFrecuencia(correo);

        Optional<UsuarioEntity> usuarioOpt = usuarioRepo.findByCorreo(correo);
        if (usuarioOpt.isEmpty()) {
            usuarioOpt = usuarioRepo.findByCorreoIgnoreCase(correo);
        }

        if (usuarioOpt.isEmpty()) {
            // Misma respuesta que si existiera: no se revela qué correos están registrados.
            log.warn("Solicitud de recuperación para un correo no registrado");
            return new ApiResponse<>(true, MENSAJE_SOLICITUD, null);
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

        try {
            emailService.enviarCodigoRecuperacion(usuario.getCorreo(), codigo, usuario.getNombre());
            log.info("Código de recuperación generado y enviado para el usuario {}", usuario.getIdUsuario());
        } catch (RuntimeException e) {
            // Si el correo falla se registra, pero se responde igual para no revelar que el correo existe.
            log.error("No se pudo enviar el código de recuperación al usuario {}", usuario.getIdUsuario(), e);
        }

        return new ApiResponse<>(true, MENSAJE_SOLICITUD, null);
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
