package ApiFleetManager.FleetManager.Rol.Controller;

import ApiFleetManager.FleetManager.Response.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import ApiFleetManager.FleetManager.Rol.DTO.RolDTO;
import ApiFleetManager.FleetManager.Rol.Service.RolService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/rols")

public class RolController {

    private final RolService service;

    public RolController(RolService service) {
        this.service = service;
    }

    @PreAuthorize("hasRole('Administrador')")

    @PostMapping
    public ResponseEntity<ApiResponse<RolDTO>> crear(@Valid @RequestBody RolDTO json) {
        RolDTO objDTO = service.insertarDatos(json);
        log.info("Nuevo rol ingresado {}", objDTO);
        ApiResponse<RolDTO> respuesta = new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO);
        return ResponseEntity.ok(respuesta);
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping
    public ResponseEntity<ApiResponse<List<RolDTO>>> obtenerTodos() {
        List<RolDTO> listaDTO = service.listarTodos();
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", new ArrayList<>()));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RolDTO>> obtenerPorId(@PathVariable Integer id) {
        RolDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/nombre/{nombre}")
    public ResponseEntity<ApiResponse<List<RolDTO>>> obtenerPorNombre(@PathVariable String nombre) {
        List<RolDTO> lista = service.buscarPorNombre(nombre);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", lista));
    }

    @PreAuthorize("hasRole('Administrador')")

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminarInfo(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato con ID " + id + " eliminado exitosamente", null));
    }

    @PreAuthorize("hasRole('Administrador')")

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RolDTO>> actualizar(@PathVariable Integer id, @Valid @RequestBody RolDTO dto) {
        RolDTO objdto = service.actualizarInfo(id, dto);
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    @PreAuthorize("hasRole('Administrador')")

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<RolDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos) {
        RolDTO objdto = service.actualizarParcial(id, campos);
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
