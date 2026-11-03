package ApiFleetManager.FleetManager.Servicios.Controller;

import ApiFleetManager.FleetManager.Response.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import ApiFleetManager.FleetManager.Servicios.DTO.ServicioDTO;
import ApiFleetManager.FleetManager.Servicios.Service.ServicioService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/servicios")

public class ServicioController {

    private final ServicioService service;

    public ServicioController(ServicioService service) {
        this.service = service;
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @PostMapping
    public ResponseEntity<ApiResponse<ServicioDTO>> crear(@Valid @RequestBody ServicioDTO json) {
        ServicioDTO objDTO = service.insertarDatos(json);
        log.info("Nuevo servicio ingresado {}", objDTO);
        ApiResponse<ServicioDTO> respuesta = new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO);
        return ResponseEntity.ok(respuesta);
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping
    public ResponseEntity<ApiResponse<List<ServicioDTO>>> obtenerTodos() {
        List<ServicioDTO> listaDTO = service.listarTodos();
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", new ArrayList<>()));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ServicioDTO>> obtenerPorId(@PathVariable Integer id) {
        ServicioDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("isAuthenticated()")

    @GetMapping("/nombre/{nombre}")
    public ResponseEntity<ApiResponse<List<ServicioDTO>>> obtenerPorNombre(@PathVariable String nombre) {
        List<ServicioDTO> lista = service.buscarPorNombre(nombre);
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
    public ResponseEntity<ApiResponse<ServicioDTO>> actualizar(@PathVariable Integer id, @Valid @RequestBody ServicioDTO dto) {
        ServicioDTO objdto = service.actualizarInfo(id, dto);
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<ServicioDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos) {
        ServicioDTO objdto = service.actualizarParcial(id, campos);
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
