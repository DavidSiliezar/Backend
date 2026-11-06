package ApiFleetManager.FleetManager.Gasolinera.Controller;

import ApiFleetManager.FleetManager.Gasolinera.DTO.GasolineraDTO;
import ApiFleetManager.FleetManager.Gasolinera.Service.GasolineraService;
import ApiFleetManager.FleetManager.Response.ApiResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** CRUD de gasolineras. Los tres roles (Administrador, Tecnico de Mantenimiento y Conductor) pueden usarlo completo. */
@Slf4j
@RestController
@RequestMapping("/api/gasolineras")
@PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento', 'Conductor')")
public class GasolineraController {

    private final GasolineraService service;
    private final SimpMessagingTemplate messagingTemplate;

    public GasolineraController(GasolineraService service, SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void notifyClients() {
        try {
            messagingTemplate.convertAndSend("/topic/gasolineras", "UPDATE");
        } catch (Exception e) {
            log.error("Error sending WebSocket message: ", e);
        }
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<GasolineraDTO>>> listar(
            @RequestParam(defaultValue = "false") boolean soloActivas) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listar(soloActivas)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<GasolineraDTO>> obtenerPorId(@PathVariable Integer id) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", service.buscarPorId(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<GasolineraDTO>> crear(@Valid @RequestBody GasolineraDTO dto,
                                                            Authentication authentication) {
        GasolineraDTO creada = service.crear(dto, authentication.getName());
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Gasolinera registrada exitosamente", creada));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<GasolineraDTO>> actualizar(@PathVariable Integer id,
                                                                 @Valid @RequestBody GasolineraDTO dto) {
        GasolineraDTO actualizada = service.actualizar(id, dto);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Gasolinera actualizada exitosamente", actualizada));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminar(id);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Gasolinera eliminada exitosamente", null));
    }
}
