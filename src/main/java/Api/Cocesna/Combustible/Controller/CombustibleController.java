package Api.Cocesna.Combustible.Controller;

import Api.Cocesna.Combustible.DTO.CombustibleDTO;
import org.springframework.security.access.prepost.PreAuthorize;
import Api.Cocesna.Combustible.Service.CombustibleService;
import Api.Cocesna.Response.ApiResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/combustibles")

public class CombustibleController {

    private final CombustibleService service;

    private final org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate;

    public CombustibleController(CombustibleService service, org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private Api.Cocesna.Notificacion.Service.CreditoMinimoService creditoMinimo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setCreditoMinimo(Api.Cocesna.Notificacion.Service.CreditoMinimoService creditoMinimo) {
        this.creditoMinimo = creditoMinimo;
    }

    private void notifyClients() {
        messagingTemplate.convertAndSend("/topic/combustible", "UPDATE");
    }

    /** Tras registrar una carga se revisa si el crédito de combustible de la unidad llegó al mínimo (nunca falla). */
    private void revisarCreditoMinimo() {
        if (creditoMinimo != null) creditoMinimo.revisarMesActualSinFallar();
    }

    @PreAuthorize("isAuthenticated()")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<CombustibleDTO>> crear(@Valid @RequestPart("datos") CombustibleDTO json, @RequestPart(value = "foto", required = false) MultipartFile foto) throws java.io.IOException {
        CombustibleDTO objDTO = service.insertarDatos(json, foto);
        log.info("Nuevo registro de combustible ingresado {}", objDTO);
        ApiResponse<CombustibleDTO> respuesta = new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO);
        notifyClients();
        revisarCreditoMinimo();
        return ResponseEntity.ok(respuesta);
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping
    public ResponseEntity<ApiResponse<List<CombustibleDTO>>> obtenerTodos() {
        List<CombustibleDTO> listaDTO = service.listarTodos();
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", new ArrayList<>()));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CombustibleDTO>> obtenerPorId(@PathVariable Integer id) {
        CombustibleDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("hasRole('Administrador')")

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminarInfo(id);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato con ID " + id + " eliminado exitosamente", null));
    }

    @PreAuthorize("hasRole('Administrador')")

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<CombustibleDTO>> actualizar(@PathVariable Integer id, @Valid @RequestPart("datos") CombustibleDTO dto, @RequestPart(value = "foto", required = false) MultipartFile foto) throws java.io.IOException {
        CombustibleDTO objdto = service.actualizarInfo(id, dto, foto);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    /** El conductor corrige los galones de una de sus cargas; se avisa al administrador y al técnico. */
    @PreAuthorize("hasRole('Técnico de Mantenimiento')")
    @PatchMapping("/{id}/galonaje")
    public ResponseEntity<ApiResponse<CombustibleDTO>> editarGalonaje(
            @PathVariable Integer id,
            @Valid @RequestBody Api.Cocesna.Notificacion.DTO.EdicionGalonajeDTO dto,
            org.springframework.security.core.Authentication authentication) {
        CombustibleDTO objdto = service.editarGalonajeConductor(id, dto, authentication.getName());
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Galonaje actualizado. Se avisó al administrador y al técnico de mantenimiento.", objdto));
    }

    @PreAuthorize("hasRole('Administrador')")

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<CombustibleDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos) {
        CombustibleDTO objdto = service.actualizarParcial(id, campos);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
