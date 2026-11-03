package ApiFleetManager.FleetManager.Asignacionvehiculo.Controller;

import ApiFleetManager.FleetManager.Asignacionvehiculo.DTO.AsignacionvehiculoDTO;
import ApiFleetManager.FleetManager.Asignacionvehiculo.Service.AsignacionvehiculoService;
import ApiFleetManager.FleetManager.Response.ApiResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;

@Slf4j
@RestController
@RequestMapping("/api/asignaciones")
public class AsignacionvehiculoController {

    private final AsignacionvehiculoService service;

    public AsignacionvehiculoController(AsignacionvehiculoService service) {
        this.service = service;
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")
    @PostMapping
    public ResponseEntity<ApiResponse<AsignacionvehiculoDTO>> crear(@Valid @RequestBody AsignacionvehiculoDTO json) {
        AsignacionvehiculoDTO objDTO = service.insertarDatos(json);
        log.info("Nueva asignación ingresada {}", objDTO);
        ApiResponse<AsignacionvehiculoDTO> respuesta = new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO);
        return ResponseEntity.ok(respuesta);
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping
    public ResponseEntity<ApiResponse<org.springframework.data.domain.Page<AsignacionvehiculoDTO>>> obtenerTodos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size,
            @RequestParam(defaultValue = "idAsignacion") String sort) {
        
        size = Math.min(Math.max(size, 1), 200);
        
        org.springframework.data.domain.Page<AsignacionvehiculoDTO> listaDTO = service.listarTodos(page, size, sort);
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", org.springframework.data.domain.Page.empty()));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/conductor/{idUsuario}")
    public ResponseEntity<ApiResponse<List<AsignacionvehiculoDTO>>> obtenerPorConductor(@PathVariable Integer idUsuario) {
        List<AsignacionvehiculoDTO> lista = service.buscarPorUsuario(idUsuario);
        return ResponseEntity.ok(new ApiResponse<>(true, "Asignaciones del conductor", lista));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/usuario/{idUsuario}")
    public ResponseEntity<ApiResponse<List<AsignacionvehiculoDTO>>> obtenerPorUsuario(@PathVariable Integer idUsuario) {
        List<AsignacionvehiculoDTO> lista = service.buscarPorUsuario(idUsuario);
        return ResponseEntity.ok(new ApiResponse<>(true, "Asignaciones del usuario", lista));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AsignacionvehiculoDTO>> obtenerPorId(@PathVariable Integer id) {
        AsignacionvehiculoDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminarInfo(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato con ID " + id + " eliminado exitosamente", null));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AsignacionvehiculoDTO>> actualizar(@PathVariable Integer id, @Valid @RequestBody AsignacionvehiculoDTO dto) {
        AsignacionvehiculoDTO objdto = service.actualizarInfo(id, dto);
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Analista Administrativo')")
    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<AsignacionvehiculoDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos) {
        AsignacionvehiculoDTO objdto = service.actualizarParcial(id, campos);
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
