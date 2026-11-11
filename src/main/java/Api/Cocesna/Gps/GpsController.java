package Api.Cocesna.Gps;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/gps")
public class GpsController {

    private final GpsClient cliente;
    private final String claveGoogleMaps;

    public GpsController(GpsClient cliente, @Value("${google.maps-key:}") String claveGoogleMaps) {
        this.cliente = cliente;
        this.claveGoogleMaps = claveGoogleMaps == null ? "" : claveGoogleMaps.trim();
    }

    @GetMapping("/estado")
    public ResponseEntity<Map<String, Object>> estado() {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("configurado", cliente.configurado());
        cuerpo.put("url", cliente.configurado() ? cliente.urlPortal() : "");
        cuerpo.put("googleMapsKey", claveGoogleMaps);
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).cachePrivate()).body(cuerpo);
    }

    @GetMapping("/dispositivos")
    public ResponseEntity<?> dispositivos() {
        try {
            JsonNode datos = cliente.obtenerDispositivos();
            return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofSeconds(5)).cachePrivate()).body(datos);
        } catch (GpsClient.GpsException e) {
            HttpStatus estado = cliente.configurado() ? HttpStatus.BAD_GATEWAY : HttpStatus.SERVICE_UNAVAILABLE;
            return ResponseEntity.status(estado).body(Map.of("mensaje", e.getMessage()));
        }
    }

    @GetMapping("/direccion")
    public ResponseEntity<?> direccion(@RequestParam double lat, @RequestParam double lng) {
        if (!Double.isFinite(lat) || !Double.isFinite(lng) || Math.abs(lat) > 90 || Math.abs(lng) > 180) {
            return ResponseEntity.badRequest().body(Map.of("mensaje", "Coordenadas no válidas"));
        }
        try {
            String texto = cliente.direccion(lat, lng);
            return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate()).body(Map.of("direccion", texto));
        } catch (GpsClient.GpsException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("mensaje", e.getMessage()));
        }
    }
}
