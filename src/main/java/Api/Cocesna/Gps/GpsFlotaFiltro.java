package Api.Cocesna.Gps;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deja en el mapa GPS solo los vehiculos registrados en el sistema. Los dispositivos del portal GPS se reconocen por su
 * nombre (la matricula, ej. "MI-1079", "MI 1079" o "MI-1079 Hilux") y se muestran con la matricula registrada.
 */
public final class GpsFlotaFiltro {

    /** Matricula vigente dentro de un texto: MI-1234, MI 1234 o MI1234. */
    private static final Pattern MI = Pattern.compile("\\bMI[\\s-]?(\\d{3,6})\\b");

    private GpsFlotaFiltro() {}

    /** "mi-1079 " -> "MI1079". */
    static String clave(String texto) {
        return texto == null ? "" : texto.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    /** Matriculas registradas por su clave normalizada (clave -> matricula tal como esta registrada). */
    public static Map<String, String> registradas(Collection<String> placas) {
        Map<String, String> mapa = new HashMap<>();
        if (placas != null) {
            for (String p : placas) {
                String k = clave(p);
                if (!k.isEmpty()) mapa.put(k, p.trim().toUpperCase(Locale.ROOT));
            }
        }
        return mapa;
    }

    /** Matricula registrada a la que corresponde el nombre de un dispositivo GPS, o null si no es un vehiculo registrado. */
    static String matriculaDe(String nombreDispositivo, Map<String, String> registradas) {
        if (nombreDispositivo == null) return null;
        String exacta = registradas.get(clave(nombreDispositivo));
        if (exacta != null) return exacta;
        Matcher m = MI.matcher(nombreDispositivo.toUpperCase(Locale.ROOT));
        while (m.find()) {
            String encontrada = registradas.get("MI" + m.group(1));
            if (encontrada != null) return encontrada;
        }
        return null;
    }

    /** Matriculas MI-#### de los dispositivos del GPS que todavia no estan registradas como vehiculos (sin repetir). */
    public static List<String> sinRegistrar(JsonNode datos, Map<String, String> registradas) {
        LinkedHashSet<String> pendientes = new LinkedHashSet<>();
        List<JsonNode> dispositivos = new ArrayList<>();
        reunir(datos, dispositivos);
        for (JsonNode d : dispositivos) {
            JsonNode nombre = d.get("name");
            if (nombre == null || nombre.isNull()) continue;
            Matcher m = MI.matcher(nombre.asText().toUpperCase(Locale.ROOT));
            if (m.find() && !registradas.containsKey("MI" + m.group(1))) pendientes.add("MI-" + m.group(1));
        }
        return new ArrayList<>(pendientes);
    }

    private static void reunir(JsonNode datos, List<JsonNode> salida) {
        if (datos == null) return;
        JsonNode lista = datos.isArray() ? datos
                : (datos.isObject() && datos.get("data") != null && datos.get("data").isArray() ? datos.get("data") : null);
        if (lista == null) return;
        for (JsonNode e : lista) {
            if (e == null || !e.isObject()) continue;
            JsonNode items = e.get("items");
            if (items != null && items.isArray()) {
                for (JsonNode d : items) if (d != null && d.isObject()) salida.add(d);
            } else {
                salida.add(e);
            }
        }
    }

    /** Copia de la respuesta del portal con solo los vehiculos registrados (y su nombre cambiado a la matricula registrada). */
    public static JsonNode filtrar(JsonNode datos, Map<String, String> registradas) {
        if (datos == null) return null;
        JsonNode copia = datos.deepCopy();
        if (copia.isArray()) {
            filtrarLista((ArrayNode) copia, registradas);
        } else if (copia.isObject() && copia.get("data") != null && copia.get("data").isArray()) {
            filtrarLista((ArrayNode) copia.get("data"), registradas);
        }
        return copia;
    }

    /** La lista trae grupos con "items" o dispositivos sueltos. */
    private static void filtrarLista(ArrayNode lista, Map<String, String> registradas) {
        for (int i = lista.size() - 1; i >= 0; i--) {
            JsonNode elemento = lista.get(i);
            if (elemento == null || !elemento.isObject()) {
                lista.remove(i);
                continue;
            }
            JsonNode items = elemento.get("items");
            if (items != null && items.isArray()) {
                filtrarDispositivos((ArrayNode) items, registradas);
                if (items.size() == 0) lista.remove(i);
            } else if (!conservar((ObjectNode) elemento, registradas)) {
                lista.remove(i);
            }
        }
    }

    private static void filtrarDispositivos(ArrayNode dispositivos, Map<String, String> registradas) {
        for (int i = dispositivos.size() - 1; i >= 0; i--) {
            JsonNode d = dispositivos.get(i);
            if (d == null || !d.isObject() || !conservar((ObjectNode) d, registradas)) dispositivos.remove(i);
        }
    }

    /** true si el dispositivo es un vehiculo registrado; ademas le pone la matricula registrada como nombre. */
    private static boolean conservar(ObjectNode dispositivo, Map<String, String> registradas) {
        JsonNode nombre = dispositivo.get("name");
        String matricula = matriculaDe(nombre == null || nombre.isNull() ? null : nombre.asText(), registradas);
        if (matricula == null) return false;
        dispositivo.put("name", matricula);
        return true;
    }
}
