package ApiFleetManager.FleetManager.Notificacion.Service;

import ApiFleetManager.FleetManager.Exception.ResourceNotFoundException;
import ApiFleetManager.FleetManager.Notificacion.DTO.NotificacionDTO;
import ApiFleetManager.FleetManager.Notificacion.DTO.PushSuscripcionDTO;
import ApiFleetManager.FleetManager.Notificacion.DTO.SolicitudCreditoDTO;
import ApiFleetManager.FleetManager.Notificacion.Entity.NotificacionEntity;
import ApiFleetManager.FleetManager.Notificacion.Entity.PushSuscripcionEntity;
import ApiFleetManager.FleetManager.Notificacion.Repository.NotificacionRepository;
import ApiFleetManager.FleetManager.Notificacion.Repository.PushSuscripcionRepository;
import ApiFleetManager.FleetManager.Usuario.Entity.UsuarioEntity;
import ApiFleetManager.FleetManager.Usuario.Repository.UsuarioRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Bandeja de notificaciones por usuario + envio push a sus dispositivos suscritos. */
@Slf4j
@Service
public class NotificacionService {

    private final NotificacionRepository repo;
    private final PushSuscripcionRepository pushRepo;
    private final UsuarioRepository usuarioRepo;
    private final PushService push;

    public NotificacionService(NotificacionRepository repo, PushSuscripcionRepository pushRepo,
                               UsuarioRepository usuarioRepo, PushService push) {
        this.repo = repo;
        this.pushRepo = pushRepo;
        this.usuarioRepo = usuarioRepo;
        this.push = push;
    }

    // ------------------------------------------------------------------ avisos de conductores a gestion

    /** Roles que reciben los avisos de los conductores (edicion de galonaje y solicitud de creditos). */
    public static final List<String> ROLES_GESTION = List.of("Administrador", "Técnico de Mantenimiento");

    public static final String TIPO_EDICION_GALONAJE = "EDICION_GALONAJE";
    public static final String TIPO_SOLICITUD_CREDITO = "SOLICITUD_CREDITO";

    /** Pagina de la web donde el administrador y el tecnico revisan el combustible. */
    private static final String URL_COMBUSTIBLE = "combustible.html";

    /**
     * Envia el aviso a cada Administrador y Tecnico de Mantenimiento activo (bandeja + push).
     * @return cuantos usuarios lo recibieron.
     */
    @Transactional
    public int notificarGestion(String tipo, String titulo, String mensaje) {
        int enviados = 0;
        for (UsuarioEntity destino : usuarioRepo.findByRol_NombrerolIn(ROLES_GESTION)) {
            if (notificar(destino, tipo, titulo, mensaje, URL_COMBUSTIBLE, null).isPresent()) enviados++;
        }
        return enviados;
    }

    /** El conductor pide creditos de combustible: monto, galones o ambos; no depende de su saldo. */
    @Transactional
    public int solicitarCredito(SolicitudCreditoDTO dto, String correo) {
        boolean tieneMonto = dto.getMonto() != null && dto.getMonto() > 0;
        boolean tieneGalones = dto.getGalones() != null && dto.getGalones() > 0;
        if (!tieneMonto && !tieneGalones) {
            throw new IllegalArgumentException("Indica el monto o la cantidad de galones que necesitas");
        }
        UsuarioEntity conductor = usuario(correo);

        StringBuilder pedido = new StringBuilder();
        if (tieneGalones) pedido.append(String.format(Locale.US, "%.2f gal", dto.getGalones()));
        if (tieneMonto) {
            if (pedido.length() > 0) pedido.append(" / ");
            pedido.append(String.format(Locale.US, "$%.2f", dto.getMonto()));
        }
        String mensaje = nombreCompleto(conductor) + " solicita créditos de combustible: " + pedido + ".";
        if (dto.getMotivo() != null && !dto.getMotivo().isBlank()) {
            mensaje += " Motivo: " + dto.getMotivo().trim();
        }
        return notificarGestion(TIPO_SOLICITUD_CREDITO, "Solicitud de créditos de combustible", mensaje);
    }

    public UsuarioEntity usuarioPorCorreo(String correo) {
        return usuario(correo);
    }

    public static String nombreCompleto(UsuarioEntity u) {
        if (u == null) return "Un conductor";
        String nombre = ((u.getNombre() == null ? "" : u.getNombre()) + " " + (u.getApellido() == null ? "" : u.getApellido())).trim();
        return nombre.isEmpty() ? "Un conductor" : nombre;
    }

    // ------------------------------------------------------------------ envio

    /**
     * Crea la notificacion en la bandeja del usuario y la envia por push a sus dispositivos.
     * Si {@code claveUnica} ya existe no se vuelve a enviar (recordatorios idempotentes).
     * @return la notificacion creada o vacio si era duplicada / el usuario esta inactivo.
     */
    public Optional<NotificacionEntity> notificar(UsuarioEntity usuario, String tipo, String titulo, String mensaje,
                                                  String url, String claveUnica) {
        if (usuario == null || usuario.getIdUsuario() == null) return Optional.empty();
        if (usuario.getActivo() != null && usuario.getActivo() == 0) return Optional.empty();
        if (claveUnica != null && repo.existsByClaveUnica(claveUnica)) return Optional.empty();

        NotificacionEntity n = new NotificacionEntity();
        n.setUsuario(usuario);
        n.setTipo(tipo);
        n.setTitulo(recortar(titulo, 120));
        n.setMensaje(recortar(mensaje, 500));
        n.setUrl(url);
        n.setClaveUnica(claveUnica);
        NotificacionEntity guardada = repo.save(n);

        enviarPush(usuario.getIdUsuario(), guardada);
        return Optional.of(guardada);
    }

