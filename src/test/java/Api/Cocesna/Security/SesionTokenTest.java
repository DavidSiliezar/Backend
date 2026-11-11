package Api.Cocesna.Security;

import Api.Cocesna.Authentication.Controller.AuthController;
import Api.Cocesna.Authentication.Service.AuthService;
import Api.Cocesna.Authentication.Service.FirstUserService;
import Api.Cocesna.Authentication.Service.PasswordResetService;
import Api.Cocesna.Response.ApiResponse;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SesionTokenTest {

    private JwtService jwt;
    private UsuarioRepository usuarios;
    private AuthController controller;

    @BeforeEach
    void preparar() {
        jwt = new JwtService();
        ReflectionTestUtils.setField(jwt, "secretKey", "clave-de-prueba-con-longitud-suficiente-para-hs256-0123456789");
        usuarios = mock(UsuarioRepository.class);
        controller = new AuthController(mock(AuthService.class), jwt, mock(PasswordResetService.class), mock(FirstUserService.class), usuarios);
    }

    @Test
    void elTokenYLaCookieDuranLoMismo() {
        assertEquals(45L * 60L * 1000L, JwtService.SESION_MILISEGUNDOS);
        assertEquals(JwtService.SESION_MILISEGUNDOS, JwtService.SESION_SEGUNDOS * 1000L);

        String token = jwt.generateToken("ana@cocesna.org", "Administrador", "Ana Lopez", 3);
        Claims datos = jwt.extractAll(token);
        assertEquals(JwtService.SESION_MILISEGUNDOS, datos.getExpiration().getTime() - datos.getIssuedAt().getTime());
    }

    @Test
    void renovarEmiteUnaCookieNuevaDe45Minutos() {
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setCorreo("ana@cocesna.org");
        usuario.setActivo(1);
        when(usuarios.findByCorreo("ana@cocesna.org")).thenReturn(Optional.of(usuario));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("authToken", jwt.generateToken("ana@cocesna.org", "Administrador", "Ana Lopez", 3)));
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseEntity<ApiResponse<Void>> resultado = controller.renovar(request, response);

        assertEquals(200, resultado.getStatusCode().value());
        String cookie = response.getHeader("Set-Cookie");
        assertNotNull(cookie);
        assertTrue(cookie.contains("authToken="));
        assertTrue(cookie.contains("Max-Age=" + JwtService.SESION_SEGUNDOS));
    }

    @Test
    void renovarRechazaUnaSesionInvalidaYLimpiaLaCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("authToken", "token-falso"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseEntity<ApiResponse<Void>> resultado = controller.renovar(request, response);

        assertEquals(401, resultado.getStatusCode().value());
        assertTrue(response.getHeader("Set-Cookie").contains("Max-Age=0"));
    }

    @Test
    void renovarRechazaUnaCuentaDesactivada() {
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setCorreo("ana@cocesna.org");
        usuario.setActivo(0);
        when(usuarios.findByCorreo("ana@cocesna.org")).thenReturn(Optional.of(usuario));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("authToken", jwt.generateToken("ana@cocesna.org", "Administrador", "Ana Lopez", 3)));

        ResponseEntity<ApiResponse<Void>> resultado = controller.renovar(request, new MockHttpServletResponse());

        assertEquals(401, resultado.getStatusCode().value());
    }
}
