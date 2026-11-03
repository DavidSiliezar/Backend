package ApiFleetManager.FleetManager.Authentication.Service;

import ApiFleetManager.FleetManager.Authentication.DTO.FirstUserRegisterDTO;
import ApiFleetManager.FleetManager.Authentication.DTO.FirstUserSendCodeDTO;
import ApiFleetManager.FleetManager.Authentication.DTO.VerifyResetCodeDTO;
import ApiFleetManager.FleetManager.Email.EmailService;
import ApiFleetManager.FleetManager.Response.ApiResponse;
import ApiFleetManager.FleetManager.Rol.Entity.RolEntity;
import ApiFleetManager.FleetManager.Rol.Repository.RolRepository;
import ApiFleetManager.FleetManager.Security.PasswordValidator;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Usuario.Repository.UsuarioRepository;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@Transactional
public class FirstUserService {

    private static final int MAX_INTENTOS = 5;
    private static final int EXPIRACION_MINUTOS = 15;

    private final Map<String, OtpPrimerUsuario> otpStorage = new ConcurrentHashMap<>();

    private final UsuarioRepository usuarioRepo;
    private final RolRepository rolRepo;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final SecureRandom secureRandom = new SecureRandom();

    public FirstUserService(UsuarioRepository usuarioRepo,
                            RolRepository rolRepo,
                            PasswordEncoder passwordEncoder,
                            @Autowired(required = false) EmailService emailService) {
        this.usuarioRepo = usuarioRepo;
        this.rolRepo = rolRepo;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    @Transactional(readOnly = true)
    public boolean requierePrimerUsuario() {
        return usuarioRepo.count() == 0;
    }

    public ApiResponse<Void> solicitarCodigo(FirstUserSendCodeDTO dto) {
        if (!requierePrimerUsuario()) {
            throw new IllegalStateException("El sistema ya cuenta con usuarios registrados.");
        }
        if (dto == null || dto.getCorreo() == null || dto.getCorreo().isBlank()) {
            throw new IllegalArgumentException("El correo electronico es obligatorio.");
        }
        String correo = dto.getCorreo().trim().toLowerCase();
        String codigo = String.format("%06d", secureRandom.nextInt(1000000));

        OtpPrimerUsuario otp = new OtpPrimerUsuario(
                codigo,
                dto.getNombre(),
                dto.getApellido(),
                dto.getDui(),
                dto.getTelefono(),
                LocalDateTime.now().plusMinutes(EXPIRACION_MINUTOS),
                0,
                false
        );
        otpStorage.put(correo, otp);

        if (emailService != null) {
            emailService.enviarCodigoPrimerUsuario(correo, codigo, dto.getNombre());
        }
        log.info("Codigo de activacion de primer usuario generado para {}", correo);
        return new ApiResponse<>(true, "Codigo de verificacion enviado a tu correo.", null);
    }

    public ApiResponse<Boolean> verificarCodigo(VerifyResetCodeDTO dto) {
        if (!requierePrimerUsuario()) {
            throw new IllegalStateException("El sistema ya cuenta con usuarios registrados.");
        }
        if (dto == null || dto.getCorreo() == null || dto.getCodigo() == null) {
            throw new IllegalArgumentException("El correo y el codigo son obligatorios.");
        }
        String correo = dto.getCorreo().trim().toLowerCase();
        String codigo = dto.getCodigo().trim();

        OtpPrimerUsuario otp = otpStorage.get(correo);
        if (otp == null) {
            throw new IllegalArgumentException("No hay una solicitud de registro activa para este correo.");
        }
        if (otp.isExpirado()) {
            otpStorage.remove(correo);
            throw new IllegalArgumentException("El codigo ha expirado. Solicita uno nuevo.");
        }
        if (otp.isMaxIntentosAlcanzado()) {
            otpStorage.remove(correo);
            throw new IllegalArgumentException("Has superado el maximo de intentos permitidos.");
        }
        if (!otp.getCodigo().equals(codigo)) {
            otp.incrementarIntentos();
            throw new IllegalArgumentException("El codigo ingresado es incorrecto.");
        }
        otp.setVerificado(true);
        return new ApiResponse<>(true, "Codigo verificado exitosamente.", true);
    }

    public ApiResponse<UsuarioEntity> registrarPrimerUsuario(FirstUserRegisterDTO dto) {
        if (!requierePrimerUsuario()) {
            throw new IllegalStateException("El sistema ya cuenta con usuarios registrados.");
        }
        if (dto == null || dto.getCorreo() == null || dto.getCodigo() == null || dto.getPassword() == null) {
            throw new IllegalArgumentException("Todos los campos obligatorios deben completarse.");
        }
        String correo = dto.getCorreo().trim().toLowerCase();
        String codigo = dto.getCodigo().trim();

        OtpPrimerUsuario otp = otpStorage.get(correo);
        if (otp == null || !otp.isVerificado() || !otp.getCodigo().equals(codigo)) {
            throw new IllegalArgumentException("El codigo debe ser verificado antes de completar el registro.");
        }
        PasswordValidator.validate(dto.getPassword());

        RolEntity rolAdmin = rolRepo.findByNombrerol("Administrador")
                .stream().findFirst()
                .orElseGet(() -> rolRepo.findById(1).orElseThrow(() -> new IllegalStateException("Rol Administrador no encontrado.")));

        String nombre = (dto.getNombre() != null && !dto.getNombre().isBlank()) ? dto.getNombre().trim() : otp.getNombre();
        String apellido = (dto.getApellido() != null && !dto.getApellido().isBlank()) ? dto.getApellido().trim() : otp.getApellido();
        String dui = (dto.getDui() != null && !dto.getDui().isBlank()) ? dto.getDui().trim() : otp.getDui();
        String telefono = (dto.getTelefono() != null && !dto.getTelefono().isBlank()) ? dto.getTelefono().trim() : otp.getTelefono();

        String ini1 = (nombre != null && !nombre.isBlank()) ? nombre.substring(0, 1).toUpperCase() : "A";
        String ini2 = (apellido != null && !apellido.isBlank()) ? apellido.substring(0, 1).toUpperCase() : "D";
        String carnet = (ini1 + ini2 + Year.now().getValue() + String.format("%04d", secureRandom.nextInt(10000))).substring(0, Math.min(15, ini1.length() + ini2.length() + 8));

        UsuarioEntity nuevoUsuario = new UsuarioEntity();
        nuevoUsuario.setNombre(nombre);
        nuevoUsuario.setApellido(apellido);
        nuevoUsuario.setDui(dui);
        nuevoUsuario.setTelefono(telefono);
        nuevoUsuario.setCorreo(correo);
        nuevoUsuario.setCarnet(carnet);
        nuevoUsuario.setPasswordhash(passwordEncoder.encode(dto.getPassword()));
        nuevoUsuario.setRol(rolAdmin);

        UsuarioEntity guardado = usuarioRepo.save(nuevoUsuario);
        otpStorage.remove(correo);
        log.info("Primer usuario Administrador registrado exitosamente con ID {}", guardado.getIdUsuario());

        return new ApiResponse<>(true, "Primer usuario registrado exitosamente.", guardado);
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    private static class OtpPrimerUsuario {
        private String codigo;
        private String nombre;
        private String apellido;
        private String dui;
        private String telefono;
        private LocalDateTime expiracion;
        private int intentos;
        private boolean verificado;

        public boolean isExpirado() {
            return LocalDateTime.now().isAfter(expiracion);
        }

        public boolean isMaxIntentosAlcanzado() {
            return intentos >= MAX_INTENTOS;
        }

        public void incrementarIntentos() {
            this.intentos++;
        }
    }
}
