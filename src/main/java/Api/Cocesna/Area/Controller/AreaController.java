package Api.Cocesna.Area.Controller;

import Api.Cocesna.Area.DTO.AreaDTO;
import Api.Cocesna.Area.Service.AreaService;
import Api.Cocesna.Response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Areas de la empresa. Lectura: Administrador y Tecnico. Alta, edicion y baja: solo Administrador. */
@RestController
@RequestMapping("/api/areas")
public class AreaController {

    private final AreaService service;

    public AreaController(AreaService service) {
        this.service = service;
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @GetMapping
    public ResponseEntity<ApiResponse<List<AreaDTO>>> listar(@RequestParam(defaultValue = "true") boolean soloActivas) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listar(soloActivas)));
    }

    @PreAuthorize("hasRole('Administrador')")
    @PostMapping
    public ResponseEntity<ApiResponse<AreaDTO>> crear(@Valid @RequestBody AreaDTO dto) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Area registrada exitosamente", service.crear(dto)));
    }

    @PreAuthorize("hasRole('Administrador')")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AreaDTO>> actualizar(@PathVariable Integer id, @Valid @RequestBody AreaDTO dto) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Area actualizada exitosamente", service.actualizar(id, dto)));
    }

    @PreAuthorize("hasRole('Administrador')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminar(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Area eliminada exitosamente", null));
    }
}
