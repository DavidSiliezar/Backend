package ApiFleetManager.FleetManager.Detallemantenimiento.Controller;

import ApiFleetManager.FleetManager.Detallemantenimiento.DTO.DetallemantenimientoDTO;
import org.springframework.security.access.prepost.PreAuthorize;
import ApiFleetManager.FleetManager.Detallemantenimiento.Service.DetallemantenimientoService;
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
@RequestMapping("/api/detallemantenimientos")

public class DetallemantenimientoController {

    private final DetallemantenimientoService service;

    public DetallemantenimientoController(DetallemantenimientoService service) {
        this.service = service;
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @PostMapping
    public ResponseEntity<ApiResponse<DetallemantenimientoDTO>> crear(@Valid @RequestBody DetallemantenimientoDTO json) {
        DetallemantenimientoDTO objDTO = service.insertarDatos(json);
        log.info("Nuevo detalle de mantenimiento ingresado {}", objDTO);
        ApiResponse<DetallemantenimientoDTO> respuesta = new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO);
        return ResponseEntity.ok(respuesta);
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping
    public ResponseEntity<ApiResponse<List<DetallemantenimientoDTO>>> obtenerTodos() {
        List<DetallemantenimientoDTO> listaDTO = service.listarTodos();
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", new ArrayList<>()));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DetallemantenimientoDTO>> obtenerPorId(@PathVariable Integer id) {
        DetallemantenimientoDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminarInfo(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato con ID " + id + " eliminado exitosamente", null));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<DetallemantenimientoDTO>> actualizar(@PathVariable Integer id, @Valid @RequestBody DetallemantenimientoDTO dto) {
        DetallemantenimientoDTO objdto = service.actualizarInfo(id, dto);
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<DetallemantenimientoDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos) {
        DetallemantenimientoDTO objdto = service.actualizarParcial(id, campos);
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
