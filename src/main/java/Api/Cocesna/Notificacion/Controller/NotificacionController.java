package Api.Cocesna.Notificacion.Controller;

import Api.Cocesna.Notificacion.DTO.NotificacionDTO;
import Api.Cocesna.Notificacion.DTO.PushSuscripcionDTO;
import Api.Cocesna.Notificacion.DTO.SolicitudCreditoDTO;
import Api.Cocesna.Notificacion.Service.NotificacionService;
import Api.Cocesna.Response.ApiResponse;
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
    private final Api.Cocesna.SolicitudCredito.Service.SolicitudCreditoService solicitudes;
    private final org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate;

    public NotificacionController(NotificacionService service,
                                  Api.Cocesna.SolicitudCredito.Service.SolicitudCreditoService solicitudes,
                                  org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.solicitudes = solicitudes;
        this.messagingTemplate = messagingTemplate;
    }

    /** Bandeja del usuario. {@code estado}: todas (historial, por defecto), nuevas o leidas. */
    @GetMapping("/notificaciones")
    public ResponseEntity<ApiResponse<Page<NotificacionDTO>>> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "todas") String estado,
            Authentication auth) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listar(auth.getName(), estado, page, size)));
    }

    /** Elimina una notificación de la bandeja del usuario. */
    @DeleteMapping("/notificaciones/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id, Authentication auth) {
        service.eliminar(auth.getName(), id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Notificación eliminada", null));
    }

    /** Elimina varias: {@code alcance} = leidas (por defecto) o todas. */
    @DeleteMapping("/notificaciones")
    public ResponseEntity<ApiResponse<Map<String, Object>>> eliminarVarias(
            @RequestParam(defaultValue = "leidas") String alcance, Authentication auth) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("eliminadas", service.eliminarVarias(auth.getName(), alcance));
        return ResponseEntity.ok(new ApiResponse<>(true, "Notificaciones eliminadas", r));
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
    @PreAuthorize("hasRole('Técnico de Mantenimiento')")
    @PostMapping("/notificaciones/solicitud-credito")
    public ResponseEntity<ApiResponse<Map<String, Object>>> solicitarCredito(
            @Valid @RequestBody SolicitudCreditoDTO dto, Authentication auth) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("avisados", solicitudes.crear(dto, auth.getName()));
        try {
            messagingTemplate.convertAndSend("/topic/solicitudes-credito", "UPDATE");
        } catch (Exception ignored) {
            // el aviso en tiempo real es opcional
        }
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
