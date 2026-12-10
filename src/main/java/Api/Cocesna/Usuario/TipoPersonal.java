package Api.Cocesna.Usuario;

import java.text.Normalizer;

/**
 * Tipo de personal de un trabajador: define a que sitio se asigna un viaje a un destino fuera de los sitios
 * (administrativo -> Oficina, tecnico -> Area Tecnica). En la base se guarda en TBL_USUARIO.TIPO_PERSONAL.
 */
public final class TipoPersonal {

    public static final String ADMINISTRATIVO = "ADMINISTRATIVO";
    public static final String TECNICO = "TECNICO";

    private TipoPersonal() {}

    /**
     * Devuelve el valor guardado ("ADMINISTRATIVO" o "TECNICO"), o null si viene vacio. Acepta mayusculas, minusculas y
     * tildes ("Técnico"). Cualquier otro texto es un error claro.
     */
    public static String normalizar(String valor) {
        if (valor == null || valor.isBlank()) return null;
        String limpio = Normalizer.normalize(valor.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toUpperCase();
        if (limpio.equals(ADMINISTRATIVO) || limpio.equals("ADMINISTRATIVA") || limpio.equals("ADMIN")) return ADMINISTRATIVO;
        if (limpio.equals(TECNICO) || limpio.equals("TECNICA")) return TECNICO;
        throw new IllegalArgumentException("El tipo de personal debe ser Administrativo o Técnico.");
    }

    public static String etiqueta(String valor) {
        if (ADMINISTRATIVO.equals(valor)) return "Administrativo";
        if (TECNICO.equals(valor)) return "Técnico";
        return null;
    }
}
