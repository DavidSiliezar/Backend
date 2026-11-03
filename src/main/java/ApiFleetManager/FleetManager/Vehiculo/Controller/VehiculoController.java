package ApiFleetManager.FleetManager.Vehiculo.Controller;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import ApiFleetManager.FleetManager.Response.ApiResponse;
import ApiFleetManager.FleetManager.Vehiculo.DTO.VehiculoDTO;
import ApiFleetManager.FleetManager.Vehiculo.Service.VehiculoService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;

@Slf4j
@RestController
@RequestMapping("/api/vehiculos")
public class VehiculoController {

    private final VehiculoService service;
    private final SimpMessagingTemplate messagingTemplate;

    public VehiculoController(VehiculoService service, SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void notifyClients() {
        try {
            messagingTemplate.convertAndSend("/topic/vehiculos", "UPDATE");
        } catch (Exception e) {
            log.error("Error sending WebSocket message: ", e);
        }
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")
    @PostMapping(consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<VehiculoDTO>> crear(
            @Valid @RequestPart("datos") VehiculoDTO json,
            @RequestPart(value = "foto", required = false) org.springframework.web.multipart.MultipartFile[] foto,
            @RequestPart(value = "fotos", required = false) org.springframework.web.multipart.MultipartFile[] fotos) throws java.io.IOException {
        VehiculoDTO objDTO = service.insertarDatosMultiples(json, foto, fotos);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping
    public ResponseEntity<ApiResponse<org.springframework.data.domain.Page<VehiculoDTO>>> obtenerTodos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "1000") int size,
            @RequestParam(defaultValue = "idVehiculo") String sort) {
        
        size = Math.min(Math.max(size, 1), 1000);
        
        org.springframework.data.domain.Page<VehiculoDTO> listaDTO = service.listarTodos(page, size, sort);
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", org.springframework.data.domain.Page.empty()));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<VehiculoDTO>> obtenerPorId(@PathVariable Integer id) {
        VehiculoDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/placa/{placa}")
    public ResponseEntity<ApiResponse<VehiculoDTO>> obtenerPorPlaca(@PathVariable String placa) {
        VehiculoDTO dto = service.buscarPorPlaca(placa);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminarInfo(id);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato con ID " + id + " eliminado exitosamente", null));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")
    @PutMapping(value = "/{id}", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<VehiculoDTO>> actualizar(
            @PathVariable Integer id,
            @Valid @RequestPart("datos") VehiculoDTO dto,
            @RequestPart(value = "foto", required = false) org.springframework.web.multipart.MultipartFile[] foto,
            @RequestPart(value = "fotos", required = false) org.springframework.web.multipart.MultipartFile[] fotos) throws java.io.IOException {
        VehiculoDTO objdto = service.actualizarInfoMultiples(id, dto, foto, fotos);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    @PreAuthorize("isAuthenticated()")
    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<VehiculoDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos) {
        VehiculoDTO objdto = service.actualizarParcial(id, campos);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
