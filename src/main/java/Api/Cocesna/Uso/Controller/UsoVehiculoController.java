package Api.Cocesna.Uso.Controller;

import Api.Cocesna.Response.ApiResponse;
import Api.Cocesna.Uso.DTO.*;
import Api.Cocesna.Uso.Service.UsoVehiculoService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.List;

/** Bitacora unificada de uso de vehiculo. Disponible para Administrador y Tecnico de Mantenimiento. */
@Slf4j
@RestController
@RequestMapping("/api/usos")
@PreAuthorize("hasAnyRole('Administrador', 'Técnico de Mantenimiento')")
public class UsoVehiculoController {

    private final UsoVehiculoService service;
    private final SimpMessagingTemplate messagingTemplate;

    public UsoVehiculoController(UsoVehiculoService service, SimpMessagingTemplate messagingTemplate) {
        this.service = service;
        this.messagingTemplate = messagingTemplate;
    }

    private void notifyClients() {
        try {
            messagingTemplate.convertAndSend("/topic/usos", "UPDATE");
        } catch (Exception e) {
            log.error("Error sending WebSocket message: ", e);
        }
    }

    private boolean esAdmin(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_Administrador".equals(a.getAuthority()));
    }

    /** Vehiculos que se pueden elegir al registrar una salida. */
    @GetMapping("/disponibles")
    public ResponseEntity<ApiResponse<List<VehiculoDisponibleDTO>>> disponibles() {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.disponibles()));
    }

    /** Usuarios que se pueden agregar como acompanantes (solo id y nombre). */
    @GetMapping("/conductores")
    public ResponseEntity<ApiResponse<List<UsoConductorDTO>>> conductores() {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.conductoresDisponibles()));
    }

    /** Usos abiertos de toda la flota: conductores en vivo por placa. */
    @GetMapping("/activos")
    public ResponseEntity<ApiResponse<List<UsoDTO>>> activos() {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.activos()));
    }

    /** Uso abierto del usuario autenticado; data = null si no tiene destino activo. */
    @GetMapping("/activo")
    public ResponseEntity<ApiResponse<UsoDTO>> activo(Authentication authentication) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.activoDeUsuario(authentication.getName())));
    }

    /** Destinos recientes del usuario autenticado (historial de la movil). */
    @GetMapping("/mis-usos")
    public ResponseEntity<ApiResponse<List<UsoDTO>>> misUsos(@RequestParam(defaultValue = "30") int limite, Authentication authentication) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado", service.misUsos(authentication.getName(), limite)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UsoDTO>> obtener(@PathVariable Integer id) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Dato encontrado", service.obtener(id)));
    }

    /** Historial filtrable por vehiculo, sitio y rango de fechas (yyyy-MM-dd). */
    @GetMapping
    public ResponseEntity<ApiResponse<List<UsoDTO>>> historial(
            @RequestParam(required = false) Integer vehiculo,
            @RequestParam(required = false) Integer sitio,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") Date desde,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") Date hasta) {
        Date hastaFinDeDia = hasta == null ? null : new Date(hasta.getTime() + 24L * 60 * 60 * 1000 - 1);
        return ResponseEntity.ok(new ApiResponse<>(true, "Proceso completado",
                service.historial(vehiculo, sitio, desde, hastaFinDeDia)));
    }

    /** Registra la salida: sitio, vehiculo, km, combustible, conductores y firmas. */
    @PostMapping
    public ResponseEntity<ApiResponse<UsoDTO>> registrarSalida(@Valid @RequestBody UsoSalidaDTO dto,
                                                               Authentication authentication) {
        UsoDTO creado = service.registrarSalida(dto, authentication.getName());
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Salida registrada exitosamente", creado));
    }

    /** Corrige el sitio de un viaje desde el cuadre mensual (quien maneja facturas y reportes). */
    @PatchMapping("/{id}/sitio")
    @PreAuthorize("@permisosFacturas.puede(authentication)")
    public ResponseEntity<ApiResponse<UsoDTO>> cambiarSitio(@PathVariable Integer id, @RequestBody java.util.Map<String, Integer> cuerpo) {
        UsoDTO uso = service.cambiarSitio(id, cuerpo == null ? null : cuerpo.get("idSitio"));
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Sitio del viaje actualizado", uso));
    }

    /** Registra la llegada y cierra el uso. */
    @PatchMapping("/{id}/cerrar")
    public ResponseEntity<ApiResponse<UsoDTO>> cerrar(@PathVariable Integer id, @Valid @RequestBody UsoCierreDTO dto,
                                                      Authentication authentication) {
        UsoDTO cerrado = service.cerrar(id, dto, authentication.getName(), esAdmin(authentication));
        notifyClients();
        return ResponseEntity.ok(new ApiResponse<>(true, "Llegada registrada exitosamente", cerrado));
    }
}
