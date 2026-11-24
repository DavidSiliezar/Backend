package Api.Cocesna.ValeControl.Controller;

import Api.Cocesna.Response.ApiResponse;
import Api.Cocesna.ValeControl.DTO.*;
import Api.Cocesna.ValeControl.Service.ValeControlService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Control de vales de combustible (correlativo, estados, inventario y compras a Puma). Mismo permiso que "Facturas y reportes". */
@RestController
@RequestMapping("/api/vales-control")
@PreAuthorize("@permisosFacturas.puede(authentication)")
public class ValeControlController {

    private final ValeControlService service;

    public ValeControlController(ValeControlService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ValeDTO>>> listar(@RequestParam(required = false) String estado,
                                                             @RequestParam(required = false) Integer denominacion,
                                                             @RequestParam(required = false) Integer compra,
                                                             @RequestParam(required = false) String texto) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listar(estado, denominacion, compra, texto)));
    }

    @GetMapping("/inventario")
    public ResponseEntity<ApiResponse<InventarioValesDTO>> inventario() {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.inventario()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<List<ValeDTO>>> ingresar(@Valid @RequestBody IngresoValesDTO dto, Authentication authentication) {
        List<ValeDTO> creados = service.ingresar(dto, authentication.getName());
        return ResponseEntity.ok(new ApiResponse<>(true, creados.size() + (creados.size() == 1 ? " vale registrado" : " vales registrados"), creados));
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<ApiResponse<ValeDTO>> cambiarEstado(@PathVariable Integer id, @Valid @RequestBody CambioEstadoValeDTO dto) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Vale actualizado", service.cambiarEstado(id, dto)));
    }

    @PatchMapping("/lote/estado")
    public ResponseEntity<ApiResponse<List<ValeDTO>>> cambiarEstadoLote(@Valid @RequestBody CambioEstadoValeDTO dto) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Vales actualizados", service.cambiarEstadoLote(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminar(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Vale eliminado", null));
    }

    // ---- compras a Puma

    @GetMapping("/compras")
    public ResponseEntity<ApiResponse<List<CompraValesDTO>>> compras() {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.listarCompras()));
    }

    @PostMapping("/compras")
    public ResponseEntity<ApiResponse<CompraValesDTO>> crearCompra(@Valid @RequestBody CompraValesDTO dto, Authentication authentication) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Compra registrada exitosamente", service.crearCompra(dto, authentication.getName())));
    }

    @PutMapping("/compras/{id}")
    public ResponseEntity<ApiResponse<CompraValesDTO>> editarCompra(@PathVariable Integer id, @Valid @RequestBody CompraValesDTO dto) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Compra actualizada exitosamente", service.editarCompra(id, dto)));
    }

    @DeleteMapping("/compras/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminarCompra(@PathVariable Integer id) {
        service.eliminarCompra(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Compra eliminada", null));
    }
}
