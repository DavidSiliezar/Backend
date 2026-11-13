package Api.Cocesna.Gps;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GpsFlotaFiltroTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<String, String> flota = GpsFlotaFiltro.registradas(List.of("MI-1079", "MI-1691", "MI-2150"));

    private JsonNode json(String texto) {
        return mapper.readTree(texto);
    }

    @Test
    @DisplayName("Reconoce la matrícula escrita de varias formas y descarta lo que no está registrado")
    void reconoceMatriculas() {
        assertEquals("MI-1079", GpsFlotaFiltro.matriculaDe("MI-1079", flota));
        assertEquals("MI-1079", GpsFlotaFiltro.matriculaDe("mi 1079", flota));
        assertEquals("MI-1079", GpsFlotaFiltro.matriculaDe("MI1079", flota));
        assertEquals("MI-1691", GpsFlotaFiltro.matriculaDe("Toyota Hilux MI-1691", flota));
        assertEquals("MI-2150", GpsFlotaFiltro.matriculaDe("MI-2150 - Pickup", flota));
        assertNull(GpsFlotaFiltro.matriculaDe("MI-9999", flota), "no está registrada");
        assertNull(GpsFlotaFiltro.matriculaDe("MI-10799", flota), "MI-1079 no debe confundirse con MI-10799");
        assertNull(GpsFlotaFiltro.matriculaDe("Camión de otra empresa", flota));
        assertNull(GpsFlotaFiltro.matriculaDe(null, flota));
    }

    @Test
    @DisplayName("En grupos con items se quedan solo los registrados y el grupo vacío desaparece")
    void filtraGrupos() {
        JsonNode datos = json("""
                [{"id":1,"title":"Flota","items":[
                    {"id":10,"name":"mi-1079","lat":13.7,"lng":-89.1},
                    {"id":11,"name":"OTRO-VEHICULO","lat":13.8,"lng":-89.2},
                    {"id":12,"name":"MI 1691","lat":13.5,"lng":-88.9}]},
                 {"id":2,"title":"Ajenos","items":[{"id":20,"name":"XYZ-123","lat":1,"lng":1}]}]""");

        JsonNode r = GpsFlotaFiltro.filtrar(datos, flota);

        assertEquals(1, r.size(), "el grupo sin vehículos registrados se quita");
        JsonNode items = r.get(0).get("items");
        assertEquals(2, items.size());
        assertEquals("MI-1079", items.get(0).get("name").asText(), "se muestra la matrícula registrada");
        assertEquals("MI-1691", items.get(1).get("name").asText());
        assertEquals(10, items.get(0).get("id").asInt(), "se conservan los demás datos");
        assertEquals(3, datos.get(0).get("items").size(), "la respuesta original no se modifica");
    }

    @Test
    @DisplayName("Funciona con dispositivos sueltos y con la respuesta envuelta en data")
    void otrasFormas() {
        JsonNode suelta = GpsFlotaFiltro.filtrar(json("[{\"name\":\"MI-2150\",\"lat\":1,\"lng\":1},{\"name\":\"NO\",\"lat\":1,\"lng\":1}]"), flota);
        assertEquals(1, suelta.size());
        assertEquals("MI-2150", suelta.get(0).get("name").asText());

        JsonNode envuelta = GpsFlotaFiltro.filtrar(json("{\"data\":[{\"items\":[{\"name\":\"MI-1079\"},{\"name\":\"NO\"}]}]}"), flota);
        assertEquals(1, envuelta.get("data").get(0).get("items").size());
    }

    @Test
    @DisplayName("Sin vehículos registrados no se muestra ningún dispositivo")
    void sinFlota() {
        JsonNode r = GpsFlotaFiltro.filtrar(json("[{\"items\":[{\"name\":\"MI-1079\"}]}]"), GpsFlotaFiltro.registradas(List.of()));
        assertEquals(0, r.size());
        assertNull(GpsFlotaFiltro.filtrar(null, flota));
    }
}
