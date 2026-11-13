package Api.Cocesna.Usuario.Controller;

import Api.Cocesna.Response.ApiResponse;
import Api.Cocesna.Usuario.DTO.UsuarioDTO;
import Api.Cocesna.Usuario.Service.UsuarioService;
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

    @org.springframework.beans.factory.annotation.Autowired
    private Api.Cocesna.Usuario.PermisosTrabajadores permisos;

    private void notifyClients() {
        messagingTemplate.convertAndSend("/topic/usuarios", "UPDATE");
    }

    @PreAuthorize("@permisosTrabajadores.puedeEditar(authentication)")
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

    @PreAuthorize("@permisosTrabajadores.puedeEditar(authentication)")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(
            @PathVariable Integer id,
            @RequestParam(value = "claveAdmin", required = false) String claveAdmin,
            org.springframework.security.core.Authentication authentication) {
        permisos.exigirBaja(authentication.getName(), id, "eliminar");
        service.eliminarInfo(id, claveAdmin);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato con ID " + id + " eliminado exitosamente", null));
    }

    @PreAuthorize("isAuthenticated()")
    @PutMapping(value = "/{id}", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<UsuarioDTO>> actualizar(@PathVariable Integer id, @Valid @RequestPart("datos") UsuarioDTO dto, @RequestPart(value = "foto", required = false) org.springframework.web.multipart.MultipartFile foto, org.springframework.security.core.Authentication authentication) throws java.io.IOException {
        permisos.exigirEdicion(authentication.getName(), id, dto.getFkRol());
        UsuarioDTO objdto = service.actualizarInfo(id, dto, foto);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    /** Desactiva o reactiva una cuenta sin borrarla (queda el historial del trabajador). Solo Administrador. */
    @PreAuthorize("@permisosTrabajadores.puedeEditar(authentication)")
    @PatchMapping("/{id}/estado")
    public ResponseEntity<ApiResponse<UsuarioDTO>> cambiarEstado(
            @PathVariable Integer id,
            @RequestBody Map<String, Object> body,
            org.springframework.security.core.Authentication authentication) {
        Object valor = body.get("activo");
        boolean quiereActivar = valor instanceof Boolean b0 ? b0 : valor != null && Boolean.parseBoolean(valor.toString());
        if (valor != null && !quiereActivar) permisos.exigirBaja(authentication.getName(), id, "desactivar");
        if (valor == null) throw new IllegalArgumentException("El campo 'activo' es obligatorio");
        boolean activo = valor instanceof Boolean b ? b : Boolean.parseBoolean(valor.toString());
        Object motivo = body.get("motivo");
        UsuarioDTO dto = service.cambiarEstado(id, activo, motivo != null ? motivo.toString() : null, authentication.getName());
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, activo ? "Cuenta reactivada" : "Cuenta desactivada", dto));
    }

    /** Define qué pantallas del panel web puede ver el trabajador. Solo Administrador. */
    @PreAuthorize("@permisosTrabajadores.puedeEditar(authentication)")
    @PutMapping("/{id}/interfaces")
    public ResponseEntity<ApiResponse<UsuarioDTO>> actualizarInterfaces(
            @PathVariable Integer id,
            @RequestBody Map<String, List<String>> body,
            org.springframework.security.core.Authentication authentication) {
        permisos.exigirCambioDePermisos(authentication.getName(), id, body.get("interfaces"));
        UsuarioDTO dto = service.actualizarInterfaces(id, body.get("interfaces"));
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Interfaces actualizadas", dto));
    }

    @PreAuthorize("isAuthenticated()")
    @PostMapping(value = "/{id}/foto", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<UsuarioDTO>> actualizarFoto(@PathVariable Integer id, @RequestPart("foto") org.springframework.web.multipart.MultipartFile foto, org.springframework.security.core.Authentication authentication) throws java.io.IOException {
        permisos.exigirEdicion(authentication.getName(), id);
        UsuarioDTO objdto = service.actualizarFoto(id, foto);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Foto actualizada exitosamente", objdto));
    }

    @PreAuthorize("isAuthenticated()")
    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<UsuarioDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos, org.springframework.security.core.Authentication authentication) {
        Integer nuevoRol = campos.get("fkRol") == null ? null : Integer.valueOf(campos.get("fkRol").toString());
        permisos.exigirEdicion(authentication.getName(), id, nuevoRol);
        UsuarioDTO objdto = service.actualizarParcial(id, campos);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }
}
