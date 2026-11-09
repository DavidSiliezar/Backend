package Api.Cocesna.Notificacion.Service;

import Api.Cocesna.Exception.ResourceNotFoundException;
import Api.Cocesna.Notificacion.DTO.NotificacionDTO;
import Api.Cocesna.Notificacion.DTO.PushSuscripcionDTO;
import Api.Cocesna.Notificacion.DTO.SolicitudCreditoDTO;
import Api.Cocesna.Notificacion.Entity.NotificacionEntity;
import Api.Cocesna.Notificacion.Entity.PushSuscripcionEntity;
import Api.Cocesna.Notificacion.Repository.NotificacionRepository;
import Api.Cocesna.Notificacion.Repository.PushSuscripcionRepository;
import Api.Cocesna.Usuario.Entity.UsuarioEntity;
import Api.Cocesna.Usuario.Repository.UsuarioRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import org.springframework.scheduling.annotation.Scheduled;

import java.util.Date;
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
    private final SimpMessagingTemplate messagingTemplate;

    /** Tema WebSocket que avisa a los clientes conectados de que hay avisos nuevos (solo la señal, sin datos). */
    public static final String TEMA_NOTIFICACIONES = "/topic/notificaciones";

    public NotificacionService(NotificacionRepository repo, PushSuscripcionRepository pushRepo,
                               UsuarioRepository usuarioRepo, PushService push,
                               SimpMessagingTemplate messagingTemplate) {
        this.repo = repo;
        this.pushRepo = pushRepo;
        this.usuarioRepo = usuarioRepo;
        this.push = push;
        this.messagingTemplate = messagingTemplate;
    }

    // ------------------------------------------------------------------ avisos de conductores a gestion

    /** Roles que reciben los avisos de los conductores (edicion de galonaje y solicitud de creditos). */
    public static final List<String> ROLES_GESTION = List.of("Administrador", "Técnico de Mantenimiento");

    public static final String TIPO_EDICION_GALONAJE = "EDICION_GALONAJE";
    public static final String TIPO_SOLICITUD_CREDITO = "SOLICITUD_CREDITO";
    public static final String TIPO_FALLA_NUEVA = "FALLA_NUEVA";
    public static final String TIPO_FALLA_ESTADO = "FALLA_ESTADO";

    /** Pagina de la web donde el administrador y el tecnico revisan el combustible. */
    private static final String URL_COMBUSTIBLE = "/pages/combustible.html";

    /**
     * Envia el aviso a cada Administrador y Tecnico de Mantenimiento activo (bandeja + push).
     * @return cuantos usuarios lo recibieron.
     */
    @Transactional
    public int notificarGestion(String tipo, String titulo, String mensaje) {
        return notificarGestion(tipo, titulo, mensaje, URL_COMBUSTIBLE);
    }

    /** Igual que {@link #notificarGestion(String, String, String)} pero abriendo la pantalla indicada al tocar el aviso. */
    @Transactional
    public int notificarGestion(String tipo, String titulo, String mensaje, String url) {
        int enviados = 0;
        for (UsuarioEntity destino : usuarioRepo.findByRol_NombrerolIn(ROLES_GESTION)) {
            if (notificar(destino, tipo, titulo, mensaje, url, null).isPresent()) enviados++;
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
        avisarTiempoReal();
        return Optional.of(guardada);
    }

    /**
     * Avisa por WebSocket a los clientes conectados (web y app movil) para que actualicen su campanita al instante.
     * Si hay una transaccion en curso se espera a que confirme, para que quien consulte ya vea el aviso guardado.
     * Un fallo del canal en tiempo real nunca debe impedir que el aviso quede guardado.
     */
    private void avisarTiempoReal() {
        Runnable emitir = () -> {
            try {
                messagingTemplate.convertAndSend(TEMA_NOTIFICACIONES, "UPDATE");
            } catch (RuntimeException e) {
                log.warn("No se pudo emitir la señal de notificaciones en tiempo real: {}", e.getMessage());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    emitir.run();
                }
            });
        } else {
            emitir.run();
        }
    }

    private void enviarPush(Integer idUsuario, NotificacionEntity n) {
        if (!push.habilitado()) return;
        List<PushSuscripcionEntity> suscripciones = pushRepo.findByUsuario_IdUsuario(idUsuario);
        if (suscripciones.isEmpty()) {
            log.info("El usuario {} no tiene dispositivos suscritos a push; la notificacion {} solo queda en la bandeja", idUsuario, n.getIdNotificacion());
            return;
        }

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

    /** Bandeja del usuario: {@code estado} = todas (historial), nuevas (sin leer) o leidas. Las eliminadas no aparecen. */
    public Page<NotificacionDTO> listar(String correo, String estado, int page, int size) {
        UsuarioEntity u = usuario(correo);
        PageRequest pagina = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        String e = estado == null ? "todas" : estado.trim().toLowerCase(Locale.ROOT);
        return switch (e) {
            case "nuevas", "nueva", "no-leidas" -> repo
                    .findByUsuario_IdUsuarioAndEliminadaAndLeidaOrderByFechaCreacionDescIdNotificacionDesc(u.getIdUsuario(), 0, 0, pagina)
                    .map(this::aDTO);
            case "leidas", "leida" -> repo
                    .findByUsuario_IdUsuarioAndEliminadaAndLeidaOrderByFechaCreacionDescIdNotificacionDesc(u.getIdUsuario(), 0, 1, pagina)
                    .map(this::aDTO);
            case "todas", "" -> repo
                    .findByUsuario_IdUsuarioAndEliminadaOrderByFechaCreacionDescIdNotificacionDesc(u.getIdUsuario(), 0, pagina)
                    .map(this::aDTO);
            default -> throw new IllegalArgumentException("Estado no válido: " + estado + " (use todas, nuevas o leidas)");
        };
    }

    public long contarNoLeidas(String correo) {
        return repo.countByUsuario_IdUsuarioAndLeidaAndEliminada(usuario(correo).getIdUsuario(), 0, 0);
    }

    @Transactional
    public NotificacionDTO marcarLeida(String correo, Integer id) {
        NotificacionEntity n = propia(correo, id);
        n.setLeida(1);
        NotificacionDTO dto = aDTO(repo.save(n));
        avisarTiempoReal(); // el contador se actualiza también en las demás pestañas/dispositivos del usuario
        return dto;
    }

    /** Elimina una notificación de la bandeja del usuario (no afecta a las de otros usuarios). */
    @Transactional
    public void eliminar(String correo, Integer id) {
        NotificacionEntity n = propia(correo, id);
        n.setEliminada(1);
        n.setLeida(1);
        repo.save(n);
        avisarTiempoReal();
    }

    /** Elimina varias a la vez: {@code alcance} = leidas (solo las ya leídas) o todas. Devuelve cuántas se eliminaron. */
    @Transactional
    public int eliminarVarias(String correo, String alcance) {
        Integer id = usuario(correo).getIdUsuario();
        String a = alcance == null ? "leidas" : alcance.trim().toLowerCase(Locale.ROOT);
        int n = switch (a) {
            case "leidas", "leida" -> repo.eliminarLeidas(id);
            case "todas" -> repo.eliminarTodas(id);
            default -> throw new IllegalArgumentException("Alcance no válido: " + alcance + " (use leidas o todas)");
        };
        if (n > 0) avisarTiempoReal();
        return n;
    }

    /** Cada madrugada borra de verdad las notificaciones eliminadas hace más de 30 días. */
    @Scheduled(cron = "0 30 3 * * *", zone = "America/El_Salvador")
    @Transactional
    public void limpiarEliminadas() {
        try {
            int borradas = repo.purgarEliminadasAnterioresA(new Date(System.currentTimeMillis() - 30L * 24 * 3600 * 1000));
            if (borradas > 0) log.info("Notificaciones eliminadas depuradas: {}", borradas);
        } catch (RuntimeException e) {
            log.warn("No se pudo depurar las notificaciones eliminadas: {}", e.getMessage());
        }
    }

    private NotificacionEntity propia(String correo, Integer id) {
        UsuarioEntity u = usuario(correo);
        return repo.findByIdNotificacionAndUsuario_IdUsuarioAndEliminada(id, u.getIdUsuario(), 0)
                .orElseThrow(() -> new ResourceNotFoundException("Notificación no encontrada con ID: " + id));
    }

    @Transactional
    public int marcarTodasLeidas(String correo) {
        int marcadas = repo.marcarTodasLeidas(usuario(correo).getIdUsuario());
        avisarTiempoReal();
        return marcadas;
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
