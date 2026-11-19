package Api.Cocesna.Usuario;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pantallas del panel web que se habilitan o quitan a cada usuario. Se guardan como claves separadas por coma en
 * TBL_USUARIO.INTERFACES.
 *
 * <ul>
 *   <li><b>Tecnico:</b> null = todas las delegables; si no, la lista guardada. Nunca ve Trabajadores ni Sitios.</li>
 *   <li><b>Administrador:</b> null = <i>acceso total</i> (todas las pantallas y puede editar todo, incluidos los
 *       permisos de los demas). Si otro administrador con acceso total lo restringe, se guarda su lista: puede ver
 *       solo esas pantallas y, en Trabajadores y Solicitudes, en modo lectura o editable segun los permisos
 *       {@code trabajadores_editar} y {@code solicitudes_editar}.</li>
 * </ul>
 */
public final class InterfacesWeb {

    public static final List<String> DELEGABLES = List.of(
            "inicio", "vehiculos", "gps", "mantenimiento", "combustible",
            "accidentes", "fallas", "solicitudes", "reportes");

    /** Pantallas que solo puede tener un Administrador. */
    public static final List<String> SOLO_ADMIN = List.of("trabajadores", "sitios", "facturas", "areas");

    /** Permiso extra de "solicitudes": aprobar, rechazar y eliminar solicitudes de vales. */
    public static final String SOLICITUDES_EDITAR = "solicitudes_editar";

    /** Permiso extra de "trabajadores": crear, editar, desactivar, eliminar y cambiar los permisos de otros. */
    public static final String TRABAJADORES_EDITAR = "trabajadores_editar";

    /** Todas las pantallas que puede tener un administrador. */
    public static final List<String> TODAS;
    static {
        List<String> todas = new ArrayList<>(DELEGABLES);
        todas.addAll(SOLO_ADMIN);
        TODAS = List.copyOf(todas);
    }

    /** Lo que recibe un administrador con acceso total: todas las pantallas y los dos permisos de edicion. */
    private static final List<String> ACCESO_TOTAL;
    static {
        List<String> total = new ArrayList<>(TODAS);
        total.add(SOLICITUDES_EDITAR);
        total.add(TRABAJADORES_EDITAR);
        ACCESO_TOTAL = List.copyOf(total);
    }

    private InterfacesWeb() {}

    public static boolean esAdministrador(String nombreRol) {
        return nombreRol != null && nombreRol.trim().equalsIgnoreCase("Administrador");
    }

    /** Valida y normaliza la lista de un tecnico. Lanza IllegalArgumentException si hay claves desconocidas. */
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

    /**
     * Valida la lista de un administrador. Devuelve null si equivale a acceso total (todas las pantallas y los dos
     * permisos de edicion); si no, la lista normalizada. {@code null} o vacia tambien significa acceso total.
     */
    public static List<String> validarAdministrador(List<String> claves) {
        if (claves == null || claves.stream().allMatch(c -> c == null || c.isBlank())) return null;
        Set<String> limpias = new LinkedHashSet<>();
        for (String c : claves) {
            if (c == null || c.isBlank()) continue;
            String k = c.trim().toLowerCase();
            if (!ACCESO_TOTAL.contains(k)) throw new IllegalArgumentException("Interfaz no válida: " + c);
            limpias.add(k);
        }
        if (!limpias.contains("solicitudes")) limpias.remove(SOLICITUDES_EDITAR);
        if (!limpias.contains("trabajadores")) limpias.remove(TRABAJADORES_EDITAR);
        limpias.add("inicio");
        if (limpias.containsAll(ACCESO_TOTAL)) return null;
        return new ArrayList<>(limpias);
    }

    public static String serializar(List<String> claves) {
        return claves == null ? null : String.join(",", claves);
    }

    /** Un administrador sin lista guardada tiene acceso total. */
    public static boolean esAccesoTotal(String nombreRol, String guardadas) {
        return esAdministrador(nombreRol) && (guardadas == null || guardadas.isBlank());
    }

    /**
     * Interfaces efectivas. Administrador: acceso total (todas + permisos de edicion) o la lista que se le dejo.
     * Tecnico: la guardada o, si no hay, todas las delegables.
     */
    public static List<String> efectivas(String nombreRol, String guardadas) {
        boolean admin = esAdministrador(nombreRol);
        if (guardadas == null || guardadas.isBlank()) return admin ? ACCESO_TOTAL : DELEGABLES;
        List<String> permitidas = admin ? ACCESO_TOTAL : DELEGABLES;
        List<String> lista = new ArrayList<>();
        for (String k : Arrays.asList(guardadas.split(","))) {
            String t = k.trim().toLowerCase();
            boolean valida = permitidas.contains(t) || (!admin && SOLICITUDES_EDITAR.equals(t));
            if (valida && !lista.contains(t)) lista.add(t);
        }
        if (!lista.contains("solicitudes")) lista.remove(SOLICITUDES_EDITAR);
        if (!lista.contains("trabajadores")) lista.remove(TRABAJADORES_EDITAR);
        if (!lista.contains("inicio")) lista.add(0, "inicio");
        return lista;
    }

    public static boolean puedeEditarSolicitudes(String nombreRol, String guardadas) {
        return efectivas(nombreRol, guardadas).contains(SOLICITUDES_EDITAR);
    }

    /** Solo un administrador con "Trabajadores" en modo editable (o con acceso total) administra usuarios y permisos. */
    public static boolean puedeEditarTrabajadores(String nombreRol, String guardadas) {
        return esAdministrador(nombreRol) && efectivas(nombreRol, guardadas).contains(TRABAJADORES_EDITAR);
    }
}
