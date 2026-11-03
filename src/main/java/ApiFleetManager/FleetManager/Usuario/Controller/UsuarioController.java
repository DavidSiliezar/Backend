package ApiFleetManager.FleetManager.Usuario.Controller;

import ApiFleetManager.FleetManager.Response.ApiResponse;
import ApiFleetManager.FleetManager.Usuario.DTO.UsuarioDTO;
import ApiFleetManager.FleetManager.Usuario.Service.UsuarioService;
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
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService service;

    private final org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate;

    public UsuarioController(UsuarioService service, org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void notifyClients() {
        messagingTemplate.convertAndSend("/topic/usuarios", "UPDATE");
    }

    @PreAuthorize("hasRole('Administrador')")
    @PostMapping(consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<UsuarioDTO>> crear(@Valid @RequestPart("datos") UsuarioDTO json, @RequestPart(value = "foto", required = false) org.springframework.web.multipart.MultipartFile foto) throws java.io.IOException {
        UsuarioDTO objDTO = service.insertarDatos(json, foto);
        log.info("Nuevo usuario registrado con éxito: {}", objDTO.getIdUsuario());
        ApiResponse<UsuarioDTO> respuesta = new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO);
        notifyClients();
        return ResponseEntity.ok(respuesta);
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping
    public ResponseEntity<ApiResponse<org.springframework.data.domain.Page<UsuarioDTO>>> obtenerTodos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "idUsuario") String sort) {
        
        size = Math.min(Math.max(size, 5), 50);
        
        org.springframework.data.domain.Page<UsuarioDTO> listaDTO = service.listarTodos(page, size, sort);
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", org.springframework.data.domain.Page.empty()));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UsuarioDTO>> obtenerPorId(@PathVariable Integer id) {
        UsuarioDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/nombre/{nombre}")
    public ResponseEntity<ApiResponse<List<UsuarioDTO>>> obtenerPorNombre(@PathVariable String nombre) {
        List<UsuarioDTO> lista = service.buscarPorNombre(nombre);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", lista));
    }

    @PreAuthorize("hasRole('Administrador')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(
            @PathVariable Integer id,
            @RequestParam(value = "claveAdmin", required = false) String claveAdmin) {
        service.eliminarInfo(id, claveAdmin);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato con ID " + id + " eliminado exitosamente", null));
    }

    @PreAuthorize("isAuthenticated()")
    @PutMapping(value = "/{id}", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<UsuarioDTO>> actualizar(@PathVariable Integer id, @Valid @RequestPart("datos") UsuarioDTO dto, @RequestPart(value = "foto", required = false) org.springframework.web.multipart.MultipartFile foto) throws java.io.IOException {
        UsuarioDTO objdto = service.actualizarInfo(id, dto, foto);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    @PreAuthorize("isAuthenticated()")
    @PostMapping(value = "/{id}/foto", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<UsuarioDTO>> actualizarFoto(@PathVariable Integer id, @RequestPart("foto") org.springframework.web.multipart.MultipartFile foto) throws java.io.IOException {
        UsuarioDTO objdto = service.actualizarFoto(id, foto);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Foto actualizada exitosamente", objdto));
    }

    @PreAuthorize("isAuthenticated()")
    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<UsuarioDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos) {
        UsuarioDTO objdto = service.actualizarParcial(id, campos);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
