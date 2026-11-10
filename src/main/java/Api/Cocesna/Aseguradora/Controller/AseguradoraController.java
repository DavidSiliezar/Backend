package Api.Cocesna.Aseguradora.Controller;

import Api.Cocesna.Aseguradora.DTO.AseguradoraDTO;
import Api.Cocesna.Aseguradora.Service.AseguradoraService;
import Api.Cocesna.Response.ApiResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/aseguradoras")
public class AseguradoraController {

    private final AseguradoraService service;
    private final SimpMessagingTemplate messagingTemplate;

    public AseguradoraController(AseguradoraService service, SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void avisar() {
        try {
            messagingTemplate.convertAndSend("/topic/aseguradoras", "UPDATE");
        } catch (Exception e) {
            log.error("Error sending WebSocket message: ", e);
        }
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping
    public ResponseEntity<ApiResponse<List<AseguradoraDTO>>> listar() {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listar()));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @PostMapping
    public ResponseEntity<ApiResponse<AseguradoraDTO>> crear(@Valid @RequestBody AseguradoraDTO dto) {
        AseguradoraDTO creada = service.crear(dto);
        avisar();
        return ResponseEntity.ok(new ApiResponse<>(true, "Aseguradora registrada", creada));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AseguradoraDTO>> actualizar(@PathVariable Integer id, @Valid @RequestBody AseguradoraDTO dto) {
        AseguradoraDTO actualizada = service.actualizar(id, dto);
        avisar();
        return ResponseEntity.ok(new ApiResponse<>(true, "Aseguradora actualizada", actualizada));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminar(id);
        avisar();
        return ResponseEntity.ok(new ApiResponse<>(true, "Aseguradora eliminada", null));
    }
}
