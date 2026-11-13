package Api.Cocesna.Aseguradora.Controller;

import Api.Cocesna.Aseguradora.DTO.AseguradoraDTO;
import Api.Cocesna.Aseguradora.Service.AseguradoraService;
import Api.Cocesna.Response.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Solo lectura: la unica aseguradora es ACSA y se mantiene fija (sin alta, edicion ni baja). */
@RestController
@RequestMapping("/api/aseguradoras")
public class AseguradoraController {

    private final AseguradoraService service;

    public AseguradoraController(AseguradoraService service) {
        this.service = service;
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping
    public ResponseEntity<ApiResponse<List<AseguradoraDTO>>> listar() {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listar()));
    }
}
