package Api.Cocesna.Authentication.Service;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Freno a los intentos de contraseña.
 * <ul>
 *   <li>Por correo: tras {@value #MAX_FALLOS_CORREO} fallos seguidos, el correo queda bloqueado {@code BLOQUEO} minutos,
 *       aunque después se escriba la contraseña correcta.</li>
 *   <li>Por IP: límite alto ({@value #MAX_FALLOS_IP} fallos en la ventana) para frenar a quien prueba muchos correos,
 *       sin dejar fuera a una oficina entera que sale a internet por la misma IP.</li>
 *   <li>Por origen (la maquina que se conecta al servidor, p. ej. Vercel): limite muy alto ({@value #MAX_FALLOS_ORIGEN}),
 *       para quien llama directo al servidor e inventa la IP del visitante.</li>
 * </ul>
 * Se guarda en memoria: se reinicia si el servidor se reinicia y no se comparte entre varias instancias.
 */
@Component
public class LimiteIntentosLogin {

    public static final int MAX_FALLOS_CORREO = 5;
    public static final int MAX_FALLOS_IP = 50;
    public static final int MAX_FALLOS_ORIGEN = 300;
    public static final Duration BLOQUEO = Duration.ofMinutes(15);
    public static final Duration VENTANA_IP = Duration.ofMinutes(15);

    private final Clock reloj;
    private final Map<String, Registro> porCorreo = new ConcurrentHashMap<>();
    private final Map<String, Registro> porIp = new ConcurrentHashMap<>();
    private final Map<String, Registro> porOrigen = new ConcurrentHashMap<>();

    public LimiteIntentosLogin() {
        this(Clock.systemUTC());
    }

    public LimiteIntentosLogin(Clock reloj) {
        this.reloj = reloj;
    }

    /** Resultado de registrar un fallo: si con este fallo el correo quedó bloqueado (para avisar una sola vez). */
    public record Fallo(int fallosSeguidos, boolean bloqueoNuevo) {}

    /** Lanza {@link LoginBloqueadoException} si el correo o la IP están bloqueados en este momento. */
    public void verificar(String correo, String ip) {
        verificar(correo, ip, null);
    }

    /** Igual, contando tambien el origen (la maquina que se conecto al servidor); null para no contarlo. */
    public void verificar(String correo, String ip, String origen) {
        Instant ahora = reloj.instant();
        Duration resto = restante(porCorreo.get(clave(correo)), ahora);
        Duration restoIp = restante(porIp.get(clave(ip)), ahora);
        if (restoIp.compareTo(resto) > 0) resto = restoIp;
        if (origen != null) {
            Duration restoOrigen = restante(porOrigen.get(clave(origen)), ahora);
            if (restoOrigen.compareTo(resto) > 0) resto = restoOrigen;
        }
        if (!resto.isZero()) throw new LoginBloqueadoException(minutos(resto));
    }

    public Fallo registrarFallo(String correo, String ip) {
        return registrarFallo(correo, ip, null);
    }

    public Fallo registrarFallo(String correo, String ip, String origen) {
        Instant ahora = reloj.instant();
        limpiarSiCrece(ahora);
        registrar(porIp, clave(ip), MAX_FALLOS_IP, VENTANA_IP, ahora);
        if (origen != null) registrar(porOrigen, clave(origen), MAX_FALLOS_ORIGEN, VENTANA_IP, ahora);
        return registrar(porCorreo, clave(correo), MAX_FALLOS_CORREO, null, ahora);
    }

    /** Un inicio correcto limpia los fallos del correo (no los de la IP, para no reiniciar el límite de la oficina). */
    public void registrarExito(String correo) {
        porCorreo.remove(clave(correo));
    }

    private Fallo registrar(Map<String, Registro> mapa, String clave, int maximo, Duration ventana, Instant ahora) {
        Registro r = mapa.compute(clave, (k, actual) -> {
            Registro n = actual == null ? new Registro() : actual;
            if (n.bloqueadoHasta != null && !ahora.isBefore(n.bloqueadoHasta)) {
                n = new Registro();
            }
            if (ventana != null && n.bloqueadoHasta == null && n.inicio != null && ahora.isAfter(n.inicio.plus(ventana))) {
                n = new Registro();
            }
            if (n.inicio == null) n.inicio = ahora;
            n.fallos++;
            n.bloqueoNuevo = false;
            if (n.bloqueadoHasta == null && n.fallos >= maximo) {
                n.bloqueadoHasta = ahora.plus(BLOQUEO);
                n.bloqueoNuevo = true;
            }
            return n;
        });
        return new Fallo(r.fallos, r.bloqueoNuevo);
    }

    /** Evita que la memoria crezca sin fin: borra registros viejos sin bloqueo vigente. */
    private void limpiarSiCrece(Instant ahora) {
        if (porCorreo.size() + porIp.size() + porOrigen.size() < 10_000) return;
        Instant limite = ahora.minus(BLOQUEO.plus(VENTANA_IP));
        porCorreo.values().removeIf(r -> restante(r, ahora).isZero() && r.inicio != null && r.inicio.isBefore(limite));
        porIp.values().removeIf(r -> restante(r, ahora).isZero() && r.inicio != null && r.inicio.isBefore(limite));
        porOrigen.values().removeIf(r -> restante(r, ahora).isZero() && r.inicio != null && r.inicio.isBefore(limite));
    }

    private static Duration restante(Registro r, Instant ahora) {
        if (r == null || r.bloqueadoHasta == null || !ahora.isBefore(r.bloqueadoHasta)) return Duration.ZERO;
        return Duration.between(ahora, r.bloqueadoHasta);
    }

    private static long minutos(Duration d) {
        long m = (d.getSeconds() + 59) / 60;
        return Math.max(1, m);
    }

    private static String clave(String valor) {
        return valor == null ? "" : valor.trim().toLowerCase();
    }

    private static final class Registro {
        Instant inicio;
        int fallos;
        Instant bloqueadoHasta;
        boolean bloqueoNuevo;
    }

    /** Correo o IP bloqueados. El mensaje es el mismo exista o no el correo. */
    public static class LoginBloqueadoException extends IllegalArgumentException {
        private final long minutosRestantes;

        public LoginBloqueadoException(long minutosRestantes) {
            super("Demasiados intentos fallidos. Por seguridad, espera " + minutosRestantes
                    + (minutosRestantes == 1 ? " minuto" : " minutos") + " antes de volver a intentarlo.");
            this.minutosRestantes = minutosRestantes;
        }

        public long getMinutosRestantes() {
            return minutosRestantes;
        }
    }
}
