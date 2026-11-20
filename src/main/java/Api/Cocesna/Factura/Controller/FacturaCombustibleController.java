package Api.Cocesna.Factura.Controller;

import Api.Cocesna.Factura.DTO.FacturaCombustibleDTO;
import Api.Cocesna.Factura.DTO.UltimoKmDTO;
import Api.Cocesna.Factura.Service.FacturaCombustibleService;
import Api.Cocesna.Response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** Facturas de combustible de la gasolinera. Solo administradores con la pantalla "Facturas y reportes". */
@RestController
@RequestMapping("/api/facturas-combustible")
@PreAuthorize("@permisosFacturas.puede(authentication)")
public class FacturaCombustibleController {

    private final FacturaCombustibleService service;

    public FacturaCombustibleController(FacturaCombustibleService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<FacturaCombustibleDTO>>> listar(
            @RequestParam(required = false) Integer vehiculo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listar(vehiculo, desde, hasta)));
    }

    /** Ultimo km final de la placa, para sugerir el km inicial de la siguiente factura (data = null si no hay). */
    @GetMapping("/ultimo-km")
    public ResponseEntity<ApiResponse<UltimoKmDTO>> ultimoKm(@RequestParam Integer vehiculo) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.ultimoKm(vehiculo)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FacturaCombustibleDTO>> obtener(@PathVariable Integer id) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", service.obtener(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<FacturaCombustibleDTO>> crear(@Valid @RequestBody FacturaCombustibleDTO dto,
                                                                    Authentication authentication) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Factura registrada exitosamente",
                service.crear(dto, authentication.getName())));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<FacturaCombustibleDTO>> actualizar(@PathVariable Integer id,
                                                                         @Valid @RequestBody FacturaCombustibleDTO dto) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Factura actualizada exitosamente", service.actualizar(id, dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminar(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Factura eliminada exitosamente", null));
    }
}
