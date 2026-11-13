package Api.Cocesna.Usuario;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pantallas del panel web que el administrador puede habilitar o quitar a cada trabajador.
 * Se guardan como claves separadas por coma en TBL_USUARIO.INTERFACES (null = las de su rol por defecto).
 * "trabajadores" es exclusiva del Administrador y no se puede delegar.
 */
public final class InterfacesWeb {

    public static final List<String> DELEGABLES = List.of(
            "inicio", "vehiculos", "gps", "mantenimiento", "combustible",
            "accidentes", "fallas", "talleres", "solicitudes");

    /** Permiso extra de "solicitudes": aprobar, rechazar y eliminar solicitudes de vales. */
    public static final String SOLICITUDES_EDITAR = "solicitudes_editar";

    public static final List<String> TODAS;
    static {
        List<String> todas = new ArrayList<>(DELEGABLES);
        todas.add("trabajadores");
        TODAS = List.copyOf(todas);
    }

    private InterfacesWeb() {}

    public static boolean esAdministrador(String nombreRol) {
        return nombreRol != null && nombreRol.trim().equalsIgnoreCase("Administrador");
    }

    /** Valida y normaliza una lista recibida del cliente. Lanza IllegalArgumentException si hay claves desconocidas. */
    public static List<String> validar(List<String> claves) {
        if (claves == null) return null;
        Set<String> limpias = new LinkedHashSet<>();
        for (String c : claves) {
            if (c == null || c.isBlank()) continue;
            String k = c.trim().toLowerCase();
            if (!DELEGABLES.contains(k) && !SOLICITUDES_EDITAR.equals(k)) {
                throw new IllegalArgumentException("Interfaz no válida: " + c);
            }
            limpias.add(k);
        }
        if (!limpias.contains("solicitudes")) limpias.remove(SOLICITUDES_EDITAR);
        // "inicio" siempre disponible: es la pantalla de aterrizaje tras iniciar sesion.
        limpias.add("inicio");
        return new ArrayList<>(limpias);
    }

    public static String serializar(List<String> claves) {
        return claves == null ? null : String.join(",", claves);
    }

    /** Interfaces efectivas: administrador = todas; resto = las guardadas o, si no hay, todas las delegables. */
    public static List<String> efectivas(String nombreRol, String guardadas) {
        if (esAdministrador(nombreRol)) return TODAS;
        if (guardadas == null || guardadas.isBlank()) return DELEGABLES;
        List<String> lista = new ArrayList<>();
        for (String k : Arrays.asList(guardadas.split(","))) {
            String t = k.trim().toLowerCase();
            if ((DELEGABLES.contains(t) || SOLICITUDES_EDITAR.equals(t)) && !lista.contains(t)) lista.add(t);
        }
        if (!lista.contains("solicitudes")) lista.remove(SOLICITUDES_EDITAR);
        if (!lista.contains("inicio")) lista.add(0, "inicio");
        return lista;
    }

    public static boolean puedeEditarSolicitudes(String nombreRol, String guardadas) {
        if (esAdministrador(nombreRol)) return true;
        return efectivas(nombreRol, guardadas).contains(SOLICITUDES_EDITAR);
    }
}
