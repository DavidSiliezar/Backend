package Api.Cocesna.Cotizacion.Controller;

import Api.Cocesna.Cotizacion.DTO.CotizacionDTO;
import Api.Cocesna.Cotizacion.DTO.ElegirCotizacionDTO;
import Api.Cocesna.Cotizacion.Service.CotizacionService;
import Api.Cocesna.Response.ApiResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Cotizaciones de talleres por mantenimiento. Administrador y Tecnico de Mantenimiento. */
@Slf4j
@RestController
@RequestMapping("/api/cotizaciones")
@PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
public class CotizacionController {

    private final CotizacionService service;
    private final SimpMessagingTemplate messagingTemplate;

    public CotizacionController(CotizacionService service, SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void avisar() {
        try {
            messagingTemplate.convertAndSend("/topic/cotizaciones", "UPDATE");
            messagingTemplate.convertAndSend("/topic/mantenimientos", "UPDATE");
        } catch (Exception e) {
            log.error("Error sending WebSocket message: ", e);
        }
    }

    @GetMapping("/registro/{idRegistro}")
    public ResponseEntity<ApiResponse<List<CotizacionDTO>>> listar(@PathVariable Integer idRegistro) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listar(idRegistro)));
    }

    @PostMapping("/registro/{idRegistro}")
    public ResponseEntity<ApiResponse<List<CotizacionDTO>>> agregar(@PathVariable Integer idRegistro,
                                                                    @Valid @RequestBody CotizacionDTO dto, Authentication auth) {
        List<CotizacionDTO> lista = service.agregar(idRegistro, dto, auth.getName());
        avisar();
        return ResponseEntity.ok(new ApiResponse<>(true, "Cotización registrada", lista));
    }

    @PutMapping("/{id}/elegir")
    public ResponseEntity<ApiResponse<List<CotizacionDTO>>> elegir(@PathVariable Integer id,
                                                                   @Valid @RequestBody(required = false) ElegirCotizacionDTO dto) {
        List<CotizacionDTO> lista = service.elegir(id, dto);
        avisar();
        return ResponseEntity.ok(new ApiResponse<>(true, "Cotización elegida; el taller del mantenimiento se actualizó", lista));
    }

    @DeleteMapping("/registro/{idRegistro}/eleccion")
    public ResponseEntity<ApiResponse<List<CotizacionDTO>>> deshacerEleccion(@PathVariable Integer idRegistro) {
        List<CotizacionDTO> lista = service.deshacerEleccion(idRegistro);
        avisar();
        return ResponseEntity.ok(new ApiResponse<>(true, "Elección deshecha", lista));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<List<CotizacionDTO>>> eliminar(@PathVariable Integer id) {
        List<CotizacionDTO> lista = service.eliminar(id);
        avisar();
        return ResponseEntity.ok(new ApiResponse<>(true, "Cotización eliminada", lista));
    }
}
