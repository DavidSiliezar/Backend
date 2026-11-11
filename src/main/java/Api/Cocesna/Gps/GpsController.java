package Api.Cocesna.Gps;

import tools.jackson.databind.JsonNode;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/gps")
public class GpsController {

    private final GpsClient cliente;

    public GpsController(GpsClient cliente) {
        this.cliente = cliente;
    }

    @GetMapping("/estado")
    public ResponseEntity<Map<String, Object>> estado() {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("configurado", cliente.configurado());
        cuerpo.put("url", cliente.configurado() ? cliente.urlPortal() : "");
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
}
