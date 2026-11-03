package ApiFleetManager.FleetManager.Marca.Controller;

import ApiFleetManager.FleetManager.Marca.DTO.MarcaDTO;
import org.springframework.security.access.prepost.PreAuthorize;
import ApiFleetManager.FleetManager.Marca.Service.MarcaService;
import ApiFleetManager.FleetManager.Response.ApiResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/marcas")

public class MarcaController {

    private final MarcaService service;

    private final org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate;

    public MarcaController(MarcaService service, org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void notifyClients() {
        messagingTemplate.convertAndSend("/topic/marcas", "UPDATE");
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")

    @PostMapping
    public ResponseEntity<ApiResponse<MarcaDTO>> crear(@Valid @RequestBody MarcaDTO json) {
        MarcaDTO objDTO = service.insertarDatos(json);
        log.info("Nueva marca ingresada {}", objDTO);
        ApiResponse<MarcaDTO> respuesta = new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO);
        notifyClients();
        return ResponseEntity.ok(respuesta);
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping
    public ResponseEntity<ApiResponse<List<MarcaDTO>>> obtenerTodos() {
        List<MarcaDTO> listaDTO = service.listarTodos();
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", new ArrayList<>()));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<MarcaDTO>> obtenerPorId(@PathVariable Integer id) {
        MarcaDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/nombre/{nombre}")
    public ResponseEntity<ApiResponse<List<MarcaDTO>>> obtenerPorNombre(@PathVariable String nombre) {
        List<MarcaDTO> lista = service.buscarPorNombre(nombre);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", lista));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminarInfo(id);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato con ID " + id + " eliminado exitosamente", null));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<MarcaDTO>> actualizar(@PathVariable Integer id, @Valid @RequestBody MarcaDTO dto) {
        MarcaDTO objdto = service.actualizarInfo(id, dto);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<MarcaDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos) {
        MarcaDTO objdto = service.actualizarParcial(id, campos);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
