package Api.Cocesna.Security;

import jakarta.servlet.http.HttpServletRequest;

import java.util.regex.Pattern;

/**
 * IP de quien hace la peticion.
 * <p>
 * La web y la app llegan por Vercel (rewrite de /api). Vercel reescribe {@code x-vercel-forwarded-for} con la IP real
 * del visitante, asi que esa es la IP de la persona. El ultimo valor de {@code X-Forwarded-For} es la maquina que se
 * conecto al servidor (Vercel u otro proxy, o la persona si llama directo): es el "origen".
 * <p>
 * Quien llama directo al servidor puede inventar {@code x-vercel-forwarded-for}; por eso el freno de login tambien
 * cuenta por origen (con un limite mas alto), que no se puede inventar.
 */
public final class IpCliente {

    private static final Pattern IP = Pattern.compile("^[0-9A-Fa-f:.]{2,45}$");

    private IpCliente() {
    }

    /** IP de la persona (para el freno por IP, las sesiones y los avisos). */
    public static String cliente(HttpServletRequest request) {
        if (request == null) return "Desconocida";
        String vercel = primero(request.getHeader("x-vercel-forwarded-for"));
        if (valida(vercel)) return vercel;
        return origen(request);
    }

    /** Maquina que se conecto al servidor. */
    public static String origen(HttpServletRequest request) {
        if (request == null) return "Desconocida";
        String cf = primero(request.getHeader("CF-Connecting-IP"));
        if (valida(cf)) return cf;
        String xff = ultimo(request.getHeader("X-Forwarded-For"));
        if (valida(xff)) return xff;
        String remota = request.getRemoteAddr();
        return valida(remota) ? remota : "Desconocida";
    }

    static boolean valida(String ip) {
        return ip != null && IP.matcher(ip).matches() && (ip.indexOf('.') >= 0 || ip.indexOf(':') >= 0);
    }

    private static String primero(String valor) {
        if (valor == null || valor.isBlank()) return null;
        return valor.split(",")[0].trim();
    }

    private static String ultimo(String valor) {
        if (valor == null || valor.isBlank()) return null;
        String[] partes = valor.split(",");
        return partes[partes.length - 1].trim();
    }
}
