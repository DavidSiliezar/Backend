package Api.Cocesna.SolicitudCredito.Controller;

import Api.Cocesna.Response.ApiResponse;
import Api.Cocesna.SolicitudCredito.DTO.ResolverSolicitudDTO;
import Api.Cocesna.SolicitudCredito.DTO.SolicitudCreditoVistaDTO;
import Api.Cocesna.SolicitudCredito.Service.SolicitudCreditoService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bandeja de solicitudes de credito de combustible. Lectura: Administrador y Tecnico.
 * Aprobar / rechazar: Administrador o quien tenga permiso de edicion de Creditos.
 */
@Slf4j
@RestController
@RequestMapping("/api/solicitudes-credito")
public class SolicitudCreditoController {

    private final SolicitudCreditoService service;
    private final SimpMessagingTemplate messagingTemplate;

    public SolicitudCreditoController(SolicitudCreditoService service, SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void avisar(String... topicos) {
        for (String t : topicos) {
            try {
                messagingTemplate.convertAndSend(t, "UPDATE");
            } catch (Exception e) {
                log.error("Error sending WebSocket message: ", e);
            }
        }
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @GetMapping
    public ResponseEntity<ApiResponse<List<SolicitudCreditoVistaDTO>>> listar(@RequestParam(required = false) String estado) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listar(estado)));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @GetMapping("/pendientes")
    public ResponseEntity<ApiResponse<Map<String, Object>>> pendientes() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("pendientes", service.pendientes());
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", r));
    }

    /** Historial del conductor autenticado (app movil). */
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/mias")
    public ResponseEntity<ApiResponse<List<SolicitudCreditoVistaDTO>>> mias(Authentication auth) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.misSolicitudes(auth.getName())));
    }

    @PreAuthorize("hasRole('Administrador') or @permisosCreditos.puedeEditar(authentication)")
    @PutMapping("/{id}/aprobar")
    public ResponseEntity<ApiResponse<SolicitudCreditoVistaDTO>> aprobar(@PathVariable Integer id,
                                                                         @Valid @RequestBody(required = false) ResolverSolicitudDTO body,
                                                                         Authentication auth) {
        SolicitudCreditoVistaDTO dto = service.aprobar(id, body, auth.getName());
        avisar("/topic/solicitudes-credito", "/topic/creditos");
        return ResponseEntity.ok(new ApiResponse<>(true, "Solicitud aprobada y crédito sumado al mes actual", dto));
    }

    @PreAuthorize("hasRole('Administrador') or @permisosCreditos.puedeEditar(authentication)")
    @PutMapping("/{id}/rechazar")
    public ResponseEntity<ApiResponse<SolicitudCreditoVistaDTO>> rechazar(@PathVariable Integer id,
                                                                          @Valid @RequestBody(required = false) ResolverSolicitudDTO body,
                                                                          Authentication auth) {
        SolicitudCreditoVistaDTO dto = service.rechazar(id, body, auth.getName());
        avisar("/topic/solicitudes-credito");
        return ResponseEntity.ok(new ApiResponse<>(true, "Solicitud rechazada", dto));
    }

    @PreAuthorize("hasRole('Administrador') or @permisosCreditos.puedeEditar(authentication)")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminar(id);
        avisar("/topic/solicitudes-credito");
        return ResponseEntity.ok(new ApiResponse<>(true, "Solicitud eliminada", null));
    }
}
