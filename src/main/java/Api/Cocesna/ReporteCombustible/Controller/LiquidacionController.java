package Api.Cocesna.ReporteCombustible.Controller;

import Api.Cocesna.ReporteCombustible.DTO.LiquidacionDTO.*;
import Api.Cocesna.ReporteCombustible.Service.LiquidacionService;
import Api.Cocesna.Response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

/** Cuadre de la liquidacion mensual y ajustes de centavos. Mismo permiso que "Facturas y reportes". */
@RestController
@RequestMapping("/api/combustible-liquidacion")
@PreAuthorize("@permisosFacturas.puede(authentication)")
public class LiquidacionController {

    private final LiquidacionService service;

    public LiquidacionController(LiquidacionService service) {
        this.service = service;
    }

    private static YearMonth mes(String texto) {
        try {
            return YearMonth.parse(texto);
        } catch (Exception e) {
            throw new IllegalArgumentException("El mes debe tener el formato yyyy-MM (por ejemplo 2026-10)");
        }
    }

    /** Cuadre del mes. "objetivo" (opcional) reemplaza al total de vales aprobados del mes. */
    @GetMapping("/cuadre")
    public ResponseEntity<ApiResponse<Cuadre>> cuadre(@RequestParam String mes, @RequestParam(required = false) Double objetivo) {
        if (objetivo != null && objetivo <= 0) throw new IllegalArgumentException("El objetivo debe ser mayor a 0");
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.cuadre(mes(mes), objetivo)));
    }

    @GetMapping("/ajustes")
    public ResponseEntity<ApiResponse<List<AjusteVista>>> ajustes(@RequestParam String mes) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.ajustes(mes(mes))));
    }

    @PostMapping("/ajustes")
    public ResponseEntity<ApiResponse<AjusteVista>> guardar(@Valid @RequestBody AjusteDTO dto, Authentication authentication) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Ajuste guardado", service.guardarAjuste(dto, authentication.getName())));
    }

    @DeleteMapping("/ajustes/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminarAjuste(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Ajuste eliminado", null));
    }
}
