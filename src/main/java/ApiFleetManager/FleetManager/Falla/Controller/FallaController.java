package ApiFleetManager.FleetManager.Falla.Controller;

import ApiFleetManager.FleetManager.Falla.DTO.CategoriaFallaDTO;
import ApiFleetManager.FleetManager.Falla.DTO.CategoriaFallaRequestDTO;
import ApiFleetManager.FleetManager.Falla.DTO.FallaDTO;
import ApiFleetManager.FleetManager.Falla.DTO.FallaEstadoDTO;
import ApiFleetManager.FleetManager.Falla.DTO.FallaResumenDTO;
import ApiFleetManager.FleetManager.Falla.Service.FallaService;
import ApiFleetManager.FleetManager.Response.ApiResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/fallas")
public class FallaController {

    private static final String ROLES_GESTION = "hasAnyRole('Administrador', 'Técnico de Mantenimiento')";

    private final FallaService service;
    private final SimpMessagingTemplate messagingTemplate;

    public FallaController(FallaService service, SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void notifyClients() {
        messagingTemplate.convertAndSend("/topic/fallas", "UPDATE");
    }

    /** El conductor reporta una falla de uno de sus vehículos asignados (foto opcional). */
    @PreAuthorize("hasAnyRole('Conductor', 'Administrador')")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<FallaDTO>> crear(
            @Valid @RequestPart("datos") FallaDTO dto,
            @RequestPart(value = "foto", required = false) MultipartFile foto,
            Authentication authentication) throws IOException {
        FallaDTO creada = service.crear(dto, foto, authentication.getName());
        log.info("Nueva falla reportada {}", creada.getIdFalla());
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Falla reportada exitosamente", creada));
    }

    /** Reportes del propio usuario autenticado. */
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/propias")
    public ResponseEntity<ApiResponse<List<FallaDTO>>> propias(Authentication authentication) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listarPropias(authentication.getName())));
    }

    @PreAuthorize(ROLES_GESTION)
    @GetMapping
    public ResponseEntity<ApiResponse<Page<FallaDTO>>> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String gravedad,
            @RequestParam(required = false) String categoria,
            @RequestParam(required = false) Integer idVehiculo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String q) {
        size = Math.min(Math.max(size, 1), 1000);
        Page<FallaDTO> data = service.listar(page, size, estado, gravedad, categoria, idVehiculo, desde, hasta, q);
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", data));
    }

    @PreAuthorize(ROLES_GESTION)
    @GetMapping("/resumen")
    public ResponseEntity<ApiResponse<FallaResumenDTO>> resumen() {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.resumen()));
    }

    /** Catálogo de categorías (lo usa el conductor en el formulario y admin/técnico en filtros y reportes). */
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/categorias")
    public ResponseEntity<ApiResponse<List<CategoriaFallaDTO>>> categorias() {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listarCategorias()));
    }

    @PreAuthorize(ROLES_GESTION)
    @PostMapping("/categorias")
    public ResponseEntity<ApiResponse<CategoriaFallaDTO>> crearCategoria(@Valid @RequestBody CategoriaFallaRequestDTO body) {
        CategoriaFallaDTO creada = service.crearCategoria(body.getNombre());
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Categoría creada exitosamente", creada));
    }

    @PreAuthorize(ROLES_GESTION)
    @DeleteMapping("/categorias/{clave}")
    public ResponseEntity<ApiResponse<Void>> eliminarCategoria(@PathVariable String clave) {
        service.eliminarCategoria(clave);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Categoría eliminada exitosamente", null));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FallaDTO>> obtenerPorId(@PathVariable Integer id, Authentication authentication) {
        boolean puedeVerTodas = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("Administrador") || a.getAuthority().equals("Técnico de Mantenimiento"));
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado",
                service.buscarPorId(id, authentication.getName(), puedeVerTodas)));
    }

    @PreAuthorize(ROLES_GESTION)
    @PatchMapping("/{id}/estado")
    public ResponseEntity<ApiResponse<FallaDTO>> cambiarEstado(
            @PathVariable Integer id,
            @Valid @RequestBody FallaEstadoDTO body,
            Authentication authentication) {
        FallaDTO dto = service.cambiarEstado(id, body, authentication.getName());
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Estado actualizado exitosamente", dto));
    }
}
