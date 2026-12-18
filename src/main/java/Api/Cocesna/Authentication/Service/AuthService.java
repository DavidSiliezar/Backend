package Api.Cocesna.Authentication.Service;

import Api.Cocesna.Authentication.DTO.AuthResponseDTO;
import Api.Cocesna.Authentication.DTO.LoginDTO;
import Api.Cocesna.Email.EmailService;
import Api.Cocesna.Security.JwtService;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private final UsuarioRepository usuarioRepo;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final LimiteIntentosLogin limite;
    /** Hash de relleno para que un correo inexistente tarde lo mismo que uno real (no revela si el correo existe). */
    private volatile String hashDeRelleno;

    public AuthService(UsuarioRepository usuarioRepo, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this(usuarioRepo, passwordEncoder, jwtService, null, new LimiteIntentosLogin());
    }

    @Autowired
    public AuthService(UsuarioRepository usuarioRepo, PasswordEncoder passwordEncoder, JwtService jwtService,
                       @Autowired(required = false) EmailService emailService, LimiteIntentosLogin limite) {
        this.usuarioRepo = usuarioRepo;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.limite = limite != null ? limite : new LimiteIntentosLogin();
    }

    public AuthResponseDTO login(@Valid LoginDTO loginDTO) {
        return login(loginDTO, "Desconocida", "Navegador Web");
    }

    public AuthResponseDTO login(@Valid LoginDTO loginDTO, String ip, String userAgent) {
        return login(loginDTO, ip, null, userAgent);
    }

    /** {@code origen}: maquina que se conecto al servidor (ver {@link Api.Cocesna.Security.IpCliente}); null si no aplica. */
    public AuthResponseDTO login(@Valid LoginDTO loginDTO, String ip, String origen, String userAgent) {
        if (loginDTO == null) {
            throw new IllegalArgumentException("Las credenciales no pueden ser nulas");
        }

        String correo = (loginDTO.getCorreo() != null) ? loginDTO.getCorreo().trim().toLowerCase() : "";

        // Bloqueado (por correo o por IP): se rechaza aunque la contraseña sea correcta.
        limite.verificar(correo, ip, origen);

        UsuarioEntity usuario = usuarioRepo.findByCorreo(loginDTO.getCorreo()).orElse(null);
        String password = loginDTO.getPassword() != null ? loginDTO.getPassword() : "";
        boolean passwordValida = usuario != null && usuario.getPasswordhash() != null
                ? passwordEncoder.matches(password, usuario.getPasswordhash())
                : compararConRelleno(password);

        if (!passwordValida) {
            LimiteIntentosLogin.Fallo fallo = limite.registrarFallo(correo, ip, origen);
            // El aviso por correo se envía una sola vez: cuando el correo queda bloqueado.
            if (fallo.bloqueoNuevo() && usuario != null && emailService != null) {
                String fechaHora = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a"));
                emailService.enviarAlertaActividadSospechosa(usuario.getCorreo(), usuario.getNombre() + " " + usuario.getApellido(), ip, fallo.fallosSeguidos(), fechaHora);
            }
            if (fallo.bloqueoNuevo()) {
                throw new LimiteIntentosLogin.LoginBloqueadoException(LimiteIntentosLogin.BLOQUEO.toMinutes());
            }
            throw new IllegalArgumentException("Credenciales incorrectas");
        }

        limite.registrarExito(correo);

        if (usuario.getActivo() != null && usuario.getActivo() == 0) {
            throw new IllegalArgumentException("Tu cuenta está desactivada. Contacta al administrador.");
        }

        if (emailService != null) {
            String fechaHora = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a"));
            emailService.enviarAlertaInicioSesion(usuario.getCorreo(), usuario.getNombre() + " " + usuario.getApellido(), ip, userAgent, fechaHora);
        }

        AuthResponseDTO response = new AuthResponseDTO();
        response.setIdUsuario(usuario.getIdUsuario());
        response.setNombre(usuario.getNombre());
        response.setApellido(usuario.getApellido());
        response.setCarnet(usuario.getCarnet());
        response.setCorreo(usuario.getCorreo());

        if (usuario.getRol() != null) {
            response.setIdRol(usuario.getRol().getIdRol());
            response.setNombreRol(usuario.getRol().getNombrerol());
        }
        response.setInterfaces(Api.Cocesna.Usuario.InterfacesWeb.efectivas(response.getNombreRol(), usuario.getInterfaces()));

        return response;
    }

    private boolean compararConRelleno(String password) {
        try {
            if (hashDeRelleno == null) hashDeRelleno = passwordEncoder.encode("relleno-" + System.nanoTime());
            passwordEncoder.matches(password, hashDeRelleno);
        } catch (RuntimeException ignorada) {
            // Solo sirve para igualar el tiempo de respuesta.
        }
        return false;
    }

    public String generateTokenForUser(AuthResponseDTO response, String sessionId) {
        String roleStr = response.getNombreRol() != null ? response.getNombreRol() : "Técnico de Mantenimiento";
        return jwtService.generateToken(response.getCorreo(), roleStr, response.getNombre() + " " + response.getApellido(), response.getIdUsuario(), sessionId);
    }
}
