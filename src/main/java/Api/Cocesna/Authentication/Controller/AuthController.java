package Api.Cocesna.Authentication.Controller;

import Api.Cocesna.Authentication.DTO.AuthResponseDTO;
import Api.Cocesna.Authentication.DTO.ForgotPasswordDTO;
import Api.Cocesna.Authentication.DTO.LoginDTO;
import Api.Cocesna.Authentication.DTO.ResetPasswordDTO;
import Api.Cocesna.Authentication.DTO.VerifyResetCodeDTO;
import Api.Cocesna.Authentication.DTO.FirstUserRegisterDTO;
import Api.Cocesna.Authentication.DTO.FirstUserSendCodeDTO;
import Api.Cocesna.Authentication.Service.AuthService;
import Api.Cocesna.Authentication.Service.FirstUserService;
import Api.Cocesna.Authentication.Service.PasswordResetService;
import Api.Cocesna.Response.ApiResponse;
import Api.Cocesna.Security.JwtService;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.WebUtils;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;
    private final PasswordResetService passwordResetService;
    private final FirstUserService firstUserService;
    private final UsuarioRepository usuarioRepository;
    private final Api.Cocesna.Sesion.Service.SesionService sesionService;

    public AuthController(AuthService authService, JwtService jwtService, PasswordResetService passwordResetService, FirstUserService firstUserService, UsuarioRepository usuarioRepository, Api.Cocesna.Sesion.Service.SesionService sesionService) {
        this.authService = authService;
        this.jwtService = jwtService;
        this.passwordResetService = passwordResetService;
        this.firstUserService = firstUserService;
        this.usuarioRepository = usuarioRepository;
        this.sesionService = sesionService;
    }

    private static String extraerToken(HttpServletRequest request) {
        jakarta.servlet.http.Cookie cookie = WebUtils.getCookie(request, "authToken");
        if (cookie != null && cookie.getValue() != null && !cookie.getValue().isBlank()) {
            return cookie.getValue();
        }
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }

    private static boolean esOrigenDePruebasLocales(HttpServletRequest request) {
        if (request == null) return false;
        String origen = request.getHeader("Origin");
        if (origen == null || origen.isBlank()) return false;
        try {
            String host = java.net.URI.create(origen.trim()).getHost();
            return "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host) || "[::1]".equals(host);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private ResponseCookie construirCookieSesion(HttpServletRequest request, String valor, long maxAgeSegundos) {
        boolean esHttps = request == null || request.isSecure() || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto"));
        return ResponseCookie.from("authToken", valor != null ? valor : "")
                .path("/")
                .httpOnly(true)
                .secure(esHttps)
                .sameSite(esHttps ? "None" : "Lax")
                .maxAge(maxAgeSegundos)
                .build();
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponseDTO>> login(@Valid @RequestBody LoginDTO loginDTO, HttpServletRequest request, HttpServletResponse response) {
        try {
            String ip = extraerIpCliente(request);
            String userAgent = extraerNavegador(request);
            AuthResponseDTO responseDTO = authService.login(loginDTO, ip, userAgent);

            boolean esClienteWeb = "web".equalsIgnoreCase(loginDTO.getPlataforma())
                    || "web".equalsIgnoreCase(request.getHeader("X-Client-Platform"));

            if (esClienteWeb && responseDTO.getNombreRol() != null && "Conductor".equalsIgnoreCase(responseDTO.getNombreRol().trim())) {
                return ResponseEntity.status(403).body(new ApiResponse<>(false, "Acceso no permitido: los conductores únicamente tienen acceso a través de la aplicación móvil.", null));
            }

            String sesionId = sesionService.crear(responseDTO.getIdUsuario(), esClienteWeb ? "web" : "movil", ip, userAgent);
            String token = authService.generateTokenForUser(responseDTO, sesionId);
            responseDTO.setToken(esOrigenDePruebasLocales(request) ? token : null);

            ResponseCookie cookie = construirCookieSesion(request, token, Api.Cocesna.Security.JwtService.SESION_SEGUNDOS);
            response.addHeader("Set-Cookie", cookie.toString());
            response.addHeader("Access-Control-Expose-Headers", "Set-Cookie");

            return ResponseEntity.ok(new ApiResponse<>(true, "Inicio de sesion exitoso", responseDTO));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(401).body(new ApiResponse<>(false, e.getMessage(), null));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest request, HttpServletResponse response) {
        String tokenActual = extraerToken(request);
        if (tokenActual != null) {
            sesionService.cerrar(jwtService.extractSessionId(tokenActual), Api.Cocesna.Sesion.Service.SesionService.MOTIVO_CIERRE_MANUAL);
        }
        ResponseCookie cookie = construirCookieSesion(request, "", 0);
        response.addHeader("Set-Cookie", cookie.toString());
        return ResponseEntity.ok(new ApiResponse<>(true, "Sesion cerrada correctamente", null));
    }

    @PostMapping("/actividad")
    public ResponseEntity<ApiResponse<Void>> actividad(HttpServletRequest request) {
        String token = extraerToken(request);
        if (token != null) {
            sesionService.registrarActividad(jwtService.extractSessionId(token));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "Actividad registrada", null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<AuthResponseDTO>> me(HttpServletRequest request, HttpServletResponse response) {
        jakarta.servlet.http.Cookie cookie = WebUtils.getCookie(request, "authToken");
        String token = null;

        if (cookie != null) {
            token = cookie.getValue();
        } else {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                token = authHeader.substring(7);
            }
        }

        if (token == null || !jwtService.validateToken(token)) {
            ResponseCookie emptyCookie = construirCookieSesion(request, "", 0);
            response.addHeader("Set-Cookie", emptyCookie.toString());
            return ResponseEntity.status(401).body(new ApiResponse<>(false, "Token invalido o no proporcionado", null));
        }

        if (!sesionService.estaVigente(jwtService.extractSessionId(token))) {
            ResponseCookie emptyCookie = construirCookieSesion(request, "", 0);
            response.addHeader("Set-Cookie", emptyCookie.toString());
            return ResponseEntity.status(401).body(new ApiResponse<>(false, "Sesion cerrada o inactiva", null));
        }

        String username = jwtService.extractUsername(token);
        if (username == null) {
            ResponseCookie emptyCookie = construirCookieSesion(request, "", 0);
            response.addHeader("Set-Cookie", emptyCookie.toString());
            return ResponseEntity.status(401).body(new ApiResponse<>(false, "Token invalido", null));
        }

        Optional<UsuarioEntity> usuarioOpt = usuarioRepository.findByCorreo(username);
        if (usuarioOpt.isEmpty()) {
            ResponseCookie emptyCookie = construirCookieSesion(request, "", 0);
            response.addHeader("Set-Cookie", emptyCookie.toString());
            return ResponseEntity.status(401).body(new ApiResponse<>(false, "Usuario no existe o ha sido eliminado", null));
        }

        UsuarioEntity usuario = usuarioOpt.get();
        if (usuario.getActivo() != null && usuario.getActivo() == 0) {
            ResponseCookie emptyCookie = construirCookieSesion(request, "", 0);
            response.addHeader("Set-Cookie", emptyCookie.toString());
            return ResponseEntity.status(401).body(new ApiResponse<>(false, "Tu cuenta está desactivada. Contacta al administrador.", null));
        }
        boolean esClienteWeb = "web".equalsIgnoreCase(request.getHeader("X-Client-Platform"));
        if (esClienteWeb && usuario.getRol() != null && "Conductor".equalsIgnoreCase(usuario.getRol().getNombrerol().trim())) {
            ResponseCookie emptyCookie = construirCookieSesion(request, "", 0);
            response.addHeader("Set-Cookie", emptyCookie.toString());
            return ResponseEntity.status(403).body(new ApiResponse<>(false, "Acceso no permitido: los conductores únicamente tienen acceso a través de la aplicación móvil.", null));
        }

        AuthResponseDTO responseDTO = new AuthResponseDTO();
        responseDTO.setCorreo(usuario.getCorreo());
        responseDTO.setNombre(usuario.getNombre());
        responseDTO.setApellido(usuario.getApellido());
        responseDTO.setNombreRol(usuario.getRol() != null ? usuario.getRol().getNombrerol() : "");
        responseDTO.setIdRol(usuario.getRol() != null ? usuario.getRol().getIdRol() : null);
        responseDTO.setIdUsuario(usuario.getIdUsuario());
        responseDTO.setInterfaces(Api.Cocesna.Usuario.InterfacesWeb.efectivas(responseDTO.getNombreRol(), usuario.getInterfaces()));
        responseDTO.setToken(null);

        return ResponseEntity.ok(new ApiResponse<>(true, "Sesion activa", responseDTO));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordDTO dto) {
        ApiResponse<Void> response = passwordResetService.solicitarRecuperacion(dto);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/verify-reset-code")
    public ResponseEntity<ApiResponse<Boolean>> verifyResetCode(@Valid @RequestBody VerifyResetCodeDTO dto) {
        ApiResponse<Boolean> response = passwordResetService.verificarCodigo(dto);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordDTO dto) {
        ApiResponse<Void> response = passwordResetService.restablecerPassword(dto);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/setup-status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> setupStatus() {
        boolean requiere = firstUserService.requierePrimerUsuario();
        Map<String, Object> data = Map.of(
                "requierePrimerUsuario", requiere
        );
        return ResponseEntity.ok(new ApiResponse<>(true, "Estado de configuracion inicial", data));
    }

    @PostMapping("/first-user/send-code")
    public ResponseEntity<ApiResponse<Void>> firstUserSendCode(@Valid @RequestBody FirstUserSendCodeDTO dto) {
        ApiResponse<Void> response = firstUserService.solicitarCodigo(dto);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/first-user/verify-code")
    public ResponseEntity<ApiResponse<Boolean>> firstUserVerifyCode(@Valid @RequestBody VerifyResetCodeDTO dto) {
        ApiResponse<Boolean> response = firstUserService.verificarCodigo(dto);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/first-user/register")
    public ResponseEntity<ApiResponse<AuthResponseDTO>> firstUserRegister(@Valid @RequestBody FirstUserRegisterDTO dto, HttpServletRequest request, HttpServletResponse response) {
        ApiResponse<UsuarioEntity> resService = firstUserService.registrarPrimerUsuario(dto);
        UsuarioEntity usuario = resService.getData();

        AuthResponseDTO responseDTO = new AuthResponseDTO();
        responseDTO.setIdUsuario(usuario.getIdUsuario());
        responseDTO.setCorreo(usuario.getCorreo());
        responseDTO.setNombre(usuario.getNombre());
        responseDTO.setApellido(usuario.getApellido());
        responseDTO.setNombreRol(usuario.getRol() != null ? usuario.getRol().getNombrerol() : "Administrador");
        responseDTO.setIdRol(usuario.getRol() != null ? usuario.getRol().getIdRol() : 1);

        String sesionIdPrimerUsuario = sesionService.crear(responseDTO.getIdUsuario(), "web", extraerIpCliente(request), extraerNavegador(request));
        String token = authService.generateTokenForUser(responseDTO, sesionIdPrimerUsuario);
        responseDTO.setToken(null);

        ResponseCookie cookie = construirCookieSesion(request, token, Api.Cocesna.Security.JwtService.SESION_SEGUNDOS);
        response.addHeader("Set-Cookie", cookie.toString());
        response.addHeader("Access-Control-Expose-Headers", "Set-Cookie");

        return ResponseEntity.ok(new ApiResponse<>(true, "Primer usuario administrador registrado exitosamente", responseDTO));
    }

    private String extraerIpCliente(HttpServletRequest request) {
        if (request == null) return "Desconocida";
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return (ip != null && !ip.isBlank()) ? ip : "Desconocida";
    }

    private String extraerNavegador(HttpServletRequest request) {
        if (request == null) return "Navegador Web";
        String ua = request.getHeader("User-Agent");
        if (ua == null || ua.isBlank()) return "Navegador Web";
        if (ua.contains("Edg")) return "Microsoft Edge";
        if (ua.contains("Chrome")) return "Google Chrome";
        if (ua.contains("Firefox")) return "Mozilla Firefox";
        if (ua.contains("Safari")) return "Apple Safari";
        if (ua.contains("Opera") || ua.contains("OPR")) return "Opera";
        return "Navegador Web";
    }
}
