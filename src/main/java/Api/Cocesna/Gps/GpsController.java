package Api.Cocesna.Gps;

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
    private final GpsFlotaService flota;
    private final org.springframework.messaging.simp.SimpMessagingTemplate mensajes;

    public GpsController(GpsClient cliente, GpsFlotaService flota, org.springframework.messaging.simp.SimpMessagingTemplate mensajes) {
        this.cliente = cliente;
        this.flota = flota;
        this.mensajes = mensajes;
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
            // Solo se muestran los vehiculos registrados en el sistema (el portal GPS puede traer otros dispositivos).
            JsonNode datos = flota.dispositivosRegistrados();
            return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofSeconds(5)).cachePrivate()).body(datos);
        } catch (GpsClient.GpsException e) {
            HttpStatus estado = cliente.configurado() ? HttpStatus.BAD_GATEWAY : HttpStatus.SERVICE_UNAVAILABLE;
            return ResponseEntity.status(estado).body(Map.of("mensaje", e.getMessage()));
        }
    }

    /** Matriculas del GPS que aun no estan registradas como vehiculos (solo Administrador). */
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('Administrador')")
    @GetMapping("/flota/pendientes")
    public ResponseEntity<?> pendientes() {
        try {
            return ResponseEntity.ok(Map.of("pendientes", flota.pendientes()));
        } catch (GpsClient.GpsException e) {
            return ResponseEntity.status(cliente.configurado() ? HttpStatus.BAD_GATEWAY : HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("mensaje", e.getMessage()));
        }
    }

    /** Registra los vehiculos del GPS que faltan, con datos provisionales (solo Administrador). */
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('Administrador')")
    @org.springframework.web.bind.annotation.PostMapping("/flota/importar")
    public ResponseEntity<?> importar() {
        try {
            java.util.List<String> creadas = flota.importar();
            try {
                mensajes.convertAndSend("/topic/vehiculos", "UPDATE");
            } catch (Exception ignorada) {
                // sin tiempo real no pasa nada
            }
            return ResponseEntity.ok(Map.of("creados", creadas));
        } catch (GpsClient.GpsException e) {
            return ResponseEntity.status(cliente.configurado() ? HttpStatus.BAD_GATEWAY : HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("mensaje", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("mensaje", e.getMessage()));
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
