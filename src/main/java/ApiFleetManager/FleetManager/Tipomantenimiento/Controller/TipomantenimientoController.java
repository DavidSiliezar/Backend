package ApiFleetManager.FleetManager.Tipomantenimiento.Controller;

import ApiFleetManager.FleetManager.Response.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import ApiFleetManager.FleetManager.Tipomantenimiento.DTO.TipomantenimientoDTO;
import ApiFleetManager.FleetManager.Tipomantenimiento.Service.TipomantenimientoService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/tipomantenimientos")

public class TipomantenimientoController {

    private final TipomantenimientoService service;

    public TipomantenimientoController(TipomantenimientoService service) {
        this.service = service;
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @PostMapping
    public ResponseEntity<ApiResponse<TipomantenimientoDTO>> crear(@Valid @RequestBody TipomantenimientoDTO json) {
        TipomantenimientoDTO objDTO = service.insertarDatos(json);
        log.info("Nuevo tipo de mantenimiento ingresado {}", objDTO);
        ApiResponse<TipomantenimientoDTO> respuesta = new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO);
        return ResponseEntity.ok(respuesta);
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping
    public ResponseEntity<ApiResponse<List<TipomantenimientoDTO>>> obtenerTodos() {
        List<TipomantenimientoDTO> listaDTO = service.listarTodos();
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", new ArrayList<>()));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TipomantenimientoDTO>> obtenerPorId(@PathVariable Integer id) {
        TipomantenimientoDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/nombre/{nombre}")
    public ResponseEntity<ApiResponse<List<TipomantenimientoDTO>>> obtenerPorNombre(@PathVariable String nombre) {
        List<TipomantenimientoDTO> lista = service.buscarPorNombre(nombre);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", lista));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminarInfo(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato con ID " + id + " eliminado exitosamente", null));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<TipomantenimientoDTO>> actualizar(@PathVariable Integer id, @Valid @RequestBody TipomantenimientoDTO dto) {
        TipomantenimientoDTO objdto = service.actualizarInfo(id, dto);
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<TipomantenimientoDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos) {
        TipomantenimientoDTO objdto = service.actualizarParcial(id, campos);
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
