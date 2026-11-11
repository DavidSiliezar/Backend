package Api.Cocesna.Security;

import Api.Cocesna.Authentication.Controller.AuthController;
import Api.Cocesna.Authentication.DTO.AuthResponseDTO;
import Api.Cocesna.Authentication.DTO.LoginDTO;
import Api.Cocesna.Authentication.Service.AuthService;
import Api.Cocesna.Authentication.Service.FirstUserService;
import Api.Cocesna.Authentication.Service.PasswordResetService;
import Api.Cocesna.Response.ApiResponse;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SesionTokenTest {

    private JwtService jwt;
    private AuthService authService;
    private AuthController controller;

    @BeforeEach
    void preparar() {
        jwt = new JwtService();
        ReflectionTestUtils.setField(jwt, "secretKey", "clave-de-prueba-con-longitud-suficiente-para-hs256-0123456789");
        authService = mock(AuthService.class);
        controller = new AuthController(authService, jwt, mock(PasswordResetService.class), mock(FirstUserService.class), mock(UsuarioRepository.class));

        AuthResponseDTO usuario = new AuthResponseDTO();
        usuario.setIdUsuario(3);
        usuario.setCorreo("ana@cocesna.org");
        usuario.setNombre("Ana");
        usuario.setApellido("Lopez");
        usuario.setNombreRol("Administrador");
        when(authService.login(any(), any(), any())).thenReturn(usuario);
        when(authService.generateTokenForUser(any())).thenReturn("token-de-prueba");
    }

    private ResponseEntity<ApiResponse<AuthResponseDTO>> iniciarSesion(String origen, MockHttpServletResponse response) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (origen != null) request.addHeader("Origin", origen);
        LoginDTO login = new LoginDTO();
        login.setCorreo("ana@cocesna.org");
        login.setPassword("Clave123!");
        return controller.login(login, request, response);
    }

    @Test
    void elTokenYLaCookieDuran24HorasExactas() {
        assertEquals(24L * 60L * 60L * 1000L, JwtService.SESION_MILISEGUNDOS);
        assertEquals(24L * 60L * 60L, JwtService.SESION_SEGUNDOS);
        assertEquals(JwtService.SESION_MILISEGUNDOS, JwtService.SESION_SEGUNDOS * 1000L);

        String token = jwt.generateToken("ana@cocesna.org", "Administrador", "Ana Lopez", 3);
        Claims datos = jwt.extractAll(token);
        assertEquals(JwtService.SESION_MILISEGUNDOS, datos.getExpiration().getTime() - datos.getIssuedAt().getTime());
    }

    @Test
    void elLoginEntregaLaSesionSoloEnUnaCookieHttpOnlyDe24Horas() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseEntity<ApiResponse<AuthResponseDTO>> resultado = iniciarSesion("https://frontend-three-chi-57.vercel.app", response);

        assertEquals(200, resultado.getStatusCode().value());
        assertNull(resultado.getBody().getData().getToken());
        String cookie = response.getHeader("Set-Cookie");
        assertNotNull(cookie);
        assertTrue(cookie.contains("authToken=token-de-prueba"));
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("Max-Age=" + JwtService.SESION_SEGUNDOS));
    }

    @Test
    void sinOrigenElTokenTampocoViajaEnElCuerpo() {
        ResponseEntity<ApiResponse<AuthResponseDTO>> resultado = iniciarSesion(null, new MockHttpServletResponse());
        assertNull(resultado.getBody().getData().getToken());
    }

    @Test
    void soloLosOrigenesLocalesRecibenElTokenParaPruebas() {
        for (String origen : new String[] {"http://localhost:5500", "http://127.0.0.1:5500", "http://localhost"}) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            ResponseEntity<ApiResponse<AuthResponseDTO>> resultado = iniciarSesion(origen, response);
            assertEquals("token-de-prueba", resultado.getBody().getData().getToken(), origen);
            assertTrue(response.getHeader("Set-Cookie").contains("HttpOnly"));
        }
        ResponseEntity<ApiResponse<AuthResponseDTO>> remoto = iniciarSesion("https://evil.example.com", new MockHttpServletResponse());
        assertNull(remoto.getBody().getData().getToken());
    }
}
