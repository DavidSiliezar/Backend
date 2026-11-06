package ApiFleetManager.FleetManager.Authentication.Service;

import ApiFleetManager.FleetManager.Authentication.DTO.AuthResponseDTO;
import ApiFleetManager.FleetManager.Authentication.DTO.LoginDTO;
import ApiFleetManager.FleetManager.Email.EmailService;
import ApiFleetManager.FleetManager.Security.JwtService;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Usuario.Repository.UsuarioRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private final UsuarioRepository usuarioRepo;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final Map<String, Integer> intentosFallidos = new ConcurrentHashMap<>();

    public AuthService(UsuarioRepository usuarioRepo, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this(usuarioRepo, passwordEncoder, jwtService, null);
    }

    @Autowired
    public AuthService(UsuarioRepository usuarioRepo, PasswordEncoder passwordEncoder, JwtService jwtService, @Autowired(required = false) EmailService emailService) {
        this.usuarioRepo = usuarioRepo;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    public AuthResponseDTO login(@Valid LoginDTO loginDTO) {
        return login(loginDTO, "Desconocida", "Navegador Web");
    }

    public AuthResponseDTO login(@Valid LoginDTO loginDTO, String ip, String userAgent) {
        if (loginDTO == null) {
            throw new IllegalArgumentException("Las credenciales no pueden ser nulas");
        }

        String correo = (loginDTO.getCorreo() != null) ? loginDTO.getCorreo().trim().toLowerCase() : "";

        UsuarioEntity usuario = usuarioRepo.findByCorreo(loginDTO.getCorreo())
                .orElseThrow(() -> new IllegalArgumentException("Credenciales incorrectas"));

        boolean passwordValida = passwordEncoder.matches(loginDTO.getPassword(), usuario.getPasswordhash());

        if (!passwordValida) {
            int intentos = intentosFallidos.merge(correo, 1, Integer::sum);
            if (intentos >= 3 && emailService != null) {
                String fechaHora = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a"));
                emailService.enviarAlertaActividadSospechosa(usuario.getCorreo(), usuario.getNombre() + " " + usuario.getApellido(), ip, intentos, fechaHora);
            }
            throw new IllegalArgumentException("Credenciales incorrectas");
        }

        intentosFallidos.remove(correo);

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
        response.setInterfaces(ApiFleetManager.FleetManager.Usuario.InterfacesWeb.efectivas(response.getNombreRol(), usuario.getInterfaces()));

        return response;
    }

    public String generateTokenForUser(AuthResponseDTO response) {
        String roleStr = response.getNombreRol() != null ? response.getNombreRol() : "CONDUCTOR";
        return jwtService.generateToken(response.getCorreo(), roleStr, response.getNombre() + " " + response.getApellido(), response.getIdUsuario());
    }
}
