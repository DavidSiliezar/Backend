package Api.Cocesna.Authentication.Service;

import Api.Cocesna.Authentication.DTO.LoginDTO;
import Api.Cocesna.Email.EmailService;
import Api.Cocesna.Security.JwtService;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuthServiceBloqueoTest {

    /** Reloj que se puede adelantar en las pruebas. */
    static class RelojDePrueba extends Clock {
        Instant ahora = Instant.parse("2026-11-30T12:00:00Z");
        void avanzar(Duration d) { ahora = ahora.plus(d); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return ahora; }
    }

    private static final String CORREO = "tecnico@ejemplo.test";
    private static final String CLAVE = "ClaveCorrecta1!";

    private UsuarioRepository repo;
    private EmailService email;
    private RelojDePrueba reloj;
    private AuthService auth;

    @BeforeEach
    @SuppressWarnings("deprecation")
    void preparar() {
        repo = mock(UsuarioRepository.class);
        email = mock(EmailService.class);
        reloj = new RelojDePrueba();
        auth = new AuthService(repo, NoOpPasswordEncoder.getInstance(), mock(JwtService.class), email, new LimiteIntentosLogin(reloj));

        UsuarioEntity u = new UsuarioEntity();
        u.setIdUsuario(1);
        u.setCorreo(CORREO);
        u.setNombre("Ana");
        u.setApellido("Prueba");
        u.setPasswordhash(CLAVE);
        u.setActivo(1);
        when(repo.findByCorreo(CORREO)).thenReturn(Optional.of(u));
        when(repo.findByCorreo("nadie@ejemplo.test")).thenReturn(Optional.empty());
    }

    private LoginDTO login(String correo, String clave) {
        LoginDTO dto = new LoginDTO();
        dto.setCorreo(correo);
        dto.setPassword(clave);
        return dto;
    }

    private RuntimeException fallar(String correo, String ip) {
        return assertThrows(IllegalArgumentException.class, () -> auth.login(login(correo, "mala"), ip, "Prueba"));
    }

    @Test
    @DisplayName("Tras 5 fallos seguidos el correo queda bloqueado, aunque luego la contraseña sea correcta")
    void bloqueaTrasCincoFallos() {
        for (int i = 1; i <= 4; i++) {
            assertEquals("Credenciales incorrectas", fallar(CORREO, "10.0.0.1").getMessage());
        }
        RuntimeException quinto = fallar(CORREO, "10.0.0.1");
        assertInstanceOf(LimiteIntentosLogin.LoginBloqueadoException.class, quinto);
        assertTrue(quinto.getMessage().contains("15 minutos"));

        RuntimeException conClaveBuena = assertThrows(LimiteIntentosLogin.LoginBloqueadoException.class,
                () -> auth.login(login(CORREO, CLAVE), "10.0.0.2", "Prueba"));
        assertTrue(conClaveBuena.getMessage().startsWith("Demasiados intentos fallidos"));
    }

    @Test
    @DisplayName("Pasados los 15 minutos se puede entrar de nuevo")
    void desbloqueaPasados15Minutos() {
        for (int i = 0; i < 5; i++) fallar(CORREO, "10.0.0.1");
        reloj.avanzar(Duration.ofMinutes(14));
        assertThrows(LimiteIntentosLogin.LoginBloqueadoException.class, () -> auth.login(login(CORREO, CLAVE), "10.0.0.1", "Prueba"));
        reloj.avanzar(Duration.ofMinutes(1));
        assertEquals(1, auth.login(login(CORREO, CLAVE), "10.0.0.1", "Prueba").getIdUsuario());
    }

    @Test
    @DisplayName("El correo de aviso se envía una sola vez por bloqueo")
    void avisoUnaSolaVez() {
        for (int i = 0; i < 5; i++) fallar(CORREO, "10.0.0.1");
        for (int i = 0; i < 4; i++) {
            assertThrows(LimiteIntentosLogin.LoginBloqueadoException.class, () -> auth.login(login(CORREO, "mala"), "10.0.0.1", "Prueba"));
        }
        verify(email, times(1)).enviarAlertaActividadSospechosa(eq(CORREO), anyString(), anyString(), eq(5), anyString());
    }

    @Test
    @DisplayName("Un inicio correcto reinicia la cuenta de fallos")
    void exitoReinicia() {
        for (int i = 0; i < 4; i++) fallar(CORREO, "10.0.0.1");
        auth.login(login(CORREO, CLAVE), "10.0.0.1", "Prueba");
        for (int i = 0; i < 4; i++) assertEquals("Credenciales incorrectas", fallar(CORREO, "10.0.0.1").getMessage());
    }

    @Test
    @DisplayName("Un correo que no existe se comporta igual (no revela si existe) y no envía correo")
    void correoInexistenteIgual() {
        for (int i = 0; i < 4; i++) assertEquals("Credenciales incorrectas", fallar("nadie@ejemplo.test", "10.0.0.1").getMessage());
        assertInstanceOf(LimiteIntentosLogin.LoginBloqueadoException.class, fallar("nadie@ejemplo.test", "10.0.0.1"));
        verifyNoInteractions(email);
    }

    @Test
    @DisplayName("Límite por IP: muchos correos distintos desde la misma IP se frenan, pero otra IP sigue entrando")
    void limitePorIp() {
        for (int i = 0; i < LimiteIntentosLogin.MAX_FALLOS_IP; i++) {
            fallar("persona" + i + "@ejemplo.test", "200.1.1.1");
        }
        assertThrows(LimiteIntentosLogin.LoginBloqueadoException.class, () -> auth.login(login(CORREO, CLAVE), "200.1.1.1", "Prueba"));
        assertEquals(1, auth.login(login(CORREO, CLAVE), "200.1.1.2", "Prueba").getIdUsuario());
    }

    @Test
    @DisplayName("Una oficina con pocos fallos repartidos no queda fuera")
    void oficinaNoQuedaFuera() {
        for (int i = 0; i < 20; i++) fallar("persona" + i + "@ejemplo.test", "200.1.1.1");
        assertEquals(1, auth.login(login(CORREO, CLAVE), "200.1.1.1", "Prueba").getIdUsuario());
    }
}
