package ApiFleetManager.FleetManager.Modelo.Controller;

import ApiFleetManager.FleetManager.Modelo.DTO.ModeloDTO;
import org.springframework.security.access.prepost.PreAuthorize;
import ApiFleetManager.FleetManager.Modelo.Service.ModeloService;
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
@RequestMapping("/api/modelos")

public class ModeloController {

    private final ModeloService service;

    private final org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate;

    public ModeloController(ModeloService service, org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void notifyClients() {
        messagingTemplate.convertAndSend("/topic/modelos", "UPDATE");
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")

    @PostMapping
    public ResponseEntity<ApiResponse<ModeloDTO>> crear(@Valid @RequestBody ModeloDTO json) {
        ModeloDTO objDTO = service.insertarDatos(json);
        log.info("Nuevo modelo ingresado {}", objDTO);
        ApiResponse<ModeloDTO> respuesta = new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO);
        notifyClients();
        return ResponseEntity.ok(respuesta);
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping
    public ResponseEntity<ApiResponse<List<ModeloDTO>>> obtenerTodos() {
        List<ModeloDTO> listaDTO = service.listarTodos();
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", new ArrayList<>()));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ModeloDTO>> obtenerPorId(@PathVariable Integer id) {
        ModeloDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/nombre/{nombre}")
    public ResponseEntity<ApiResponse<List<ModeloDTO>>> obtenerPorNombre(@PathVariable String nombre) {
        List<ModeloDTO> lista = service.buscarPorNombre(nombre);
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
    public ResponseEntity<ApiResponse<ModeloDTO>> actualizar(@PathVariable Integer id, @Valid @RequestBody ModeloDTO dto) {
        ModeloDTO objdto = service.actualizarInfo(id, dto);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<ModeloDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos) {
        ModeloDTO objdto = service.actualizarParcial(id, campos);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
