package ApiFleetManager.FleetManager.Notificacion;

import ApiFleetManager.FleetManager.Notificacion.Entity.PushSuscripcionEntity;
import ApiFleetManager.FleetManager.Notificacion.Service.PushService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class PushServiceTest {

    /** Genera un par VAPID valido (P-256): publica sin comprimir (65 bytes) y privada de 32 bytes, en base64url. */
    private static String[] claves() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair par = g.generateKeyPair();
        ECPublicKey pub = (ECPublicKey) par.getPublic();
        ECPrivateKey priv = (ECPrivateKey) par.getPrivate();
        byte[] punto = new byte[65];
        punto[0] = 4;
        byte[] x = fijar(pub.getW().getAffineX().toByteArray());
        byte[] y = fijar(pub.getW().getAffineY().toByteArray());
        System.arraycopy(x, 0, punto, 1, 32);
        System.arraycopy(y, 0, punto, 33, 32);
        Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
        return new String[]{b64.encodeToString(punto), b64.encodeToString(fijar(priv.getS().toByteArray()))};
    }

    private static byte[] fijar(byte[] n) {
        byte[] r = new byte[32];
        if (n.length >= 32) System.arraycopy(n, n.length - 32, r, 0, 32);
        else System.arraycopy(n, 0, r, 32 - n.length, n.length);
        return r;
    }

    @Test
    @DisplayName("Sin claves VAPID el push queda deshabilitado y enviar no falla")
    void sinClaves() {
        PushService s = new PushService("", "", "");
        assertFalse(s.habilitado());
        assertEquals(0, s.enviar(new PushSuscripcionEntity(), "{}"));
    }

    @Test
    @DisplayName("Con claves VAPID válidas se habilita y expone la clave pública")
    void conClaves() throws Exception {
        String[] k = claves();
        PushService s = new PushService(k[0], k[1], "mailto:prueba@cocesna.org");
        assertTrue(s.habilitado());
        assertEquals(k[0], s.clavePublica());
    }

    @Test
    @DisplayName("Un endpoint inalcanzable devuelve -1 (no lanza excepción) y no bloquea el flujo")
    void endpointInalcanzable() throws Exception {
        String[] k = claves();
        PushService s = new PushService(k[0], k[1], "mailto:prueba@cocesna.org");
        // suscripcion de navegador de ejemplo (claves validas generadas para la prueba)
        String[] navegador = claves();
        byte[] auth = new byte[16];
        PushSuscripcionEntity sub = new PushSuscripcionEntity();
        sub.setEndpoint("http://127.0.0.1:9/push/inexistente");
        sub.setP256dh(navegador[0]);
        sub.setAuth(Base64.getUrlEncoder().withoutPadding().encodeToString(auth));
        assertEquals(-1, s.enviar(sub, "{\"title\":\"x\"}"));
    }
}
