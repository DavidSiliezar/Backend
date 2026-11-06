package ApiFleetManager.FleetManager.Notificacion.Controller;

import ApiFleetManager.FleetManager.Notificacion.DTO.NotificacionDTO;
import ApiFleetManager.FleetManager.Notificacion.DTO.PushSuscripcionDTO;
import ApiFleetManager.FleetManager.Notificacion.DTO.SolicitudCreditoDTO;
import ApiFleetManager.FleetManager.Notificacion.Service.NotificacionService;
import ApiFleetManager.FleetManager.Response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/** Bandeja de notificaciones y suscripciones push del usuario autenticado (cualquier rol). */
@RestController
@RequestMapping("/api")
@PreAuthorize("isAuthenticated()")
public class NotificacionController {

    private final NotificacionService service;

    public NotificacionController(NotificacionService service) {
        this.service = service;
    }

    @GetMapping("/notificaciones")
    public ResponseEntity<ApiResponse<Page<NotificacionDTO>>> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication auth) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listar(auth.getName(), page, size)));
    }

    @GetMapping("/notificaciones/no-leidas")
    public ResponseEntity<ApiResponse<Map<String, Object>>> noLeidas(Authentication auth) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("total", service.contarNoLeidas(auth.getName()));
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", r));
    }

    @PatchMapping("/notificaciones/{id}/leida")
    public ResponseEntity<ApiResponse<NotificacionDTO>> marcarLeida(@PathVariable Integer id, Authentication auth) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Notificación leída", service.marcarLeida(auth.getName(), id)));
    }

    @PostMapping("/notificaciones/leer-todas")
    public ResponseEntity<ApiResponse<Map<String, Object>>> leerTodas(Authentication auth) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("marcadas", service.marcarTodasLeidas(auth.getName()));
        return ResponseEntity.ok(new ApiResponse<>(true, "Notificaciones leídas", r));
    }

    /** El conductor pide creditos de combustible; se avisa al administrador y al tecnico. Sin minimo de galonaje. */
    @PreAuthorize("hasRole('Conductor')")
    @PostMapping("/notificaciones/solicitud-credito")
    public ResponseEntity<ApiResponse<Map<String, Object>>> solicitarCredito(
            @Valid @RequestBody SolicitudCreditoDTO dto, Authentication auth) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("avisados", service.solicitarCredito(dto, auth.getName()));
        return ResponseEntity.ok(new ApiResponse<>(true, "Solicitud enviada al administrador y al técnico de mantenimiento", r));
    }

    // ------------------------------------------------------------------ push

    /** Clave publica VAPID para suscribir el navegador. {@code habilitado=false} si el servidor no tiene claves. */
    @GetMapping("/push/clave-publica")
    public ResponseEntity<ApiResponse<Map<String, Object>>> clavePublica() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("habilitado", service.pushHabilitado());
        r.put("clave", service.clavePublica());
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", r));
    }

    @PostMapping("/push/suscripciones")
    public ResponseEntity<ApiResponse<Void>> suscribir(@Valid @RequestBody PushSuscripcionDTO dto,
                                                       Authentication auth, HttpServletRequest request) {
        service.suscribir(auth.getName(), dto, request.getHeader("User-Agent"));
        return ResponseEntity.ok(new ApiResponse<>(true, "Notificaciones activadas en este dispositivo", null));
    }

    @DeleteMapping("/push/suscripciones")
    public ResponseEntity<ApiResponse<Void>> cancelar(@RequestParam String endpoint, Authentication auth) {
        service.cancelarSuscripcion(auth.getName(), endpoint);
        return ResponseEntity.ok(new ApiResponse<>(true, "Notificaciones desactivadas en este dispositivo", null));
    }
}
