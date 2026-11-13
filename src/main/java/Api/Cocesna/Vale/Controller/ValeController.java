package Api.Cocesna.Vale.Controller;

import Api.Cocesna.Response.ApiResponse;
import Api.Cocesna.Vale.DTO.ResolverValeDTO;
import Api.Cocesna.Vale.DTO.SolicitudValeDTO;
import Api.Cocesna.Vale.DTO.SolicitudValeVistaDTO;
import Api.Cocesna.Vale.Service.ValeService;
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
 * Vales de combustible. Pedir: cualquier usuario autenticado (administrador o tecnico). Ver la bandeja completa:
 * Administrador y Tecnico. Aprobar / rechazar / eliminar: Administrador o quien tenga permiso de edicion de Creditos.
 */
@Slf4j
@RestController
@RequestMapping("/api/vales")
public class ValeController {

    private static final String TEMA = "/topic/vales";

    private final ValeService service;
    private final SimpMessagingTemplate messagingTemplate;

    public ValeController(ValeService service, SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void avisar() {
        try {
            messagingTemplate.convertAndSend(TEMA, "UPDATE");
        } catch (Exception e) {
            log.error("Error sending WebSocket message: ", e);
        }
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @PostMapping
    public ResponseEntity<ApiResponse<SolicitudValeVistaDTO>> crear(@Valid @RequestBody SolicitudValeDTO body, Authentication auth) {
        SolicitudValeVistaDTO dto = service.crear(body, auth.getName());
        avisar();
        return ResponseEntity.ok(new ApiResponse<>(true, "Solicitud de vales enviada al administrador", dto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @GetMapping
    public ResponseEntity<ApiResponse<List<SolicitudValeVistaDTO>>> listar(@RequestParam(required = false) String estado) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listar(estado)));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @GetMapping("/pendientes")
    public ResponseEntity<ApiResponse<Map<String, Object>>> pendientes() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("pendientes", service.pendientes());
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", r));
    }

    /** Solicitudes que hizo el usuario autenticado o que le toca recibir (app movil). */
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/mias")
    public ResponseEntity<ApiResponse<List<SolicitudValeVistaDTO>>> mias(Authentication auth) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.mias(auth.getName())));
    }

    @PreAuthorize("hasRole('Administrador') or @permisosCreditos.puedeEditar(authentication)")
    @PutMapping("/{id}/aprobar")
    public ResponseEntity<ApiResponse<SolicitudValeVistaDTO>> aprobar(@PathVariable Integer id,
                                                                      @Valid @RequestBody ResolverValeDTO body,
                                                                      Authentication auth) {
        SolicitudValeVistaDTO dto = service.aprobar(id, body, auth.getName());
        avisar();
        return ResponseEntity.ok(new ApiResponse<>(true, "Solicitud aprobada y vale firmado", dto));
    }

    @PreAuthorize("hasRole('Administrador') or @permisosCreditos.puedeEditar(authentication)")
    @PutMapping("/{id}/rechazar")
    public ResponseEntity<ApiResponse<SolicitudValeVistaDTO>> rechazar(@PathVariable Integer id,
                                                                       @Valid @RequestBody(required = false) ResolverValeDTO body,
                                                                       Authentication auth) {
        SolicitudValeVistaDTO dto = service.rechazar(id, body, auth.getName());
        avisar();
        return ResponseEntity.ok(new ApiResponse<>(true, "Solicitud rechazada", dto));
    }

    @PreAuthorize("hasRole('Administrador') or @permisosCreditos.puedeEditar(authentication)")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminar(id);
        avisar();
        return ResponseEntity.ok(new ApiResponse<>(true, "Solicitud eliminada", null));
    }
}
