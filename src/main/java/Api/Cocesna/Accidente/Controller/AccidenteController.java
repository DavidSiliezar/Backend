package Api.Cocesna.Accidente.Controller;

import Api.Cocesna.Accidente.DTO.AccidenteDTO;
import Api.Cocesna.Accidente.Service.AccidenteService;
import Api.Cocesna.Response.ApiResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/accidentes")
public class AccidenteController {

    private final AccidenteService service;

    private final org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate;

    public AccidenteController(AccidenteService service, org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void notifyClients() {
        messagingTemplate.convertAndSend("/topic/accidentes", "UPDATE");
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<AccidenteDTO>> crear(@Valid @RequestPart("datos") AccidenteDTO json, @RequestPart(value = "foto", required = false) MultipartFile foto) throws java.io.IOException {
        AccidenteDTO objDTO = service.insertarDatos(json, foto);
        log.info("Nuevo reporte de accidente ingresado {}", objDTO);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping
    public ResponseEntity<ApiResponse<org.springframework.data.domain.Page<AccidenteDTO>>> obtenerTodos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "idAccidente") String sort) {
        
        size = Math.min(Math.max(size, 5), 50);
        
        org.springframework.data.domain.Page<AccidenteDTO> listaDTO = service.listarTodos(page, size, sort);
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", org.springframework.data.domain.Page.empty()));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/propios")
    public ResponseEntity<ApiResponse<java.util.List<AccidenteDTO>>> propios(org.springframework.security.core.Authentication authentication) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listarPropios(authentication.getName())));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AccidenteDTO>> obtenerPorId(@PathVariable Integer id) {
        AccidenteDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminarInfo(id);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato con ID " + id + " eliminado exitosamente", null));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<AccidenteDTO>> actualizar(@PathVariable Integer id, @Valid @RequestPart("datos") AccidenteDTO dto, @RequestPart(value = "foto", required = false) MultipartFile foto) throws java.io.IOException {
        AccidenteDTO objdto = service.actualizarInfo(id, dto, foto);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<AccidenteDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos) {
        AccidenteDTO objdto = service.actualizarParcial(id, campos);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
