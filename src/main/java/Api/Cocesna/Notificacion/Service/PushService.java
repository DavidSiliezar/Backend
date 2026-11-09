package Api.Cocesna.Notificacion.Service;

import Api.Cocesna.Notificacion.Entity.PushSuscripcionEntity;
import lombok.extern.slf4j.Slf4j;
import nl.martijndwars.webpush.Notification;
import org.apache.http.HttpResponse;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.Security;

/**
 * Envio de notificaciones push del sistema (Web Push con claves VAPID).
 * Variables de entorno: VAPID_PUBLIC_KEY, VAPID_PRIVATE_KEY y (opcional) VAPID_SUBJECT (mailto: o https:).
 * Sin claves el push queda deshabilitado y las notificaciones siguen llegando a la bandeja de la app.
 */
@Slf4j
@Service
public class PushService {

    private final String clavePublica;
    private final String clavePrivada;
    private final String sujeto;
    private volatile nl.martijndwars.webpush.PushService cliente;

    public PushService(@Value("${push.vapid.public:}") String clavePublica,
                       @Value("${push.vapid.private:}") String clavePrivada,
                       @Value("${push.vapid.subject:mailto:2026fleetmanager@gmail.com}") String sujeto) {
        this.clavePublica = clavePublica == null ? "" : clavePublica.trim();
        this.clavePrivada = clavePrivada == null ? "" : clavePrivada.trim();
        this.sujeto = sujeto == null || sujeto.isBlank() ? "mailto:2026fleetmanager@gmail.com" : sujeto.trim();
        if (!habilitado()) {
            log.warn("Push deshabilitado: faltan VAPID_PUBLIC_KEY / VAPID_PRIVATE_KEY. Las notificaciones solo llegaran a la bandeja.");
        }
    }

    public boolean habilitado() {
        return !clavePublica.isEmpty() && !clavePrivada.isEmpty();
    }

    public String clavePublica() {
        return clavePublica;
    }

    private nl.martijndwars.webpush.PushService cliente() throws Exception {
        if (cliente == null) {
            synchronized (this) {
                if (cliente == null) {
                    if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
                        Security.addProvider(new BouncyCastleProvider());
                    }
                    cliente = new nl.martijndwars.webpush.PushService(clavePublica, clavePrivada, sujeto);
                }
            }
        }
        return cliente;
    }

    /**
     * Envia un mensaje a una suscripcion.
     * @return codigo HTTP del servicio push (201 = aceptado; 404/410 = suscripcion vencida), 0 si esta deshabilitado, -1 si fallo.
     */
    public int enviar(PushSuscripcionEntity suscripcion, String payloadJson) {
        if (!habilitado()) return 0;
        try {
            // cliente() registra el proveedor BouncyCastle: debe ir ANTES de crear la Notification (parsea las claves).
            nl.martijndwars.webpush.PushService servicio = cliente();
            Notification n = new Notification(suscripcion.getEndpoint(), suscripcion.getP256dh(), suscripcion.getAuth(),
                    payloadJson.getBytes(StandardCharsets.UTF_8));
            HttpResponse respuesta = servicio.send(n);
            int codigo = respuesta.getStatusLine().getStatusCode();
            if (codigo < 200 || codigo >= 300) {
                String detalle = "";
                try {
                    detalle = respuesta.getEntity() != null ? org.apache.http.util.EntityUtils.toString(respuesta.getEntity()) : "";
                } catch (Exception ignorada) {
                    detalle = "";
                }
                log.warn("El servicio push rechazo la suscripcion {} con codigo {}: {}", suscripcion.getIdSuscripcion(), codigo, detalle);
            }
            return codigo;
        } catch (Exception e) {
            log.warn("No se pudo enviar el push a la suscripcion {}: {}", suscripcion.getIdSuscripcion(), e.toString(), e);
            return -1;
        }
    }
}
