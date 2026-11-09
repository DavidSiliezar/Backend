package Api.Cocesna.Notificacion.Controller;

import Api.Cocesna.Notificacion.DTO.RecordatorioConfigDTO;
import Api.Cocesna.Notificacion.Service.RecordatorioConfigService;
import Api.Cocesna.Response.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Ajustes de los recordatorios (mantenimiento programado y mínimo de crédito de combustible). */
@RestController
@RequestMapping("/api/recordatorios")
@PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
public class RecordatorioController {

    private final RecordatorioConfigService service;

    public RecordatorioController(RecordatorioConfigService service) {
        this.service = service;
    }

    @GetMapping("/config")
    public ResponseEntity<ApiResponse<RecordatorioConfigDTO>> obtener() {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.obtener()));
    }

    @PutMapping("/config")
    public ResponseEntity<ApiResponse<RecordatorioConfigDTO>> guardar(@RequestBody RecordatorioConfigDTO dto, Authentication auth) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Recordatorios actualizados", service.guardar(dto, auth.getName())));
    }
}
