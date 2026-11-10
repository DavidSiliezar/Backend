package Api.Cocesna.PrecioCombustible.Controller;

import Api.Cocesna.PrecioCombustible.DTO.PrecioCombustibleDTO;
import Api.Cocesna.PrecioCombustible.Service.PrecioCombustibleService;
import Api.Cocesna.Response.ApiResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Lectura: cualquier usuario autenticado (la app lo usa al registrar cargas). Escritura: Administrador y Tecnico. */
@Slf4j
@RestController
@RequestMapping("/api/precios-combustible")
@PreAuthorize("isAuthenticated()")
public class PrecioCombustibleController {

    private final PrecioCombustibleService service;
    private final SimpMessagingTemplate messagingTemplate;

    public PrecioCombustibleController(PrecioCombustibleService service, SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<PrecioCombustibleDTO>>> listar() {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listar()));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @PutMapping
    public ResponseEntity<ApiResponse<PrecioCombustibleDTO>> actualizar(@Valid @RequestBody PrecioCombustibleDTO body,
                                                                        Authentication auth) {
        PrecioCombustibleDTO dto = service.actualizar(body.getTipoCombustible(), body.getPrecio(), auth.getName());
        try {
            messagingTemplate.convertAndSend("/topic/precios-combustible", "UPDATE");
        } catch (Exception e) {
            log.error("Error sending WebSocket message: ", e);
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "Precio actualizado", dto));
    }
}
