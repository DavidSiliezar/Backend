package Api.Cocesna.Security;

import Api.Cocesna.Authentication.Service.LimiteIntentosLogin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.*;

class IpClienteTest {

    private static MockHttpServletRequest peticion(String vercel, String xff, String cf, String remota) {
        MockHttpServletRequest r = new MockHttpServletRequest();
        if (vercel != null) r.addHeader("x-vercel-forwarded-for", vercel);
        if (xff != null) r.addHeader("X-Forwarded-For", xff);
        if (cf != null) r.addHeader("CF-Connecting-IP", cf);
        r.setRemoteAddr(remota);
        return r;
    }

    @Test
    @DisplayName("Por Vercel: la persona es la IP que pone Vercel; el origen es quien se conecto")
    void porVercel() {
        var r = peticion("190.5.5.5", "190.5.5.5, 76.76.21.9", null, "10.0.0.1");
        assertEquals("190.5.5.5", IpCliente.cliente(r));
        assertEquals("76.76.21.9", IpCliente.origen(r));
    }

    @Test
    @DisplayName("Directo: se usa la ultima IP de X-Forwarded-For (la primera la puede inventar quien llama)")
    void directo() {
        var r = peticion(null, "1.2.3.4, 190.6.6.6", null, "10.0.0.1");
        assertEquals("190.6.6.6", IpCliente.cliente(r));
        assertEquals("190.6.6.6", IpCliente.origen(r));
    }

    @Test
    @DisplayName("Cloudflare manda la IP de quien se conecto")
    void cloudflare() {
        var r = peticion(null, "1.2.3.4, 172.70.1.1", "190.7.7.7", "10.0.0.1");
        assertEquals("190.7.7.7", IpCliente.origen(r));
    }

    @Test
    @DisplayName("Valores raros se ignoran")
    void valoresRaros() {
        var r = peticion("<script>", "basura", null, "10.0.0.1");
        assertEquals("10.0.0.1", IpCliente.cliente(r));
        assertEquals("Desconocida", IpCliente.cliente(null));
    }

    @Test
    @DisplayName("Inventar la IP del visitante no salta el limite por origen")
    void limitePorOrigen() {
        LimiteIntentosLogin limite = new LimiteIntentosLogin();
        for (int i = 0; i < LimiteIntentosLogin.MAX_FALLOS_ORIGEN; i++) {
            limite.registrarFallo("correo" + i + "@x.com", "9.9." + (i / 250) + "." + (i % 250), "190.8.8.8");
        }
        assertThrows(LimiteIntentosLogin.LoginBloqueadoException.class,
                () -> limite.verificar("nuevo@x.com", "8.8.8.8", "190.8.8.8"));
        assertDoesNotThrow(() -> limite.verificar("nuevo@x.com", "8.8.8.8", "190.9.9.9"));
    }
}
