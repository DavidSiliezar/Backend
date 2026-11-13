package Api.Cocesna.Registromantenimiento.Controller;

import Api.Cocesna.Registromantenimiento.DTO.RegistromantenimientoDTO;
import Api.Cocesna.Registromantenimiento.Service.RegistromantenimientoService;
import Api.Cocesna.Response.ApiResponse;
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
@RequestMapping("/api/registromantenimientos")
public class RegistromantenimientoController {

    private final RegistromantenimientoService service;

    private final Api.Cocesna.Registromantenimiento.Service.MantenimientoCompletarService completarService;

    private final org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate;

    private Api.Cocesna.Notificacion.Service.MantenimientoRecordatorioService recordatorios;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setRecordatorios(Api.Cocesna.Notificacion.Service.MantenimientoRecordatorioService recordatorios) {
        this.recordatorios = recordatorios;
    }

    /** Avisa a todos los técnicos cuando hay (o se reprograma) un mantenimiento en estado Programado. */
    private void avisarProgramacion(Integer idRegistro) {
        if (recordatorios == null || idRegistro == null) return;
        try {
            recordatorios.notificarProgramacion(idRegistro);
        } catch (Exception e) {
            // el aviso nunca debe impedir guardar el mantenimiento
            org.slf4j.LoggerFactory.getLogger(RegistromantenimientoController.class).warn("No se pudo notificar la programacion {}: {}", idRegistro, e.getMessage());
        }
    }

    public RegistromantenimientoController(RegistromantenimientoService service, Api.Cocesna.Registromantenimiento.Service.MantenimientoCompletarService completarService, org.springframework.messaging.simp.SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.completarService = completarService;
        this.messagingTemplate = messagingTemplate;
    }

    private void notifyClients() {
        messagingTemplate.convertAndSend("/topic/mantenimientos", "UPDATE");
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @PostMapping(consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<RegistromantenimientoDTO>> crear(@Valid @RequestPart("datos") RegistromantenimientoDTO json, @RequestPart(value = "foto", required = false) org.springframework.web.multipart.MultipartFile foto, org.springframework.security.core.Authentication authentication) throws java.io.IOException {
        RegistromantenimientoDTO objDTO = service.insertarDatos(json, foto, authentication.getName());
        notifyClients();
        avisarProgramacion(objDTO.getIdRegistromantenimiento());
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato ingresado exitosamente", objDTO));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping
    public ResponseEntity<ApiResponse<org.springframework.data.domain.Page<RegistromantenimientoDTO>>> obtenerTodos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "idRegistromantenimiento") String sort) {
        
        size = Math.min(Math.max(size, 5), 1000);
        
        org.springframework.data.domain.Page<RegistromantenimientoDTO> listaDTO = service.listarTodos(page, size, sort);
        if (listaDTO != null && !listaDTO.isEmpty()) {
            return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", listaDTO));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "No hay datos por mostrar", org.springframework.data.domain.Page.empty()));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/estadisticas/reparaciones-completadas")
    public ResponseEntity<ApiResponse<Map<String, Object>>> contarReparacionesCompletadas(
            @RequestParam(defaultValue = "mes") String periodo) {
        Map<String, Object> conteo = service.contarReparacionesCompletadas(periodo);
        return ResponseEntity.ok(new ApiResponse<>(true, "Conteo de reparaciones completadas", conteo));
    }

    /** Mantenimientos programados de hoy a los proximos N dias; con incluirVencidos suma los de los ultimos 60 dias sin atender. */
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/proximos")
    public ResponseEntity<ApiResponse<java.util.List<RegistromantenimientoDTO>>> proximos(
            @RequestParam(defaultValue = "7") int dias,
            @RequestParam(defaultValue = "false") boolean incluirVencidos) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.proximos(dias, incluirVencidos)));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RegistromantenimientoDTO>> obtenerPorId(@PathVariable Integer id) {
        RegistromantenimientoDTO dto = service.buscarPorId(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", dto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Integer id) {
        service.eliminarInfo(id);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato con ID " + id + " eliminado exitosamente", null));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @PutMapping(value = "/{id}", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<RegistromantenimientoDTO>> actualizar(@PathVariable Integer id, @Valid @RequestPart("datos") RegistromantenimientoDTO dto, @RequestPart(value = "foto", required = false) org.springframework.web.multipart.MultipartFile foto, org.springframework.security.core.Authentication authentication) throws java.io.IOException {
        RegistromantenimientoDTO objdto = service.actualizarInfo(id, dto, foto, authentication.getName());
        notifyClients();
        avisarProgramacion(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", objdto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<RegistromantenimientoDTO>> actualizarParcial(@PathVariable Integer id, @RequestBody Map<String, Object> campos, org.springframework.security.core.Authentication authentication) {
        RegistromantenimientoDTO objdto = service.actualizarParcial(id, campos, authentication.getName());
        notifyClients();
        avisarProgramacion(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Actualización parcial completada", objdto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @PatchMapping("/{id}/completar")
    public ResponseEntity<ApiResponse<RegistromantenimientoDTO>> completar(@PathVariable Integer id, @RequestBody Map<String, Object> cuerpo, org.springframework.security.core.Authentication authentication) {
        Object bruto = cuerpo == null ? null : cuerpo.get("costo");
        Double costo = null;
        if (bruto != null) {
            try {
                costo = Double.valueOf(bruto.toString().trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("El costo debe ser un número.");
            }
        }
        RegistromantenimientoDTO objdto = completarService.completar(id, costo, authentication.getName());
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Mantenimiento completado", objdto));
    }

    @org.springframework.beans.factory.annotation.Autowired
    private Api.Cocesna.Registromantenimiento.Service.ReporteMantenimientoService reporteService;

    /** Sube la imagen del reporte (correctivo de un solo paquete). Reemplaza la anterior si existía. */
    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @PostMapping(value = "/{id}/imagen-reporte", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<RegistromantenimientoDTO>> subirImagenReporte(@PathVariable Integer id, @RequestPart("imagen") org.springframework.web.multipart.MultipartFile imagen) throws java.io.IOException {
        RegistromantenimientoDTO objdto = reporteService.subir(id, imagen);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Imagen del reporte guardada", objdto));
    }

    @PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
    @DeleteMapping("/{id}/imagen-reporte")
    public ResponseEntity<ApiResponse<RegistromantenimientoDTO>> quitarImagenReporte(@PathVariable Integer id) {
        RegistromantenimientoDTO objdto = reporteService.quitar(id);
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Imagen del reporte eliminada", objdto));
    }
}
