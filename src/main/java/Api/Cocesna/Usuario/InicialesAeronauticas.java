package Api.Cocesna.Usuario;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * "Iniciales" de cada trabajador en alfabeto aeronautico (ICAO): primera letra del primer nombre y del primer apellido.
 * Ej.: Francisco Romero = "Foxtrot Romeo". Se guardan en la columna CARNET (antes era un carnet inventado).
 * Pueden repetirse entre personas y el administrador puede escribirlas a mano.
 */
public final class InicialesAeronauticas {

    private static final String[] ALFABETO = {
            "Alfa", "Bravo", "Charlie", "Delta", "Echo", "Foxtrot", "Golf", "Hotel", "India", "Juliett", "Kilo", "Lima",
            "Mike", "November", "Oscar", "Papa", "Quebec", "Romeo", "Sierra", "Tango", "Uniform", "Victor", "Whiskey",
            "X-ray", "Yankee", "Zulu"
    };

    public static final int MAXIMO = 40;
    private static final Pattern PERMITIDO = Pattern.compile("^[\\p{L}]+([ '-][\\p{L}]+)*$");
    private static final Pattern TIENE_DIGITO = Pattern.compile(".*\\d.*");

    private InicialesAeronauticas() {
    }

    /** Iniciales a partir del nombre y apellido. Nunca devuelve vacio. */
    public static String generar(String nombre, String apellido) {
        String a = palabra(nombre);
        String b = palabra(apellido);
        if (a == null && b == null) return "Sin iniciales";
        if (a == null) return b;
        if (b == null) return a;
        return a + " " + b;
    }

    /**
     * Valor escrito por el administrador: limpio, o null si viene vacio o es un carnet viejo con numeros
     * (null = se generan solas).
     * @throws IllegalArgumentException si tiene simbolos o es muy largo.
     */
    public static String limpiar(String valor) {
        if (esCarnetViejo(valor)) return null;
        String v = valor.trim().replaceAll("\\s+", " ");
        if (v.length() > MAXIMO || !PERMITIDO.matcher(v).matches()) {
            throw new IllegalArgumentException("Las iniciales solo admiten letras y espacios (máximo " + MAXIMO + "), por ejemplo: Foxtrot Romeo.");
        }
        return v;
    }

    /** Valor viejo (carnet inventado con numeros) que hay que reemplazar por las iniciales. */
    public static boolean esCarnetViejo(String valor) {
        return valor == null || valor.isBlank() || TIENE_DIGITO.matcher(valor).matches();
    }

    private static String palabra(String texto) {
        if (texto == null) return null;
        String sinAcentos = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toUpperCase();
        for (int i = 0; i < sinAcentos.length(); i++) {
            char c = sinAcentos.charAt(i);
            if (c >= 'A' && c <= 'Z') return ALFABETO[c - 'A'];
        }
        return null;
    }
}
