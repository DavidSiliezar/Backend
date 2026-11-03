package ApiFleetManager.FleetManager.Tipo.Controller;

import ApiFleetManager.FleetManager.Response.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import ApiFleetManager.FleetManager.Tipo.DTO.TipoDTO;
import ApiFleetManager.FleetManager.Tipo.Service.TipoService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/tipos")

public class TipoController {

    private final TipoService service;

    public TipoController(TipoService service) {
        this.service = service;
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")

    @PostMapping
    public ResponseEntity<ApiResponse<TipoDTO>> crear(@Valid @RequestBody TipoDTO json) {
        TipoDTO objDTO = service.insertarDatos(json);
        log.info("Nuevo tipo ingresado {}", objDTO);
        ApiResponse<TipoDTO> respuesta = new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO);
        return ResponseEntity.ok(respuesta);
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping
    public ResponseEntity<ApiResponse<List<TipoDTO>>> obtenerTodos() {
        List<TipoDTO> listaDTO = service.listarTodos();
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", new ArrayList<>()));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TipoDTO>> obtenerPorId(@PathVariable Integer id) {
        TipoDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/nombre/{nombre}")
    public ResponseEntity<ApiResponse<List<TipoDTO>>> obtenerPorNombre(@PathVariable String nombre) {
        List<TipoDTO> lista = service.buscarPorNombre(nombre);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", lista));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminarInfo(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato con ID " + id + " eliminado exitosamente", null));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<TipoDTO>> actualizar(@PathVariable Integer id, @Valid @RequestBody TipoDTO dto) {
        TipoDTO objdto = service.actualizarInfo(id, dto);
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<TipoDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos) {
        TipoDTO objdto = service.actualizarParcial(id, campos);
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
