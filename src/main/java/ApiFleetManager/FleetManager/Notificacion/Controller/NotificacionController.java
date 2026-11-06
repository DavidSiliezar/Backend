package ApiFleetManager.FleetManager.Notificacion.Controller;

import ApiFleetManager.FleetManager.Notificacion.DTO.NotificacionDTO;
import ApiFleetManager.FleetManager.Notificacion.DTO.SolicitudCreditoDTO;
import ApiFleetManager.FleetManager.Notificacion.Service.NotificacionService;
import ApiFleetManager.FleetManager.Response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Avisos para el usuario autenticado y solicitudes de creditos de combustible de los conductores
 * (que se envian como aviso al Administrador y al Tecnico de Mantenimiento).
 */
@RestController
@RequestMapping("/api/notificaciones")
public class NotificacionController {

    private final NotificacionService service;

    public NotificacionController(NotificacionService service) {
        this.service = service;
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/mias")
    public ResponseEntity<ApiResponse<List<NotificacionDTO>>> mias(Authentication authentication) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listarMias(authentication.getName())));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/mias/no-leidas")
    public ResponseEntity<ApiResponse<Map<String, Long>>> noLeidas(Authentication authentication) {
        long total = service.contarNoLeidas(authentication.getName());
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", Map.of("total", total)));
    }

    @PreAuthorize("isAuthenticated()")
    @PatchMapping("/{id}/leida")
    public ResponseEntity<ApiResponse<NotificacionDTO>> marcarLeida(@PathVariable Integer id, Authentication authentication) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Notificación marcada como leída", service.marcarLeida(id, authentication.getName())));
    }

    @PreAuthorize("isAuthenticated()")
    @PatchMapping("/mias/leidas")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> marcarTodas(Authentication authentication) {
        int total = service.marcarTodasLeidas(authentication.getName());
        return ResponseEntity.ok(new ApiResponse<>(true, "Notificaciones marcadas como leídas", Map.of("total", total)));
    }

    /** El conductor pide creditos de combustible; no se valida saldo ni galonaje previo. */
    @PreAuthorize("hasRole('Conductor')")
    @PostMapping("/solicitud-credito")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> solicitarCredito(
            @Valid @RequestBody SolicitudCreditoDTO dto, Authentication authentication) {
        int avisados = service.solicitarCredito(dto, authentication.getName());
        return ResponseEntity.ok(new ApiResponse<>(true, "Solicitud enviada al administrador y al técnico de mantenimiento", Map.of("avisados", avisados)));
    }
}
