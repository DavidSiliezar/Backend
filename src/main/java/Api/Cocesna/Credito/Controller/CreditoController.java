package Api.Cocesna.Credito.Controller;

import Api.Cocesna.Credito.DTO.CreditoRequestDTO;
import Api.Cocesna.Credito.DTO.CreditoResumenMesDTO;
import Api.Cocesna.Credito.DTO.CreditoVehiculoDTO;
import Api.Cocesna.Credito.DTO.CreditoVigenteDTO;
import Api.Cocesna.Credito.Service.CreditoService;
import Api.Cocesna.Response.ApiResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Creditos mensuales por vehiculo. Lectura: Administrador y Tecnico de Mantenimiento.
 * Escritura: solo Administrador.
 */
@Slf4j
@RestController
@RequestMapping("/api/creditos")
public class CreditoController {

    private final CreditoService service;
    private final SimpMessagingTemplate messagingTemplate;

    public CreditoController(CreditoService service, SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private Api.Cocesna.Notificacion.Service.CreditoMinimoService creditoMinimo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setCreditoMinimo(Api.Cocesna.Notificacion.Service.CreditoMinimoService creditoMinimo) {
        this.creditoMinimo = creditoMinimo;
    }

    private void notifyClients() {
        try {
            messagingTemplate.convertAndSend("/topic/creditos", "UPDATE");
        } catch (Exception e) {
            log.error("Error sending WebSocket message: ", e);
        }
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @GetMapping
    public ResponseEntity<ApiResponse<Page<CreditoVehiculoDTO>>> listar(
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) String periodo,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<CreditoVehiculoDTO> resultado = service.listar(tipo, periodo, q, page, size);
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", resultado));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @GetMapping("/resumen")
    public ResponseEntity<ApiResponse<List<CreditoResumenMesDTO>>> resumen(
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) Integer anio) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.resumenAnual(tipo, anio)));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @GetMapping("/resumen-vehiculos")
    public ResponseEntity<ApiResponse<List<CreditoVehiculoDTO>>> resumenPorVehiculo(
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) String periodo) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.resumenPorVehiculo(tipo, periodo)));
    }

    /** Solo lectura: creditos del vehiculo asignado al usuario autenticado (app movil del conductor). */
    @PreAuthorize("hasAnyRole('Conductor', 'Administrador', 'Técnico de Mantenimiento')")
    @GetMapping("/vehiculo-asignado")
    public ResponseEntity<ApiResponse<List<CreditoVehiculoDTO>>> vehiculoAsignado(
            @RequestParam(required = false) String periodo,
            Authentication authentication) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado",
                service.creditosDelVehiculoAsignado(authentication.getName(), periodo)));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @GetMapping("/vigentes")
    public ResponseEntity<ApiResponse<List<CreditoVigenteDTO>>> vigentes() {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.vigentes()));
    }

    @PreAuthorize("hasRole('Administrador') or @permisosCreditos.puedeEditar(authentication)")
    @PutMapping("/{tipo}/{idVehiculo}/{periodo}")
    public ResponseEntity<ApiResponse<CreditoVehiculoDTO>> asignar(
            @PathVariable String tipo,
            @PathVariable Integer idVehiculo,
            @PathVariable String periodo,
            @Valid @RequestBody CreditoRequestDTO body,
            Authentication authentication) {
        CreditoVehiculoDTO dto = service.asignar(tipo, idVehiculo, periodo, body.getMonto(), authentication.getName());
        notifyClients();
        if (creditoMinimo != null) creditoMinimo.revisarMesActualSinFallar();
        return ResponseEntity.ok(new ApiResponse<>(true, "Crédito actualizado exitosamente", dto));
    }
}
