package ApiFleetManager.FleetManager.Notificacion.Service;

import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
import ApiFleetManager.FleetManager.Notificacion.DTO.NotificacionDTO;
import ApiFleetManager.FleetManager.Notificacion.DTO.SolicitudCreditoDTO;
import ApiFleetManager.FleetManager.Notificacion.Entity.NotificacionEntity;
import ApiFleetManager.FleetManager.Notificacion.Repository.NotificacionRepository;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Usuario.Repository.UsuarioRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@Transactional(readOnly = true)
public class NotificacionService {

    /** Roles que reciben los avisos de los conductores. */
    public static final List<String> ROLES_GESTION = List.of("Administrador", "Técnico de Mantenimiento");

    public static final String TIPO_EDICION_GALONAJE = "EDICION_GALONAJE";
    public static final String TIPO_SOLICITUD_CREDITO = "SOLICITUD_CREDITO";

    private final NotificacionRepository repo;
    private final UsuarioRepository usuarioRepo;
    private final SimpMessagingTemplate messagingTemplate;

    public NotificacionService(NotificacionRepository repo, UsuarioRepository usuarioRepo, SimpMessagingTemplate messagingTemplate) {
        this.repo = repo;
        this.usuarioRepo = usuarioRepo;
        this.messagingTemplate = messagingTemplate;
    }

    /** Crea una notificacion por cada Administrador y Tecnico de Mantenimiento. Devuelve cuantas creo. */
    @Transactional
    public int notificarGestion(UsuarioEntity origen, String tipo, String titulo, String mensaje, Integer idReferencia) {
        List<UsuarioEntity> destinos = usuarioRepo.findByRol_NombrerolIn(ROLES_GESTION);
        LocalDateTime ahora = LocalDateTime.now();
        for (UsuarioEntity destino : destinos) {
            NotificacionEntity n = new NotificacionEntity();
            n.setDestino(destino);
            n.setOrigen(origen);
            n.setTipo(tipo);
            n.setTitulo(recortar(titulo, 120));
            n.setMensaje(recortar(mensaje, 1000));
            n.setIdReferencia(idReferencia);
            n.setLeida(0);
            n.setFecha(ahora);
            repo.save(n);
        }
        avisarClientes();
        return destinos.size();
    }

    @Transactional
    public int solicitarCredito(SolicitudCreditoDTO dto, String correo) {
        boolean tieneMonto = dto.getMonto() != null && dto.getMonto() > 0;
        boolean tieneGalones = dto.getGalones() != null && dto.getGalones() > 0;
        if (!tieneMonto && !tieneGalones) {
            throw new IllegalArgumentException("Indica el monto o la cantidad de galones que necesitas");
        }
        UsuarioEntity conductor = usuarioPorCorreo(correo);
        String nombre = nombreCompleto(conductor);

        StringBuilder pedido = new StringBuilder();
        if (tieneGalones) pedido.append(String.format(Locale.US, "%.2f gal", dto.getGalones()));
        if (tieneMonto) {
            if (pedido.length() > 0) pedido.append(" / ");
            pedido.append(String.format(Locale.US, "$%.2f", dto.getMonto()));
        }
        String mensaje = nombre + " solicita créditos de combustible: " + pedido + ".";
        if (dto.getMotivo() != null && !dto.getMotivo().isBlank()) {
            mensaje += " Motivo: " + dto.getMotivo().trim();
        }
        return notificarGestion(conductor, TIPO_SOLICITUD_CREDITO, "Solicitud de créditos de combustible", mensaje, null);
    }

    public List<NotificacionDTO> listarMias(String correo) {
        UsuarioEntity usuario = usuarioPorCorreo(correo);
        return repo.findTop50ByDestino_IdUsuarioOrderByFechaDesc(usuario.getIdUsuario())
                .stream().map(this::convertirADTO).toList();
    }

    public long contarNoLeidas(String correo) {
        UsuarioEntity usuario = usuarioPorCorreo(correo);
        return repo.countByDestino_IdUsuarioAndLeida(usuario.getIdUsuario(), 0);
    }

    @Transactional
    public NotificacionDTO marcarLeida(Integer id, String correo) {
        UsuarioEntity usuario = usuarioPorCorreo(correo);
        NotificacionEntity n = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notificación no encontrada con ID: " + id));
        if (!n.getDestino().getIdUsuario().equals(usuario.getIdUsuario())) {
            throw new AccessDeniedException("Esta notificación no te pertenece");
        }
        n.setLeida(1);
        return convertirADTO(repo.save(n));
    }

    @Transactional
    public int marcarTodasLeidas(String correo) {
        UsuarioEntity usuario = usuarioPorCorreo(correo);
        return repo.marcarTodasLeidas(usuario.getIdUsuario());
    }

    public UsuarioEntity usuarioPorCorreo(String correo) {
        return usuarioRepo.findByCorreoIgnoreCase(correo)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }

    public static String nombreCompleto(UsuarioEntity u) {
        if (u == null) return "Un conductor";
        String nombre = ((u.getNombre() == null ? "" : u.getNombre()) + " " + (u.getApellido() == null ? "" : u.getApellido())).trim();
        return nombre.isEmpty() ? "Un conductor" : nombre;
    }

    private NotificacionDTO convertirADTO(NotificacionEntity n) {
        NotificacionDTO dto = new NotificacionDTO();
        dto.setIdNotificacion(n.getIdNotificacion());
        dto.setTipo(n.getTipo());
        dto.setTitulo(n.getTitulo());
        dto.setMensaje(n.getMensaje());
        dto.setIdReferencia(n.getIdReferencia());
        dto.setLeida(n.getLeida() != null && n.getLeida() == 1);
        dto.setFecha(n.getFecha());
        if (n.getOrigen() != null) {
            dto.setFkUsuarioOrigen(n.getOrigen().getIdUsuario());
            dto.setNombreOrigen(nombreCompleto(n.getOrigen()));
        }
        return dto;
    }

    private void avisarClientes() {
        try {
            messagingTemplate.convertAndSend("/topic/notificaciones", "UPDATE");
        } catch (Exception e) {
            log.error("Error sending WebSocket message: ", e);
        }
    }

    private static String recortar(String texto, int max) {
        if (texto == null) return "";
        return texto.length() <= max ? texto : texto.substring(0, max);
    }
}
