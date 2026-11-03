package ApiFleetManager.FleetManager.Taller.Controller;

import ApiFleetManager.FleetManager.Response.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import ApiFleetManager.FleetManager.Taller.DTO.TallerDTO;
import ApiFleetManager.FleetManager.Taller.Service.TallerService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/talleres")

public class TallerController {

    private final TallerService service;

    private final org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate;

    public TallerController(TallerService service, org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void notifyClients() {
        messagingTemplate.convertAndSend("/topic/talleres", "UPDATE");
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @PostMapping
    public ResponseEntity<ApiResponse<TallerDTO>> crear(@Valid @RequestBody TallerDTO json) {
        TallerDTO objDTO = service.insertarDatos(json);
        log.info("Nuevo taller ingresado {}", objDTO);
        ApiResponse<TallerDTO> respuesta = new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO);
        notifyClients();
        return ResponseEntity.ok(respuesta);
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping
    public ResponseEntity<ApiResponse<List<TallerDTO>>> obtenerTodos() {
        List<TallerDTO> listaDTO = service.listarTodos();
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", new ArrayList<>()));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TallerDTO>> obtenerPorId(@PathVariable Integer id) {
        TallerDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/nombre/{nombre}")
    public ResponseEntity<ApiResponse<List<TallerDTO>>> obtenerPorNombre(@PathVariable String nombre) {
        List<TallerDTO> lista = service.buscarPorNombre(nombre);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", lista));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminarInfo(id);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato con ID " + id + " eliminado exitosamente", null));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<TallerDTO>> actualizar(@PathVariable Integer id, @Valid @RequestBody TallerDTO dto) {
        TallerDTO objdto = service.actualizarInfo(id, dto);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<TallerDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos) {
        TallerDTO objdto = service.actualizarParcial(id, campos);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