    private void enviarPush(Integer idUsuario, NotificacionEntity n) {
        if (!push.habilitado()) return;
        List<PushSuscripcionEntity> suscripciones = pushRepo.findByUsuario_IdUsuario(idUsuario);
        if (suscripciones.isEmpty()) return;

        String json = "{\"title\":" + comillas(n.getTitulo())
                + ",\"body\":" + comillas(n.getMensaje())
                + ",\"url\":" + comillas(n.getUrl())
                + ",\"tag\":" + comillas(n.getClaveUnica() != null ? n.getClaveUnica() : "notif-" + n.getIdNotificacion())
                + ",\"id\":" + n.getIdNotificacion() + "}";
        for (PushSuscripcionEntity s : suscripciones) {
            int estado = push.enviar(s, json);
            if (estado == 404 || estado == 410) {
                pushRepo.delete(s);
                log.info("Suscripcion push {} vencida: eliminada", s.getIdSuscripcion());
            }
        }
    }

    // ------------------------------------------------------------------ lectura

    public Page<NotificacionDTO> listar(String correo, int page, int size) {
        UsuarioEntity u = usuario(correo);
        int tamano = Math.min(Math.max(size, 1), 50);
        return repo.findByUsuario_IdUsuarioOrderByFechaCreacionDescIdNotificacionDesc(u.getIdUsuario(),
                PageRequest.of(Math.max(page, 0), tamano)).map(this::aDTO);
    }

    public long contarNoLeidas(String correo) {
        return repo.countByUsuario_IdUsuarioAndLeida(usuario(correo).getIdUsuario(), 0);
    }

    @Transactional
    public NotificacionDTO marcarLeida(String correo, Integer id) {
        UsuarioEntity u = usuario(correo);
        NotificacionEntity n = repo.findByIdNotificacionAndUsuario_IdUsuario(id, u.getIdUsuario())
                .orElseThrow(() -> new ResourceNotFoundException("Notificación no encontrada con ID: " + id));
        n.setLeida(1);
        return aDTO(repo.save(n));
    }

    @Transactional
    public int marcarTodasLeidas(String correo) {
        return repo.marcarTodasLeidas(usuario(correo).getIdUsuario());
    }

    // ------------------------------------------------------------------ suscripciones push

    @Transactional
    public void suscribir(String correo, PushSuscripcionDTO dto, String agente) {
        UsuarioEntity u = usuario(correo);
        PushSuscripcionEntity s = pushRepo.findByEndpoint(dto.getEndpoint()).orElseGet(PushSuscripcionEntity::new);
        s.setUsuario(u); // si el navegador cambio de usuario, la suscripcion pasa al usuario actual
        s.setEndpoint(dto.getEndpoint());
        s.setP256dh(dto.getP256dh());
        s.setAuth(dto.getAuth());
        s.setPlataforma("movil".equalsIgnoreCase(dto.getPlataforma()) ? "movil" : "web");
        s.setAgente(recortar(agente, 250));
        pushRepo.save(s);
    }

    @Transactional
    public void cancelarSuscripcion(String correo, String endpoint) {
        pushRepo.deleteByEndpointAndUsuario_IdUsuario(endpoint, usuario(correo).getIdUsuario());
    }

    public boolean pushHabilitado() {
        return push.habilitado();
    }

    public String clavePublica() {
        return push.clavePublica();
    }

    // ------------------------------------------------------------------ internos

    private UsuarioEntity usuario(String correo) {
        return usuarioRepo.findByCorreoIgnoreCase(correo)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + correo));
    }

    private NotificacionDTO aDTO(NotificacionEntity n) {
        NotificacionDTO d = new NotificacionDTO();
        d.setIdNotificacion(n.getIdNotificacion());
        d.setTipo(n.getTipo());
        d.setTitulo(n.getTitulo());
        d.setMensaje(n.getMensaje());
        d.setUrl(n.getUrl());
        d.setLeida(n.getLeida() != null && n.getLeida() != 0);
        d.setFechaCreacion(n.getFechaCreacion());
        return d;
    }

    /** Texto como literal JSON (con comillas y escapes). */
    private static String comillas(String t) {
        if (t == null) return "null";
        StringBuilder sb = new StringBuilder("\"");
        for (char c : t.toCharArray()) {
            if (c == 34) sb.append("\\\"");
            else if (c == 92) sb.append("\\\\");
            else if (c == 10) sb.append("\\n");
            else if (c == 13) sb.append("\\r");
            else if (c == 9) sb.append("\\t");
            else if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
            else sb.append(c);
        }
        return sb.append('\"').toString();
    }

    private static String recortar(String t, int max) {
        if (t == null) return "";
        return t.length() <= max ? t : t.substring(0, max - 1) + "…";
    }
}
