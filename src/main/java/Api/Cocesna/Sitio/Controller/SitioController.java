package Api.Cocesna.Sitio.Controller;

import Api.Cocesna.Response.ApiResponse;
import Api.Cocesna.Sitio.DTO.SitioDTO;
import Api.Cocesna.Sitio.Service.SitioService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Sitios (destinos) fijos. Lectura: Administrador y Tecnico. Alta, edicion y baja: solo Administrador. */
@Slf4j
@RestController
@RequestMapping("/api/sitios")
public class SitioController {

    private final SitioService service;
    private final SimpMessagingTemplate messagingTemplate;

    public SitioController(SitioService service, SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void notifyClients() {
        try {
            messagingTemplate.convertAndSend("/topic/sitios", "UPDATE");
        } catch (Exception e) {
            log.error("Error sending WebSocket message: ", e);
        }
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @GetMapping
    public ResponseEntity<ApiResponse<List<SitioDTO>>> listar(@RequestParam(defaultValue = "true") boolean soloActivos) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listar(soloActivos)));
    }

    @PreAuthorize("hasRole('Administrador')")
    @PostMapping
    public ResponseEntity<ApiResponse<SitioDTO>> crear(@Valid @RequestBody SitioDTO dto) {
        SitioDTO creado = service.crear(dto);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Sitio registrado exitosamente", creado));
    }

    @PreAuthorize("hasRole('Administrador')")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<SitioDTO>> actualizar(@PathVariable Integer id, @Valid @RequestBody SitioDTO dto) {
        SitioDTO actualizado = service.actualizar(id, dto);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Sitio actualizado exitosamente", actualizado));
    }

    @PreAuthorize("hasRole('Administrador')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminar(id);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Sitio eliminado exitosamente", null));
    }
}
