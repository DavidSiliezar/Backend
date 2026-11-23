package Api.Cocesna.ReporteCombustible.Controller;

import Api.Cocesna.ReporteCombustible.DTO.ReporteCombustibleDTO.*;
import Api.Cocesna.ReporteCombustible.Service.ReporteCombustibleService;
import Api.Cocesna.Response.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Reportes de combustible (medicion, hojas por sitio con liquidacion y SAP, cuadre y rendimiento). */
@RestController
@RequestMapping("/api/combustible-reportes")
@PreAuthorize("@permisosFacturas.puede(authentication)")
public class ReporteCombustibleController {

    private final ReporteCombustibleService service;

    public ReporteCombustibleController(ReporteCombustibleService service) {
        this.service = service;
    }

    private static YearMonth mes(String texto) {
        try {
            return YearMonth.parse(texto);
        } catch (Exception e) {
            throw new IllegalArgumentException("El mes debe tener el formato yyyy-MM (por ejemplo 2026-10)");
        }
    }

    @GetMapping("/medicion")
    public ResponseEntity<ApiResponse<Medicion>> medicion(@RequestParam String mes) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.medicion(mes(mes))));
    }

    @GetMapping("/sitios")
    public ResponseEntity<ApiResponse<Sitios>> sitios(@RequestParam String mes) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.sitios(mes(mes))));
    }

    /** Facturas de plantas (sitios) que se liquidan en el mes, por planta. */
    @GetMapping("/plantas")
    public ResponseEntity<ApiResponse<Plantas>> plantas(@RequestParam String mes) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.plantas(mes(mes))));
    }

    @GetMapping("/cuadre")
    public ResponseEntity<ApiResponse<List<FilaCuadre>>> cuadre(@RequestParam String mes) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.cuadre(mes(mes))));
    }

    /** Niveles de combustible de salida y llegada de los viajes del mes, por placa (solo consulta). */
    @GetMapping("/niveles")
    public ResponseEntity<ApiResponse<List<FilaNiveles>>> niveles(@RequestParam String mes) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.niveles(mes(mes))));
    }

    @GetMapping("/rendimiento")
    public ResponseEntity<ApiResponse<List<FilaRendimiento>>> rendimiento(
            @RequestParam(defaultValue = "mes") String periodo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado",
                service.rendimiento(periodo, fecha == null ? LocalDate.now() : fecha)));
    }
}
